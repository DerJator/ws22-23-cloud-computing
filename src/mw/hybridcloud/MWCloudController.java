package mw.hybridcloud;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mw.client.MWRegistryClient;
import mw.client.MWWebServiceException;

public class MWCloudController {

	private MWCloudPlatform platform = null;
	private MWCloudPlatform aws;
	public MWCloudPlatform osc;
	private final Map<String, MWVirtualMachine> knownVMs = new HashMap<>();
	private final MWRegistryClient registryClient;
	private final int TWEET_SERVICE_PORT = 12345;
	private final String TWEET_SERVICE_PATH = "/tweetservice";
	private final String USER_DATA = "group=gruppe9;jar=MWTweetService.jar;class=mw.hybridcloud.MWTweetService;" +
			"parameters=http://0.0.0.0:" + TWEET_SERVICE_PORT + TWEET_SERVICE_PATH;
	private final int MAX_AWS_VMS = 2;
	private final int CPU_UPPER_THRESHOLD = 90;
	private final int CPU_LOWER_THRESHOLD = 10;
	private final int MONITORING_INTERVAL = 60;
	private final String INITIAL_VM_NAME = "initial";
	private static int monitoringCycle = 0;
	private final int[] lives = {5, 5};	// lives for aws1 and aws2 before they get removed for being underloaded

	public MWCloudController() throws FileNotFoundException {
		aws = new MWCloudPlatformAWS();
		osc = new MWCloudPlatformOpenStack();
		registryClient = new MWRegistryClient();

		try {
			Map<String, MWVirtualMachine> updatedMap = updateMap();

			// Start initial VM if no VM is running
			int nKnownVMs = knownVMs.size();
			int terminatedInstances = 0;
			for (String vmName : knownVMs.keySet()) {
				MWVirtualMachine vm = knownVMs.get(vmName);
				if (vm.lastState == MWVirtualMachineState.TERMINATED ||
						vm.lastState == MWVirtualMachineState.TERMINATING) {
					terminatedInstances++;
				}
			}
			if (nKnownVMs - terminatedInstances == 0) {
				System.out.println("No VM is running at the moment. Start initial VM in OSC...");
				try {
					startAndRegisterVM(INITIAL_VM_NAME, MWCloudType.OSC, USER_DATA);
					Thread.sleep(1000);
				} catch (Exception e) {
					e.printStackTrace();
				}
				osc.listVMs().forEach((vm) -> System.out.println(vm.toString()));
			} else if (nKnownVMs - terminatedInstances > 0) {
				System.out.println("There are running VMs: ");
				osc.listVMs().forEach((vm) -> System.out.println(vm.toString()));
				aws.listVMs().forEach((vm) -> System.out.println(vm.toString()));
			}
		} catch (MWCloudException e) {
			e.printStackTrace();
		}
		// MWCloudMonitor monitor = new MWCloudMonitor();
		// monitor.run();

		// Runnable monitor = () -> {
		/*
		 * while(true) {
		 * try{ Thread.sleep((long) 30e3); }
		 * catch(InterruptedException e) {
		 * e.printStackTrace();
		 * }
		 * monitorVMs();
		 * }
		 */
		// };
		// Thread cloudMonitor = new Thread(monitor);
		// cloudMonitor.start();
		// monitorVMs();
	}

	private void startVM(String[] args) throws MWCloudException, InterruptedException {
		String vmName = "";
		String userData = USER_DATA;
		if (args.length > 1)
			vmName = args[1];
		if (args.length > 2)
			userData = args[2];

		MWCloudType cloudType;
		if (platform instanceof MWCloudPlatformAWS) {
			cloudType = MWCloudType.AWS;
		} else if (platform instanceof MWCloudPlatformOpenStack) {
			cloudType = MWCloudType.OSC;
		} else {
			throw new MWCloudException("Cloud platform unknown. Can't start VM.");
		}
		startAndRegisterVM(vmName, cloudType, userData);
	}

	private void deleteVM(String[] args) {
		String vmName = "";
		if (args.length > 1)
			vmName = args[1];
		deleteAndDeregisterVM(vmName);
	}

	// Wrapper for easier delete inside of cloud controller
	private void deleteAndDeregisterVM(String vmName) {
		if (vmName.equals("")) {
			System.out.println("No VM name for deletion given.");
			return;
		}
		MWVirtualMachine vm = knownVMs.get(vmName);
		if (vm == null) {
			System.out.printf("VM '%s' does not exist%n", vmName);
			return;
		}
		try {
			switch (vm.cloud) {
				case AWS -> aws.deleteVM(vm);
				case OSC -> osc.deleteVM(vm);
			}
		} catch (MWCloudException e) {
			e.printStackTrace();
		}
		// Deregister vm
		knownVMs.remove(vmName);
		try {
			registryClient.deleteValue("gruppe9", "twitter", vm.vmId);
		} catch (MWWebServiceException e) {
			e.printStackTrace();
		}
		System.out.printf("Removed VM with name %s%n", vm.vmName);
	}

