package mw.hybridcloud;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mw.client.MWRegistryClient;
import mw.client.MWWebServiceException;

public class MWCloudController {

	private MWCloudPlatform platform = null;
	private MWCloudPlatform aws = null;
	private MWCloudPlatform osc = null;
	private final Map<String, MWVirtualMachine> knownVMs = new HashMap<>();
	private final MWRegistryClient registryClient;
	private final String userDataParameter = "RIGHTCOMMANDHERE";

	public MWCloudController() throws FileNotFoundException {
		aws = new MWCloudPlatformAWS();
		osc = new MWCloudPlatformOpenStack();
		registryClient = new MWRegistryClient();

		try {
			//Update VMs from Cloud
			updateMap(aws.listVMs());
			updateMap(osc.listVMs());

			//Start initial VM if no VM is running
			int nKnownVMs = knownVMs.size();
			if (nKnownVMs == 0) {
				System.out.println("No VM is running at the moment. Start initial VM in OSC...");
				platform = osc;
				String[] vm_info = {"start", "initial_vm", userDataParameter};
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
		String userData = "";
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

	private void updateMap(List<MWVirtualMachine> updatedVmList) {
		updatedVmList.forEach((vm) -> knownVMs.put(vm.vmName, vm));
	}

	private void getCPUUsage(String[] args) throws MWCloudException {
		if (args.length != 3) {
			throw new IllegalArgumentException("Usage: get-cpu <vm-name> <time in sec>");
		}
		String vmName = args[1];
		int time = Integer.parseInt(args[2]);
		MWVirtualMachine vm = knownVMs.get(vmName);
		if(vm == null) throw new MWCloudException("VM with this name does not exist.");

		double cpuUsage = 0;
		switch(vm.cloud) {
			case OSC:
				cpuUsage = osc.getCPUUsage(vm, time);
				break;
			case AWS:
				cpuUsage = aws.getCPUUsage(vm, time);
				break;
			default:
				throw new MWCloudException("VM has no assigned cloud.");
		}
		System.out.println(String.format("CPU Usage of machine %s is %f%%.", vm.vmName, cpuUsage*100));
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
