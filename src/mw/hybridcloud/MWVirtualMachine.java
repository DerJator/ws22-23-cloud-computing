package mw.hybridcloud;

public class MWVirtualMachine {

	public final String vmId;
	public final String vmName;
	public final String address;
	public String lastState;
	public MWCloudType cloud;

	public MWVirtualMachine(String vmId, String vmName, String address, MWCloudType cloud) {
		this.vmId = vmId;
		this.vmName = vmName;
		this.address = address;
		this.lastState = "unknown";
		this.cloud = cloud;
	}

	@Override
	public String toString() {
		return String.format("%s | %s | %s | %s", vmId, vmName, address, lastState);
	}

}