	private void startAndRegisterVM(String vmName, MWCloudType cloudType, String userData) throws InterruptedException {
		if (vmName.equals("")) {
			System.out.println("No VM name for starting given.");
			return;
		}
		switch (cloudType) {
			case OSC -> platform = osc;
			case AWS -> platform = aws;
		}

		MWVirtualMachine vm = knownVMs.get(vmName);
		boolean vmIsKnown = knownVMs.containsKey(vmName),
				vmIsTerminated = false;
		if(vm != null){
			vmIsTerminated = vm.isTerminated();
		}

		if(vmIsKnown && vmIsTerminated){
			knownVMs.remove(vmName);
		}
		if (vmIsKnown && !vmIsTerminated) {
			System.out.printf("VM '%s' already exists. VM is not created!%n", vmName);
		} else { // Start VM
			MWVirtualMachineConfig config = new MWVirtualMachineConfig(vmName, userData, cloudType);
			try {
				vm = platform.startVM(config);
			} catch (MWCloudException e) {
				e.printStackTrace();
			}
			// Thread.sleep(35000);	// Wait for 35 sek to ensure new vm is ready
			knownVMs.put(vmName, vm);
			// Register vm

			try {
				registryClient.createService("gruppe9", "twitter");
			} catch (MWWebServiceException e) {
				// TODO: If service already exists, continue
				e.printStackTrace();
			}
			try {
				String address = "http://" + vm.address + ":" + TWEET_SERVICE_PORT + TWEET_SERVICE_PATH;
				registryClient.putValue("gruppe9", "twitter", vm.vmId, address);
			} catch (MWWebServiceException e) {
				e.printStackTrace();
			}
			System.out.printf("Created VM '%s' in %s.%n", vm.vmName, cloudType.value);
		}
	}

	private void listVMs(String[] args) throws MWCloudException {
		List<MWVirtualMachine> updatedVmList = platform.listVMs();
		updatedVmList.forEach((vm) -> System.out.println(vm.toString()));
	}

	private Map<String, MWVirtualMachine> updateMap() {
		// Update VMs from Cloud
		List<MWVirtualMachine> updatedVmList;
		Map<String, MWVirtualMachine> updatedMap = new HashMap<String, MWVirtualMachine>();
		try {
			updatedVmList = osc.listVMs();
			updatedVmList.forEach((vm) -> updatedMap.put(vm.vmName, vm));
			updatedVmList = aws.listVMs();
			updatedVmList.forEach((vm) -> {
				if(!vm.isTerminated())
					updatedMap.put(vm.vmName, vm);
			});
		} catch (MWCloudException e) {
			e.printStackTrace();
		}
		knownVMs.clear();
		knownVMs.putAll(updatedMap);

		return updatedMap;
	}

	private void getCPUUsage(String[] args) throws MWCloudException {
		if (args.length < 3)
			throw new IllegalArgumentException("Usage:get-cpu <vm> <seconds>");
		String vmName = args[1];
		double usage = 0;
		int seconds = Integer.parseInt(args[2]);
		MWVirtualMachine vm = knownVMs.get(vmName);

		try {
			switch (vm.cloud) {
				case AWS -> usage = aws.getCPUUsage(vm, seconds);
				case OSC -> usage = osc.getCPUUsage(vm, seconds);
			}
			if (usage >= 0.) {
				System.out.printf("CPU usage: %.2f%%%n", usage);
			} else {
				System.out.println("Selected vm returned no CPU usage. Please try again later!");
			}
		} catch (NullPointerException e) {
			System.out.println("Error: Unknown vm");
		}
	}

