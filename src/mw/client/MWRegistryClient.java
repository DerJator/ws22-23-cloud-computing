package mw.client;

import java.io.File;
import java.io.FileNotFoundException;
import java.net.URI;
import java.util.Scanner;

import javax.ws.rs.client.ClientBuilder;
import javax.ws.rs.client.Entity;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriBuilder;

import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;

public class MWRegistryClient extends MWShell {

	private static final String URI = "http://i4mw.informatik.uni-erlangen.de/";
	private static final int PORT = 18080;

	private WebTarget client = null;

	public MWRegistryClient() throws FileNotFoundException {
		URI uri = UriBuilder.fromUri(URI).port(PORT).build();
		client = ClientBuilder.newClient().target(uri).path("registry");
		Scanner scanner = new Scanner(new File("./.credentials.txt"));
		String username = scanner.nextLine();
		String password = scanner.nextLine();
		scanner.close();
		HttpAuthenticationFeature af = HttpAuthenticationFeature.basic(username, password);
		client.register(af);
	}

	// ##########
	// # GROUPS #
	// ##########

	public String[] listGroups() throws MWWebServiceException {
		Response res = client.request().get();
		String[] s = res.readEntity(String[].class);
		res.close();
		switch (res.getStatus()) {
			case 200:
				return s;
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	// ############
	// # SERVICES #
	// ############

	public String[] listServices(String group) throws MWWebServiceException {
		Response res = client.path(group).request().get();
		String[] s = res.readEntity(String[].class);
		res.close();
		switch (res.getStatus()) {
			case 200:
				return s;
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	public void createService(String group, String service) throws MWWebServiceException {
		Response res = client.path(group).path(service).request().put(Entity.text(""));
		res.close();
		switch (res.getStatus()) {
			case 200:
				break;
			case 400:
				throw new MWWebServiceException("[400 Bad Request]");
			case 401:
				throw new MWWebServiceException("[401 Unauthorized]");
			case 403:
				throw new MWWebServiceException("[403 Forbidden]");
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	public void deleteService(String group, String service) throws MWWebServiceException {
		Response res = client.path(group).path(service).request().delete();
		res.close();
		switch (res.getStatus()) {
			case 200:
				break;
			case 400:
				throw new MWWebServiceException("[400 Bad Request]");
			case 401:
				throw new MWWebServiceException("[401 Unauthorized]");
			case 403:
				throw new MWWebServiceException("[403 Forbidden]");
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	// ###########
	// # ENTRIES #
	// ###########

	public String[] listKeys(String group, String service) throws MWWebServiceException {
		Response res = client.path(group).path(service).request().get();
		String[] s = res.readEntity(String[].class);
		res.close();
		switch (res.getStatus()) {
			case 200:
				return s;
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	public String getValue(String group, String service, String key) throws MWWebServiceException {
		Response res = client.path(group).path(service).path(key).request().get();
		String s = res.readEntity(String.class);
		res.close();
		switch (res.getStatus()) {
			case 200:
				return s;
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	public void putValue(String group, String service, String key, String value) throws MWWebServiceException {
		Response res = client.path(group).path(service).path(key).request().put(Entity.text(value));
		res.close();
		switch (res.getStatus()) {
			case 200:
				break;
			case 400:
				throw new MWWebServiceException("[400 Bad Request]");
			case 401:
				throw new MWWebServiceException("[401 Unauthorized]");
			case 403:
				throw new MWWebServiceException("[403 Forbidden]");
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			case 413:
				throw new MWWebServiceException("[413 Request Entity Too Large]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	public void deleteValue(String group, String service, String key) throws MWWebServiceException {
		Response res = client.path(group).path(service).path(key).request().delete();
		res.close();
		switch (res.getStatus()) {
			case 200:
				break;
			case 400:
				throw new MWWebServiceException("[400 Bad Request]");
			case 401:
				throw new MWWebServiceException("[401 Unauthorized]");
			case 403:
				throw new MWWebServiceException("[403 Forbidden]");
			case 404:
				throw new MWWebServiceException("[404 Not Found]");
			default:
				throw new MWWebServiceException("[Unknown Status Code]");
		}
	}

	// ###################
	// # PATH STATISTICS #
	// ###################

	private void printPathStatistics() throws MWWebServiceException {
		System.out.println("  Group  |  #IDs  | #Calls");
		System.out.println("---------+--------+--------");
		String[] groups = listGroups();
		for (String group : groups) {
			// Get ID statistics
			String numberOfIDs;
			try {
				numberOfIDs = getValue(group, "path", "number-of-ids");
			} catch (MWWebServiceException wse) {
				numberOfIDs = "";
			}

			// Get call statistics
			String numberOfCalls;
			try {
				numberOfCalls = getValue(group, "path", "number-of-calls");
			} catch (MWWebServiceException wse) {
				numberOfCalls = "";
			}

			// Print statistics
			if (numberOfIDs.isEmpty() && numberOfCalls.isEmpty())
				continue;
			System.out.println(String.format("%-8s | %6s | %6s", group, numberOfIDs, numberOfCalls));
		}
	}

	// #########
	// # SHELL #
	// #########

	@Override
	protected boolean processCommand(String[] args) throws MWWebServiceException {
		switch (args[0]) {
			case "help":
			case "h":
				System.out.println("The following commands are available:\n"
						+ "  help\n"
						+ "  list-groups\n"
						+ "  list-services <group>\n"
						+ "  create-service <group> <service>\n"
						+ "  delete-service <group> <service>\n"
						+ "  list-keys <group> <service>\n"
						+ "  get-value <group> <service> <key>\n"
						+ "  put-value <group> <service> <key> <value>\n"
						+ "  delete-value <group> <service> <key>\n"
						+ "  path-statistics\n"
						+ "  quit");
				break;
			case "list-groups":
			case "lg":
				String[] groups = listGroups();
				for (String group : groups)
					System.out.println(group);
				break;
			case "list-services":
			case "ls":
				if (args.length < 2)
					throw new IllegalArgumentException("Usage: list-services <group>");
				String[] services = listServices(args[1]);
				for (String service : services)
					System.out.println(service);
				break;
			case "create-service":
			case "cs":
				if (args.length < 3)
					throw new IllegalArgumentException("Usage: create-service <group> <service>");
				createService(args[1], args[2]);
				break;
			case "delete-service":
			case "ds":
				if (args.length < 3)
					throw new IllegalArgumentException("Usage: delete-service <group> <service>");
				deleteService(args[1], args[2]);
				break;
			case "list-keys":
			case "l":
				if (args.length < 3)
					throw new IllegalArgumentException("Usage: list-keys <group> <service>");
				String[] keys = listKeys(args[1], args[2]);
				for (String key : keys)
					System.out.println(key);
				break;
			case "get-value":
			case "g":
				if (args.length < 4)
					throw new IllegalArgumentException("Usage: get-value <group> <service> <key>");
				String value = getValue(args[1], args[2], args[3]);
				System.out.println(value);
				break;
			case "put-value":
			case "p":
				if (args.length < 5)
					throw new IllegalArgumentException("Usage: put-value <group> <service> <key> <value>");
				putValue(args[1], args[2], args[3], args[4]);
				break;
			case "delete-value":
			case "d":
				if (args.length < 4)
					throw new IllegalArgumentException("Usage: delete-value <group> <service> <key>");
				deleteValue(args[1], args[2], args[3]);
				break;
			case "path-statistics":
			case "ps":
				printPathStatistics();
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

	// ########
	// # MAIN #
	// ########

	public static void main(String[] args) throws FileNotFoundException {
		MWRegistryClient registry = new MWRegistryClient();
		registry.shell();
	}

}
