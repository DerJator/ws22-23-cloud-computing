package mw.hybridcloud;

public class MWVirtualMachine {

	public final String vmId;
	public final String vmName;
	public String address;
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
		String output = "";
		if(this.cloud == MWCloudType.OSC) {
			output = String.format(" ID: %s\t| NAME: %s\t| IP: %s\t| STATE: %s | CLOUD: %s ",
					vmId, vmName, address, lastState.value, cloud.value);
		} else if (this.cloud == MWCloudType.AWS) {
			output = String.format(" ID: %s\t\t\t| NAME: %s\t| IP: %s\t| STATE: %s | CLOUD: %s ",
					vmId, vmName, address, lastState.value, cloud.value);
		}
		return output;
	}

	public void setLastState(MWVirtualMachineState state){
		lastState = state;
	}

	public boolean isTerminated() {
		if(lastState == MWVirtualMachineState.TERMINATED || lastState == MWVirtualMachineState.TERMINATING)
			return true;
		return false;
	}
}