	private void monitorVMs() throws InterruptedException {
		monitoringCycle++;
		System.out.printf("Start monitoring cycle %d%n", monitoringCycle);
		Map<String, MWVirtualMachine> updatedMap = updateMap();

		int oscCounter = 0, awsCounter = 0; // oscCounter !< 2, awsCounter !< MAX_AWS_VMs
		Map<String, Double> cpuMap = new HashMap<String, Double>();
		double usage = 0.;
		List<String> oscNames = new ArrayList<String>(),
				awsNames = new ArrayList<String>();
		MWVirtualMachine vm;
		String vmName;

		// Collect CPU usage for each listed VM, count the number of VMs and collect
		// their names per cloud type
		for (Map.Entry<String, MWVirtualMachine> set : updatedMap.entrySet()) {
			vmName = set.getKey();
			vm = set.getValue();
			if (vm.isTerminated()) {
				continue;	// Ignore terminated or terminating vms
			}

			try {
				switch (vm.cloud) {
					case OSC -> {
						oscCounter++;
						usage = osc.getCPUUsage(vm, MONITORING_INTERVAL);
						oscNames.add(vmName);
					}
					case AWS -> {
						awsCounter++;
						usage = aws.getCPUUsage(vm, MONITORING_INTERVAL);
						awsNames.add(vmName);
					}
				}
				cpuMap.put(vmName, usage);
			} catch (MWCloudException e) {
				e.printStackTrace();
			}
		}
		cpuMap.forEach((key, value) -> System.out.printf("VM: %s: %.2f%%%n", key, value));

		// Give values to reaction method
		int[] cloudCounters = { oscCounter, awsCounter };
		List[] vmNames = { oscNames, awsNames };

		reactToUsage(cpuMap, cloudCounters, vmNames);
	}

	private void reactToUsage(Map<String, Double> cpuMap, int[] cloudCounters, List<String>[] vmNameLists) throws InterruptedException {
		// Check distribution of CPU Usage and act accordingly
		String vmName;
		int oscCounter = cloudCounters[0], awsCounter = cloudCounters[1];
		List<String> oscNames = vmNameLists[0], awsNames = vmNameLists[1];
		double usage;

		System.out.printf("VMs counted: OSC=%d, AWS=%d \nOSC: %s, AWS: %s%n", oscCounter, awsCounter,
				oscNames.toString(), awsNames.toString());

		if (oscCounter == 0) {
			System.out.println("Start initial OSC instance, since none is running.");
			startAndRegisterVM(INITIAL_VM_NAME, MWCloudType.OSC, USER_DATA);
		} else if (oscCounter < 2) {
			// Before allowing to run AWS instances, use both instance slots on OSC
			if (awsCounter > 0) {
				System.out.println(
						"Instance(s) on AWS detected, while OSC instances are not used to capacity. Delete AWS instance(s).");
				awsNames.forEach(this::deleteAndDeregisterVM);
				// start second OSC VM if initial instance is overloaded
			} else if (awsCounter == 0 && cpuMap.get(INITIAL_VM_NAME) > CPU_UPPER_THRESHOLD) {
				System.out.println("Start second OSC VM, because initial instance is overloaded.");
				startAndRegisterVM("second", MWCloudType.OSC, USER_DATA);
			}
			// CASE: OSC is used to capacity
		} else {
			boolean bothOSCOverloaded = true, secondOSCUnderloaded = false,
					firstAWSOverloaded = false, secondAWSUnderloaded = false,
					firstAWSUnderloaded = false;
			// Find out if OSC instances are overloaded
			for (String name : oscNames) {
				usage = cpuMap.get(name);
				if (usage < CPU_UPPER_THRESHOLD)
					bothOSCOverloaded = false;
				if (!name.equals(INITIAL_VM_NAME) && usage < CPU_LOWER_THRESHOLD)
					secondOSCUnderloaded = true;
			}
			// Find out if AWS instance(s) overloaded/underloaded
			if (awsCounter >= 1) {
				usage = cpuMap.get(awsNames.get(0));
				if (usage > CPU_UPPER_THRESHOLD)
					firstAWSOverloaded = true;
				if (usage == -1.00) lives[0] -= 1;
				if ((usage != -1.00 && usage < CPU_LOWER_THRESHOLD) || (lives[0] <= 0 && usage < CPU_LOWER_THRESHOLD))
					firstAWSUnderloaded = true;
			}
			if (awsCounter > 1) {
				double usage2 = cpuMap.get(awsNames.get(1));
				if (usage2 == -1.00) lives[1] -= 1;
				if ((usage2 != -1.00 && usage2 < CPU_LOWER_THRESHOLD) || (lives[1] <= 0 && usage2 < CPU_LOWER_THRESHOLD))
					secondAWSUnderloaded = true;
			}

			// Check if OSC instances are both overloaded and if necessary, start new AWS instance
			if (bothOSCOverloaded)
				oscOverload: {
					platform = aws;
					if (awsCounter == 0) {
						vmName = "third";
					} else if (awsCounter == 1 && firstAWSOverloaded) {
						vmName = "fourth";
					} else {
						vmName = "";
						break oscOverload;
					}
					System.out.println("Start new AWS instance, because current instances are overloaded.");
					startAndRegisterVM(vmName, MWCloudType.AWS, USER_DATA);
				}
			else if (secondAWSUnderloaded) {
				System.out.println("Delete AWS instance because it is underloaded.");
				deleteAndDeregisterVM(awsNames.get(1));
			} else if (firstAWSUnderloaded) {
				System.out.println("Delete AWS instance because it is underloaded.");
				deleteAndDeregisterVM(awsNames.get(0));
			} else if (secondOSCUnderloaded && awsCounter == 0) {
				System.out.println("Delete second OSC instance because it is underloaded.");
				int init_ix = oscNames.indexOf(INITIAL_VM_NAME);
				deleteAndDeregisterVM(oscNames.get(1 - init_ix)); // get name of second instance
			}
		}
	}

