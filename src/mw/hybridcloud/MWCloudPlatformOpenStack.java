package mw.hybridcloud;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Scanner;

import javax.ws.rs.client.ClientBuilder;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.core.Response;

import org.openstack4j.api.Builders;
import org.openstack4j.api.OSClient.OSClientV3;
import org.openstack4j.api.types.Facing;
import org.openstack4j.model.common.Identifier;
import org.openstack4j.model.compute.Address;
import org.openstack4j.model.compute.Server;
import org.openstack4j.model.compute.ServerCreate;
import org.openstack4j.model.identity.v3.Endpoint;
import org.openstack4j.model.identity.v3.Service;
import org.openstack4j.model.network.NetFloatingIP;
import org.openstack4j.model.network.Port;
import org.openstack4j.model.network.options.PortListOptions;
import org.openstack4j.openstack.OSFactory;

public class MWCloudPlatformOpenStack implements MWCloudPlatform {

	private final OSClientV3 oscClient;
	private String metricServiceUrl;

	public MWCloudPlatformOpenStack() throws FileNotFoundException {
		Identifier userDomainName = Identifier.byName("Default");
		Identifier projecIdentifier = Identifier.byId("69776f043633496ba0117f1807cc7ad2");
		Scanner scanner = new Scanner(new File("./.credentials.txt"));
		String username = scanner.nextLine();
		String password = scanner.nextLine();
		scanner.close();
		oscClient = OSFactory.builderV3()
				.endpoint("https://i4cloud1.informatik.uni-erlangen.de:5000/v3/")
				.credentials(username, password, userDomainName)
				.scopeToProject(projecIdentifier)
				.authenticate();

		List<? extends Service> serviceCatalog = oscClient.identity().tokens()
				.getServiceCatalog(oscClient.getToken().getId());
		for (Service s : serviceCatalog) {
			if (s.getType().equals("metric")) {
				for (Endpoint ep : s.getEndpoints()) {
					if (ep.getIface() == Facing.PUBLIC) {
						metricServiceUrl = ep.getUrl().toString();
						break;
					}
				}
			}
		}
	}

	private MWCloudPlatformOpenStack(MWCloudPlatformOpenStack os) {
		this.oscClient = OSFactory.clientFromToken(os.oscClient.getToken());
		this.metricServiceUrl = os.metricServiceUrl;
	}

	public static MWCloudPlatformOpenStack cloneFromExisting(MWCloudPlatformOpenStack os) {
		return new MWCloudPlatformOpenStack(os);
	}

	@Override
	public MWVirtualMachine startVM(MWVirtualMachineConfig conf) throws MWCloudException {
		NetFloatingIP ip = null;
		List<? extends NetFloatingIP> ips = oscClient.networking().floatingip().list();
		for (NetFloatingIP i : ips) {
			if (i.getPortId() == null)
				ip = i;
		}
		if (ip == null)
			throw new MWCloudException("No floating IP available");

		ServerCreate sc = Builders.server()
				.name(conf.vmName)
				.flavor(conf.flavorId)
				.keypairName(conf.keyName)
				.image(conf.imageId)
				.networks(List.of(conf.networkId))
				.addSecurityGroup(conf.securityGroup)
				.userData(Base64.getEncoder().encodeToString(conf.userDataBytes))
				.build();
		Server server = oscClient.compute().servers().bootAndWaitActive(sc, 30000);

		Port port = oscClient.networking().port().list(
				PortListOptions.create().deviceId(server.getId())).get(0);
		NetFloatingIP result = oscClient.networking().floatingip().associateToPort(
				ip.getId(), port.getId());
		MWVirtualMachine ret = new MWVirtualMachine(server.getId(), server.getName(), result.getFloatingIpAddress(),
				MWCloudType.OSC);
		ret.setLastState(MWVirtualMachineState.getStateOSC(server.getStatus().toString()));

		return ret;
	}

	@Override
	public void deleteVM(MWVirtualMachine vm_ref) throws MWCloudException {
		if (vm_ref.cloud != MWCloudType.OSC)
			throw new MWCloudException("Expected an OSC VM");

		oscClient.compute().servers().delete(vm_ref.vmId);
		vm_ref.setLastState(MWVirtualMachineState
				.getStateOSC(oscClient.compute().servers().get(vm_ref.vmId).getStatus().toString()));
		return;
	}

	@Override
	public List<MWVirtualMachine> listVMs() throws MWCloudException {
		List<MWVirtualMachine> vms = new ArrayList<>();

		List<? extends Server> servers = oscClient.compute().servers().list();
		for (Server s : servers) {
			String publicIp = "";
			List<? extends Address> vmAddresses = s.getAddresses().getAddresses("internal");
			if (vmAddresses == null)
				continue;
			for (Address address : vmAddresses) {
				if (address.getType().equals("floating") && address.getVersion() == 4) {
					publicIp = address.getAddr();
					break;
				}
			}
			MWVirtualMachine vm = new MWVirtualMachine(s.getId(), s.getName(), publicIp, MWCloudType.OSC);
			vm.setLastState(MWVirtualMachineState.getStateOSC(s.getStatus().toString()));
			vms.add(vm);
		}
		return vms;
	}

	@Override
	public Double getCPUUsage(MWVirtualMachine vm, int seconds) throws MWCloudException {
		WebTarget gnocciClient = ClientBuilder
				.newClient()
				.target(metricServiceUrl)
				.path("v1");
		String authToken = oscClient.getToken().getId();

		Response res = gnocciClient
				.path("resource/instance")
				.path(vm.vmId)
				.request()
				.header("X-Auth-Token", authToken)
				.get();
		MWGnocchiInstanceResource resource = res.readEntity(MWGnocchiInstanceResource.class);
		res.close();
		if (res.getStatus() != 200)
			throw new MWCloudException("Cannot read GnocchiInstanceResource");
		String metricId = resource.getMetrics().get("cpu");

		res = gnocciClient
				.path("metric")
				.path(metricId)
				.path("measures")
				.queryParam("start", String.format("-%sseconds", seconds))
				.queryParam("granularity", "10")
				.queryParam("aggregation", "rate:mean")
				.request()
				.header("X-Auth-Token", authToken)
				.get();
		String[][] cpuMetric = res.readEntity(String[][].class);
		res.close();
		if (res.getStatus() != 200)
			throw new MWCloudException("Cannot read CPU metric");
		double average = 0.0;
		for (String[] dp : cpuMetric) {
			average += Double.parseDouble(dp[2]) / (Double.parseDouble(dp[1]) * 1000000000); // Convert sec to nano sec
		}
		average /= cpuMetric.length;
		average = Math.round(average * 10000.0) / 10000.0;	// Round to 4 decimal places
		return average * 100;	// Convert decimal value to percentage
	}
}
