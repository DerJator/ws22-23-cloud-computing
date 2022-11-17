package mw.hybridcloud;

import java.util.Base64;
import java.util.List;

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

	private MWVirtualMachineConfig config;
	private Ec2Client ec2;
	private TagSpecification spec;
	private Region region;

	public MWCloudPlatformAWS() {

	}

	@Override
	public void setup(MWVirtualMachineConfig config) {
		this.config = config;
		if (config.region.equals("eu-west-1")) {
			region = Region.EU_WEST_1;
		} else {
			System.out.println("You selected a region different from 'eu-west-1'. This is not possible.");
			System.exit(1);
		}
		// Setup region
		ec2 = Ec2Client.builder()
				.region(region)
				.build();

		// Setup name
		Tag tag = Tag.builder().key("Name").value(config.vmName).build();
		spec = TagSpecification.builder()
				.tags(tag)
				.resourceType("instance")
				.build();
	}

	@Override
	public MWVirtualMachine startVM(MWVirtualMachineConfig conf) throws MWCloudException {

		// Send request to start an instance
		RunInstancesRequest runRequest = RunInstancesRequest.builder()
				.imageId(config.imageId)
				.tagSpecifications(spec)
				.instanceType(config.flavorId)
				.minCount(1)
				.maxCount(1)
				.keyName(conf.keyName)
				.userData(Base64.getEncoder().encodeToString(conf.userDataBytes))
				.monitoring(RunInstancesMonitoringEnabled.builder().enabled(true).build()) // Für 7.5 ECTS
				.securityGroupIds(conf.securityGroup)
				.subnetId(conf.networkId)
				.build();

		RunInstancesResponse runResponse = ec2.runInstances(runRequest);
		String instanceId = runResponse.instances().get(0).instanceId();
		DescribeInstancesRequest describeRequest = DescribeInstancesRequest.builder().build();
		DescribeInstancesResponse response = ec2.describeInstances(describeRequest);
		try {
			// TODO: Move this to update function of VM states (not yet existing) and print
			// here only the info for new VM
			for (Reservation reservation : response.reservations()) {
				for (Instance instance : reservation.instances()) {
					System.out.println("Instance Id is " + instance.instanceId());
					System.out.println("Image id is " + instance.imageId());
					System.out.println("Instance type is " + instance.instanceType());
					System.out.println("Instance state name is " + instance.state().name());
					System.out.println("monitoring information is " + instance.monitoring().state());
					System.out.println("###################");
				}
			}
		} catch (Ec2Exception e) {
			MWCloudException exception = new MWCloudException(e.awsErrorDetails().errorMessage(), e);
			throw (exception);
		}
		MWVirtualMachine newVM = new MWVirtualMachine(instanceId, conf.vmName, "ADDRESS", "aws");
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
		/*
		 * TODO: Implement method
		 */
		return null;
	}

	@Override
	public Double getCPUUsage(MWVirtualMachine vm, int seconds) throws MWCloudException {
		/*
		 * TODO: Implement method
		 */
		return null;
	}

}
