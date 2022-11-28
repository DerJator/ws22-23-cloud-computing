package mw.hybridcloud;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.ArrayList;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.*;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.ec2.waiters.Ec2Waiter;
import software.amazon.awssdk.core.waiters.WaiterResponse;
import software.amazon.awssdk.services.ec2.model.DescribeInstancesRequest;
import software.amazon.awssdk.services.ec2.model.DescribeInstancesResponse;
import software.amazon.awssdk.services.ec2.model.Ec2Exception;
import software.amazon.awssdk.services.ec2.model.Filter;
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
	private Ec2Waiter ec2Waiter;
	private CloudWatchClient cw;
	private Region region;

	public MWCloudPlatformAWS() {
		// Setup region
		region = Region.EU_WEST_1;
		ec2 = Ec2Client.builder()
				.region(region)
				.build();
		// Setup waiter
		ec2Waiter = Ec2Waiter.builder()
				.client(ec2)
				.build();
		// Setup CloudWatch
		cw = CloudWatchClient.builder().region(region).build();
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
		String instanceId = instance.instanceId();
		MWVirtualMachine newVM = new MWVirtualMachine(instanceId, config.vmName,
				                                      "undefined", MWCloudType.AWS);
		DescribeInstancesRequest describeRequest = DescribeInstancesRequest.builder()
				.filters(Filter.builder().name("instance-id").values(instanceId).build())
				.build();
		WaiterResponse waitResponse = ec2Waiter.waitUntilInstanceRunning(describeRequest);
		DescribeInstancesResponse describeResponse = ec2.describeInstances(describeRequest);
		newVM.address = describeResponse.reservations().get(0).instances().get(0).publicIpAddress();
		newVM.lastState = MWVirtualMachineState.RUNNING;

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
		Instant endTime = Clock.systemUTC().instant().truncatedTo(ChronoUnit.MILLIS);
		Instant startTime = endTime.minusSeconds(seconds);
		Dimension dimension = Dimension.builder().name("InstanceId").value(vm.vmId).build();
		// Get metric request for CPUUtilization (only average data)
		GetMetricStatisticsResponse res;
		try {
			GetMetricStatisticsRequest req = GetMetricStatisticsRequest.builder()
					.statistics(Statistic.AVERAGE)
					.metricName("CPUUtilization")
					.dimensions(dimension)
					.namespace("AWS/EC2")
					.period(60)
					.startTime(startTime)
					.endTime(endTime)
					.build();
			res = cw.getMetricStatistics(req);
		} catch (CloudWatchException e) {
			throw new MWCloudException(e.awsErrorDetails().errorMessage(), e);
		}
		if (res.datapoints().size() == 0) return -1.00;

		double average = 0.0;
		for (Datapoint dp : res.datapoints()) {
			average += dp.average();
		}
		average /= res.datapoints().size();
		average = Math.round(average * 100.0) / 100.0;	// Round to 2 decimal places
		return average;
	}

}
