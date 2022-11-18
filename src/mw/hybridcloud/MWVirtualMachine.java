package mw.hybridcloud;

public class MWVirtualMachine {

	public final String vmId;
	public final String vmName;
	public final String address;
	public MWVirtualMachineState lastState;
	public MWCloudType cloud;

	public MWVirtualMachine(String vmId, String vmName, String address, MWCloudType cloud) {
		this.vmId = vmId;
		this.vmName = vmName;
		this.address = address;
		this.lastState = MWVirtualMachineState.UNKNOWN;
		this.cloud = cloud;
	}

	@Override
	public String toString() {
		return String.format(" ID: %s\t| NAME: %s\t| IP: %s\t| STATE: %s | CLOUD: %s ",
				                                     vmId, vmName, address, lastState.value, cloud.value);
	}

	public void setLastState(MWVirtualMachineState state){
		lastState = state;
	}
}
