package mw.hybridcloud;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Iterator;

import mw.client.MWRegistryClient;
import mw.client.MWWebServiceException;

public class MWCloudController {

	private MWCloudPlatform platform = null;
	private MWCloudPlatform aws = null;
	private MWCloudPlatform osc = null;
	private final Map<String, MWVirtualMachine> knownVMs = new HashMap<>();
	private final MWRegistryClient registryClient;
	private final String USER_DATA_OSC = "RIGHTCOMMANDHERE";
	private final String USER_DATA_AWS = "RIGHTCOMMANDHERE";
	private final int MAX_AWS_VMS = 2;
	private final int CPU_UPPER_THRESHOLD = 90;
	private final int CPU_LOWER_THRESHOLD = 10;
	private final int MONITORING_INTERVAL = 30;
	private final String INITIAL_VM_NAME = "initial_vm";

	public MWCloudController() throws FileNotFoundException {
		aws = new MWCloudPlatformAWS();
		osc = new MWCloudPlatformOpenStack();
		registryClient = new MWRegistryClient();

		try {
			Map<String, MWVirtualMachine> updatedMap = updateMap();
			monitorVMs();
			//Start initial VM if no VM is running
			int nKnownVMs = knownVMs.size();
			if (nKnownVMs == 0) {
				System.out.println("No VM is running at the moment. Start initial VM in OSC...");
				platform = osc;
				String[] vm_info = {"start", INITIAL_VM_NAME, USER_DATA_OSC};
				startVM(vm_info);

				try {Thread.sleep(1000);}
				catch (Exception e) {e.printStackTrace();}
				osc.listVMs().forEach((vm) -> System.out.println(vm.toString()));
			} else if (nKnownVMs > 0) {
				System.out.println("There are running VMs: ");
				osc.listVMs().forEach((vm) -> System.out.println(vm.toString()));
				aws.listVMs().forEach((vm) -> System.out.println(vm.toString()));
			}
		} catch (MWCloudException e) {
			e.printStackTrace();
		}

	}

	private void startVM(String[] args) throws MWCloudException {
		String vmName = "unnamed-vm";
		String userData = "group=gruppe9;jar=MWTweetService.jar;class=mw.hybridcloud.MWTweetService;parameters=" +
				"http://0.0.0.0/tweetservice";
		if (args.length > 1)
			vmName = args[1];
		if (args.length > 2)
			userData = args[2];

		MWVirtualMachine vm = null;
		MWCloudType cloudType = null;

		if (platform instanceof MWCloudPlatformAWS) {
			cloudType = MWCloudType.AWS;
		} else if (platform instanceof MWCloudPlatformOpenStack) {
			cloudType = MWCloudType.OSC;
		}

		if (knownVMs.containsKey(vmName)) {
			System.out.println(String.format("VM '%s' already exists. VM is not created!", vmName));
			return;
		} else {
			// Start VM
			MWVirtualMachineConfig config = new MWVirtualMachineConfig(vmName, userData, cloudType);
			vm = platform.startVM(config);
			knownVMs.put(vmName, vm);
			// Register vm
			try {
				registryClient.createService("gruppe9", "twitter");
			} catch (MWWebServiceException e) {
				// TODO: If service already exists, continue
				e.printStackTrace();
			}
			try {
				registryClient.putValue("gruppe9", "twitter", vm.vmId, vm.address);
			} catch (MWWebServiceException e) {
				e.printStackTrace();
			}
			System.out.println(String.format("Created VM '%s'", vm.vmName));
		}
	}

	private void deleteVM(String[] args) throws MWCloudException {
		String vmName = "unnamed-vm";
		if (args.length > 1)
			vmName = args[1];

		MWVirtualMachine vm = knownVMs.get(vmName);
		if (vm == null) {
			System.out.println(String.format("VM '%s' does not exist", vmName));
			return;
		}

		switch (vm.cloud) {
			case AWS:
				aws.deleteVM(vm);
				break;
			case OSC:
				osc.deleteVM(vm);
				break;
		}
		// Deregister vm
		try {
			registryClient.deleteValue("gruppe9", "twitter", vm.vmId);
		} catch (MWWebServiceException e) {
			e.printStackTrace();
		}

		knownVMs.remove(vmName);
	}

