package mw.hybridcloud;

import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import mw.client.MWRegistryClient;
import mw.client.MWWebServiceException;

public class MWTweetTargetSource {
	private final MWRegistryClient registryClient;

	public MWTweetTargetSource() throws FileNotFoundException {
		registryClient = new MWRegistryClient();
	}

	public List<String> queryTweetTargets() {
		List<String> tweetTargets = new ArrayList<>();

		try {
			String[] targetKeyList = registryClient.listKeys("gruppe9", "twitter");
			for (String targetKey : targetKeyList) {
				tweetTargets.add(registryClient.getValue("gruppe9", "twitter", targetKey));
			}
		} catch (MWWebServiceException e) {
			e.printStackTrace();
			return null;
		}
		return tweetTargets;
	}
}
