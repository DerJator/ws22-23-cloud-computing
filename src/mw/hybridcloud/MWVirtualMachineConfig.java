package mw.hybridcloud;

import java.io.FileReader;

import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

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

	public JSONObject config;

	public MWVirtualMachineConfig(String vmName, String userData, String cloudType) {
		this.vmName = vmName;
		this.userData = userData;
		this.userDataBytes = userData.getBytes();
		JSONParser parser = new JSONParser();


		if (cloudType == "aws") {
			try {

				config = (JSONObject) parser.parse(new FileReader(awsConfigPath));
			} catch (Exception e) {
				e.printStackTrace();
				System.exit(1);
			}

		} else if (cloudType == "osc") {
			try {
				config = (JSONObject) parser.parse(new FileReader(oscConfigPath));
			} catch (Exception e) {
				e.printStackTrace();
				System.exit(1);
			}
		}

		imageName = (String) config.get("imageName");
		imageId = (String) config.get("imageId");
		flavorName = (String) config.get("flavorName");
		flavorId = (String) config.get("flavorId");
		networkName = (String) config.get("networkName");
		networkId = (String) config.get("networkId");
		securityGroup = (String) config.get("securityGroup");
		keyName = (String) config.get("keyName");
		region = (String) config.get("region");
	}

}