	private void setPlatform(String[] args) {
		if (args.length < 2)
			throw new IllegalArgumentException("Usage: set-platform <platform (i.e., AWS|(OPENSTACK|OSC)>");

		String reqPlatform = args[1].toLowerCase();

		switch (reqPlatform) {
			case "osc", "openstack" -> platform = osc;
			case "aws" -> platform = aws;
			default -> throw new IllegalArgumentException("Invalid cloud platform (must be AWS or OSC)");
		}

		if (platform != null)
			System.out.println("Cloud platform \"" + reqPlatform + "\" successfully set.");
	}

	public void shell() {
		// Create input reader and process commands
		BufferedReader commandLine = new BufferedReader(new InputStreamReader(System.in));
		while (true) {
			// Print prompt
			if (platform instanceof MWCloudPlatformOpenStack)
				System.out.print("[OSC]> ");
			else if (platform instanceof MWCloudPlatformAWS)
				System.out.print("[AWS]> ");
			else
				System.out.print("[?]> ");

			System.out.flush();

			// Read next line
			String command;
			try {
				command = commandLine.readLine();
			} catch (IOException ioe) {
				break;
			}
			if (command == null)
				break;
			if (command.isEmpty())
				continue;

			// Prepare command
			String[] args = command.split(" ");
			if (args.length == 0)
				continue;
			args[0] = args[0].toLowerCase();

			// Process command
			try {
				boolean loop = processCommand(args);
				if (!loop)
					break;
			} catch (IllegalArgumentException | InterruptedException iae) {
				System.err.println(iae.getMessage());
			} catch (MWCloudException ce) {
				System.err.println("Cloud-platform error: " + ce.getMessage());
				ce.printStackTrace();
			}
		}

		// Close input reader
		try {
			commandLine.close();
		} catch (IOException ioe) {
			// Ignore
		}
	}

	private boolean processCommand(String[] args) throws MWCloudException, InterruptedException {
		switch (args[0]) {
			case "help":
			case "h":
				System.out.println("The following commands are available:\n"
						+ "  help                     Print this text\n"
						+ "  set-platform <aws|osc>   Set active cloud platform, can either be aws or osc (OpenStack)\n"
						+ "  start-vm <arguments>     Start vm on the active platform with given arguments\n"
						+ "  delete-vm <vm>           Delete vm\n"
						+ "  list-vms                 List vms\n"
						+ "  get-cpu <vm> <timespan>  Query cpu usage of vm\n"
						+ "  quit                     Exit this program");
				break;
			case "set-platform":
			case "sp":
				setPlatform(args);
				break;
			case "start-vm":
			case "start":
				if (this.platform != null)
					startVM(args);
				else
					System.out.println("Please set a platform first!");
				break;
			case "delete-vm":
			case "delete-vms":
			case "delete":
			case "del":
				if (this.platform != null)
					deleteVM(args);
				else
					System.out.println("Please set a platform first!");
				break;
			case "list-vms":
			case "list":
			case "lv":
			case "ls":
				if (this.platform != null)
					listVMs(args);
				else
					System.out.println("Please set a platform first!");
				break;
			case "get-cpu":
			case "get-cpuu":
			case "get-cpuusage":
			case "gc":
				if (this.platform != null)
					getCPUUsage(args);
				else
					System.out.println("Please set a platform first!");
				break;
			case "monitor":
				while (true) {
					int n = 0;
					try {
						n = System.in.available();
						System.in.readNBytes(n);
					} catch (IOException e1) {
						e1.printStackTrace();
					}
					if (n > 0) {
						break;
					}
					monitorVMs();
					try {
						Thread.sleep((long) 60e3);
					} catch (InterruptedException ignored) {
					}
				}
				break;
			case "exit":
			case "quit":
			case "x":
			case "q":
				return false;
			default:
				throw new IllegalArgumentException(
						"Unknown command: " + args[0] + "\nUse \"help\" to list available commands");
		}
		return true;
	}

	public static void main(String[] args) throws FileNotFoundException {
		MWCloudController cloudController = new MWCloudController();
		cloudController.shell();
	}

}

