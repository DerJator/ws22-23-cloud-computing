package mw.hybridcloud;

import mw.client.MWRegistryClient;
import mw.client.MWWebServiceException;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;
import java.util.ArrayList;


public class MWCloudController {
	
	private MWCloudPlatform platform = null;
	private MWCloudPlatform aws = null;
	private MWVirtualMachineConfig awsConfig = null;
	private MWCloudPlatform osc = null;
	private List<MWVirtualMachine> vmList = new ArrayList<MWVirtualMachine>();
	private final MWRegistryClient registryClient;
	
	public MWCloudController() throws FileNotFoundException {
		awsConfig = new MWVirtualMachineConfig("testname", "HelloWorld", "aws");
		aws = new MWCloudPlatformAWS();
		aws.setup(awsConfig);
		//TODO: Update vmList upon creation (using DescribeInstancesRequest for AWS)

		registryClient = new MWRegistryClient();
	}
	
	private void startVM(String[] args) throws MWCloudException {
		if(platform instanceof MWCloudPlatformAWS) {
			if (awsConfig == null) {
				System.out.println("awsConfig has not yet been initialized!");
				System.exit(1);
			} else {
				MWVirtualMachine newVm = aws.startVM(awsConfig);
				vmList.add(newVm);
				// Register vm
				try {
					registryClient.createService("gruppe9", "twitter");
				} catch (MWWebServiceException e) {
					// TODO: If service already exists, continue
					e.printStackTrace();
				}
				try {
					registryClient.putValue("gruppe9", "twitter", newVm.vmId, newVm.address);
				} catch (MWWebServiceException e) {
					e.printStackTrace();
				}

			}
		}
	}
	
	private void deleteVM(String[] args) throws MWCloudException {
		if(platform instanceof MWCloudPlatformAWS) {
			for(MWVirtualMachine vm : vmList){
				if(vm.vmName.equals(args[1]) || vm.vmId.equals(args[1])){
					aws.deleteVM(vm);
					// Deregister vm
					try {
						registryClient.deleteValue("gruppe9", "twitter", vm.vmId);
					} catch (MWWebServiceException e) {
						e.printStackTrace();
					}
					break;
				}
			}
		}
	}
	
	private void listVMs(String[] args) throws MWCloudException {
		for(MWVirtualMachine vm : vmList){
			System.out.println("____________");
			System.out.println("");
			System.out.println("NAME: " + vm.vmName);
			System.out.println("ID: " + vm.vmId);
			System.out.println("STATUS: " + vm.lastState);
			System.out.println("");
		}
	}
	
	private void getCPUUsage(String[] args) throws MWCloudException {
		/*
		 * TODO: Implement method (optional for 5.0 ECTS)
		 */
	}
	
	private void setPlatform(String[] args) {
		if(args.length < 2) throw new IllegalArgumentException("Usage: set-platform <platform (i.e., AWS|(OPENSTACK|OSC)>");
		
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
			System.out.println("Cloud platform \"" + reqPlatform  + "\" successfully set.");
	}
	
	public void shell() {
		// Create input reader and process commands
		BufferedReader commandLine = new BufferedReader(new InputStreamReader(System.in));
		while(true) {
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
			} catch(IOException ioe) {
				break;
			}
			if(command == null) break;
			if(command.isEmpty()) continue;
			
			// Prepare command
			String[] args = command.split(" ");
			if(args.length == 0) continue;
			args[0] = args[0].toLowerCase();
			
			// Process command
			try {
				boolean loop = processCommand(args);
				if(!loop) break;
			} catch(IllegalArgumentException iae) {
				System.err.println(iae.getMessage());
			} catch(MWCloudException ce) {
				System.err.println("Cloud-platform error: " + ce.getMessage());
				ce.printStackTrace();
			}
		}
		
		// Close input reader
		try {
			commandLine.close();
		} catch(IOException ioe) {
			// Ignore
		}
	}

	private boolean processCommand(String[] args) throws MWCloudException {
		switch(args[0]) {
		case "help":
		case "h":
			System.out.println("The following commands are available:\n"
					+ "  help                     Print this text\n"
					+ "  set-platform <aws|osc>   Set active cloud platform, can either be aws or osc (OpenStack)\n"
					+ "  start-vm <arguments>     Start vm on the active platform with given arguments\n"
					+ "  delete-vm <vm>           Delete vm\n"
					+ "  list-vms                 List vms\n"
					+ "  get-cpu <vm> <timespan>  Query cpu usage of vm\n"
					+ "  quit                     Exit this program"
			);
			break;
		case "set-platform":
		case "sp":
			setPlatform(args);
			break;
		case "start-vm":
		case "start":
			startVM(args);
			break;
		case "delete-vm":
		case "delete-vms":
		case "delete":
		case "del":
			deleteVM(args);
			break;
		case "list-vms":
		case "list":
		case "lv":
		case "ls":
			listVMs(args);
			break;
		case "get-cpu":
		case "get-cpuu":
		case "get-cpuusage":
		case "gc":
			getCPUUsage(args);
			break;
		case "exit":
		case "quit":
		case "x":
		case "q":
			return false;
		default:
			throw new IllegalArgumentException("Unknown command: " + args[0] + "\nUse \"help\" to list available commands");
		}
		return true;
	}
	
	public static void main(String[] args) throws FileNotFoundException {
		MWCloudController cloudController = new MWCloudController();
		cloudController.shell();
	}
	
}
