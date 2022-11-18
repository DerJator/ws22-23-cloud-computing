package mw.hybridcloud;

import java.util.Base64;
import java.util.List;
import java.util.ArrayList;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.ec2.model.DescribeInstancesRequest;
import software.amazon.awssdk.services.ec2.model.DescribeInstancesResponse;
import software.amazon.awssdk.services.ec2.model.Ec2Exception;
import software.amazon.awssdk.services.ec2.model.Instance;
import software.amazon.awssdk.services.ec2.model.InstanceStateChange;
import software.amazon.awssdk.services.ec2.model.Reservation;
import software.amazon.awssdk.services.ec2.model.RunInstancesMonitoringEnabled;
import software.amazon.awssdk.services.ec2.model.RunInstancesRequest;
import software.amazon.awssdk.services.ec2.model.RunInstancesResponse;
import software.amazon.awssdk.services.ec2.model.StopInstancesRequest;
import software.amazon.awssdk.services.ec2.model.Tag;
import software.amazon.awssdk.services.ec2.model.TagSpecification;
import software.amazon.awssdk.services.ec2.model.TerminateInstancesRequest;
import software.amazon.awssdk.services.ec2.model.TerminateInstancesResponse;

public class MWCloudPlatformAWS implements MWCloudPlatform {

	private Ec2Client ec2;
	private Region region;

	public MWCloudPlatformAWS() {
		region = Region.EU_WEST_1;
		// Setup region
		ec2 = Ec2Client.builder()
				.region(region)
				.build();
	}


	@Override
	public MWVirtualMachine startVM(MWVirtualMachineConfig config) throws MWCloudException {
		// Setup name
		Tag tag = Tag.builder().key("Name").value(config.vmName).build();
		TagSpecification spec = TagSpecification.builder()
				.tags(tag)
				.resourceType("instance")
				.build();
		// Send request to start an instance
		RunInstancesRequest runRequest = RunInstancesRequest.builder()
				.imageId(config.imageId)
				.tagSpecifications(spec)
				.instanceType(config.flavorId)
				.minCount(1)
				.maxCount(1)
				.keyName(config.keyName)
				.userData(Base64.getEncoder().encodeToString(config.userDataBytes))
				.monitoring(RunInstancesMonitoringEnabled.builder().enabled(true).build()) // Für 7.5 ECTS
				.securityGroupIds(config.securityGroup)
				.subnetId(config.networkId)
				.build();

		RunInstancesResponse runResponse = ec2.runInstances(runRequest);
		Instance instance = runResponse.instances().get(0);
		MWVirtualMachine newVM = new MWVirtualMachine(instance.instanceId(), config.vmName,
				                                      instance.publicIpAddress(), MWCloudType.AWS);
		// TODO: ask state for this VM and enter it onto MWVM object
		// newVM.lastState =

		return newVM;
	}

	public void stopVM(MWVirtualMachine vm) throws MWCloudException {
		StopInstancesRequest request = StopInstancesRequest.builder()
				.instanceIds(vm.vmId)
				.build();

		ec2.stopInstances(request);
		System.out.printf("Successfully stopped instance %s", vm.vmId);
		return;
	}

	@Override
	public void deleteVM(MWVirtualMachine vm) throws MWCloudException {
		try {
			TerminateInstancesRequest terminateRequest = TerminateInstancesRequest.builder()
					.instanceIds(vm.vmId)
					.build();
			TerminateInstancesResponse response = ec2.terminateInstances(terminateRequest);
			List<InstanceStateChange> list = response.terminatingInstances();
			for (InstanceStateChange sc : list) {
				System.out.println("Successfully terminated VM with ID " + sc.instanceId());
			}

		} catch (Ec2Exception e) {
			MWCloudException exception = new MWCloudException(e.awsErrorDetails().errorMessage(), e);
			throw (exception);
		}
		return;
	}

	@Override
	public List<MWVirtualMachine> listVMs() throws MWCloudException {
		DescribeInstancesRequest describeRequest = DescribeInstancesRequest.builder().build();
		DescribeInstancesResponse response = ec2.describeInstances(describeRequest);
		List<MWVirtualMachine> vmList = new ArrayList<MWVirtualMachine>();
		MWVirtualMachine vm = null;
		String instanceName = "unknown-name";
		String instanceState = "unknown";
		try {
			for (Reservation reservation : response.reservations()) {
				for (Instance instance : reservation.instances()) {
					for (Tag tag : instance.tags()) {
						if(tag.key().equals("Name")) {
							instanceName = tag.value();
						}
					}
					vm = new MWVirtualMachine(instance.instanceId(),
							instanceName,
							instance.publicIpAddress(),
							MWCloudType.AWS);

					instanceState = instance.state().name().toString();
					vm.setLastState(MWVirtualMachineState.getStateAWS(instanceState));
					vmList.add(vm);
				}
			}
		} catch (Ec2Exception e) {
			MWCloudException exception = new MWCloudException(e.awsErrorDetails().errorMessage(), e);
			throw (exception);
		}

		return vmList;
	}

	@Override
	public Double getCPUUsage(MWVirtualMachine vm, int seconds) throws MWCloudException {
		/*
		 * TODO: Implement method
		 */
		return null;
	}

}