	private void listVMs(String[] args) throws MWCloudException {
		List<MWVirtualMachine> updatedVmList = platform.listVMs();
		updatedVmList.forEach((vm) -> System.out.println(vm.toString()));
	}

	private Map<String, MWVirtualMachine> updateMap() {
		//Update VMs from Cloud
		List<MWVirtualMachine> updatedVmList;
		Map<String, MWVirtualMachine> updatedMap = new HashMap<String, MWVirtualMachine>();
		try{
			updatedVmList = osc.listVMs();
			updatedVmList.forEach((vm) -> updatedMap.put(vm.vmName, vm));
			updatedVmList = aws.listVMs();
			updatedVmList.forEach((vm) -> updatedMap.put(vm.vmName, vm));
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
			if (usage < 0.01) usage = 0.00;
			System.out.println(String.format("CPU usage: %s%%", usage));
		} catch (NullPointerException e) {
			System.out.println("Error: Unknown vm");
		}
	}


	private void monitorVMs() {
		//VM-Liste checken, Anzahl VMs in OSC und AWS überprüfen
		Map<String, MWVirtualMachine> updatedMap = updateMap();

		int oscCounter = 0, awsCounter = 0; /* Counter zählen Vms in der jeweiligen Cloud
			osc counter muss unter 2 bleiben -> automatisch wegen Lukas Implementierung
			aws counter muss unter MAX_AWS_VMS(2) bleiben.*/
		Map<String, Double> cpuMap = new HashMap<String, Double>();
		double usage = 0.;
		List<String> oscNames = new ArrayList<String>(),
				awsNames = new ArrayList<String>();
		MWVirtualMachine vm = null, initialInstance = null;
		String vmName = "";

		//Collect CPU usage for each listed VM, count the number of VMs and collect their names per cloud type
		for (Map.Entry<String, MWVirtualMachine> set : knownVMs.entrySet()) {
			vmName = set.getKey();
			vm = set.getValue();

			if(vmName.equals(INITIAL_VM_NAME)) initialInstance = vm;
			try {
				switch (vm.cloud) {
					case OSC:
						oscCounter++;
						usage = osc.getCPUUsage(vm, MONITORING_INTERVAL);
						oscNames.add(vmName);
						break;
					case AWS:
						awsCounter++;
						usage = aws.getCPUUsage(vm, MONITORING_INTERVAL);
						awsNames.add(vmName);
						break;
				}
				cpuMap.put(vmName, usage);
			} catch (MWCloudException e) {
				e.printStackTrace();
			}
		}

		//start second OSC VM
		if(oscCounter < 2 &&
				awsCounter == 0 &&
				cpuMap.get(INITIAL_VM_NAME) > CPU_UPPER_THRESHOLD) {
			platform = osc;
			String[] args = {"start", "second", USER_DATA_OSC};
			try {
				startVM(args);
			/*Mglw. wäre es sinnvoll, noch eine Methode startVm(MWVMConfig vm) im Controller zu adden, in der
			  das Adden in die Map und in die Registry aus startVm(String[] args) ausgelagert wird */
			} catch(MWCloudException e){
				e.printStackTrace();
			}
		}
	}


	private void setPlatform(String[] args) {
		if (args.length < 2)
			throw new IllegalArgumentException("Usage: set-platform <platform (i.e., AWS|(OPENSTACK|OSC)>");

		String reqPlatform = args[1].toLowerCase();

		switch (reqPlatform) {
			case "osc":
			case "openstack":
				platform = osc;
				break;
			case "aws":
				platform = aws;
				break;
			default:
				throw new IllegalArgumentException("Invalid cloud platform (must be AWS or OSC)");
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
			} catch (IllegalArgumentException iae) {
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

	private boolean processCommand(String[] args) throws MWCloudException {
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
