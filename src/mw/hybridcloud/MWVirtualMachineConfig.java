package mw.hybridcloud;

import java.io.FileReader;
import javax.json.*;

public class MWVirtualMachineConfig {

	private final String awsConfigPath = "./config-aws.json";
	private final String oscConfigPath = "./config-osc.json";

	public String vmName;

	public String imageName;
	public String imageId;

	public String flavorName;
	public String flavorId;

	public String networkName;
	public String networkId;

	public String securityGroup;
	public String keyName;

	public String userData;
	public byte[] userDataBytes;
	public String region;

	public JsonObject config;

	public MWVirtualMachineConfig(String vmName, String userData, MWCloudType cloudType) {
		this.vmName = vmName;
		this.userData = userData;
		this.userDataBytes = userData.getBytes();


		if (cloudType == MWCloudType.AWS) {
			try {
				JsonReader jsonReader = Json.createReader(new FileReader(awsConfigPath));
				this.config = jsonReader.readObject();
				jsonReader.close();
			} catch (Exception e) {
				e.printStackTrace();
				System.exit(1);
			}

		} else if (cloudType == MWCloudType.OSC) {
			try {
				JsonReader jsonReader = Json.createReader(new FileReader(oscConfigPath));
				this.config = jsonReader.readObject();
				jsonReader.close();
			} catch (Exception e) {
				e.printStackTrace();
				System.exit(1);
			}
		}

		imageName = config.getString("imageName");
		imageId = config.getString("imageId");
		flavorName = config.getString("flavorName");
		flavorId = config.getString("flavorId");
		networkName = config.getString("networkName");
		networkId = config.getString("networkId");
		securityGroup = config.getString("securityGroup");
		keyName = config.getString("keyName");
		region = config.getString("region");
	}

}
