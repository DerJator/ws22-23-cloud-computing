package mw.hybridcloud;

import java.util.List;

public interface MWCloudPlatform {

	public MWVirtualMachine startVM(MWVirtualMachineConfig conf) throws MWCloudException;
	
	public void deleteVM(MWVirtualMachine vm_ref) throws MWCloudException;
	
	public List<MWVirtualMachine> listVMs() throws MWCloudException;

	public Double getCPUUsage(MWVirtualMachine vm, int seconds) throws MWCloudException;

	public void setup(MWVirtualMachineConfig config);
}
