package mw.dfsclient;

import java.io.*;
import java.nio.file.Paths;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import javax.ws.rs.client.Client;
import javax.ws.rs.client.ClientBuilder;
import javax.ws.rs.client.Entity;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriBuilder;

public class MWDFSClient {
	// JAX-RS HTTP Client to reach namenode specified at command line
	private final int BLOCK_SIZE = (int) Math.pow(2, 20);
	private final WebTarget namenode;
	public static final int DATAPORT = 12345; //TODO: Agree on Port for datanodes

	public MWDFSClient(String namenode_str) {
		Client client = ClientBuilder.newClient();
		namenode = client.target("http://" + namenode_str + "/namenode");
	}


	public WebTarget getDatanode(String hostAddress, int port){
		URI uri = UriBuilder.fromUri(hostAddress).port(port).build();
		return ClientBuilder.newClient().target(uri).path("datablock");
	}


	// ##############################
	// # LOW-LEVEL PROTOCOL HELPERS #
	// ##############################

	private void uploadBlock(byte[] block, String blockId, String hostAddress, int port) throws MWWebServiceException {
		WebTarget datanode = getDatanode(hostAddress, port);
		try {
			Response response = datanode.path(blockId).request()
					.post(Entity.entity(block, MediaType.APPLICATION_OCTET_STREAM));
			response.close();
			checkHTTPStatus(response);
		} catch(Exception e) {
			e.printStackTrace();
		}
	}

	private byte[] downloadBlock(String blockId, String hostAddress, int port) throws MWWebServiceException {
		byte[] block = null;
		WebTarget datanode = getDatanode(hostAddress, port);
		Response response = datanode.path(blockId).request().get();
		if(checkHTTPStatus(response)){
			block = response.readEntity(byte[].class);
		}
		response.close();
		return block;
	}

	private boolean checkHTTPStatus(Response response) {
		switch(response.getStatus()) {
			case 200 -> {
				System.out.println("OK - Request successful");
				return true;
			}
			case 400 -> System.out.println("Bad Request - Invalid name");
			case 409 -> System.out.println("This file is currently locked, try again.");
			case 413 -> System.out.println("Request Entity Too Large - Block exceeds block size of 2^20 bytes");
			default -> System.out.printf("Status-checking for %d is not yet implemented.", response.getStatus());
		}
		return false;
	}


	// ###########################
	// # COMMAND IMPLEMENTATIONS #
	// ###########################

	private void listFiles() throws MWWebServiceException {
		String[] fileNames = namenode.request().get(String[].class);
		for (String fileName : fileNames) {
			System.out.println(fileName);
		}
	}

	private void uploadFile(String path, int replicas) throws MWWebServiceException {
		// Load file from path
		String filename = Paths.get(path).getFileName().toString();
		byte[] byteFile = null;
		try {
			FileInputStream fis = new FileInputStream(path);
			DataInputStream dis = new DataInputStream(new BufferedInputStream(fis));
			byteFile = dis.readAllBytes();
		} catch (IOException e) {
			e.printStackTrace();
			return;
		}

		// Determine number of blocks and rest, initialize loop variables
		int nBlocks = byteFile.length / BLOCK_SIZE,
				restBlockSize = byteFile.length % BLOCK_SIZE,
				startIndex = 0;
		byte[] arraySlice = null;
		Response allocationResponse = null;
		MWBlockAddressWrapper addressWrapper = null;

		//Try to get lease
		Response leaseResponse = namenode.path(filename).path("lock").request().post(Entity.text(""));
		if(!checkHTTPStatus(leaseResponse)) {
			return;
		}
		String leaseID = leaseResponse.readEntity(String.class);
		leaseResponse.close();

		// Create Thread that sends request to renew lease after 90% of the lease duration
		Runnable runnable = () ->
		{
			while(!Thread.currentThread().isInterrupted()) {
				try {
					Thread.sleep((long) (0.9 * MWNameNode.LEASE_DURATION * 1000));
				} catch (InterruptedException e) {
					throw new RuntimeException(e);
				}
				namenode.path(String.format("%s/lock", filename))
						.queryParam("lease-id", leaseID)
						.request()
						.post(Entity.text(""));
			}
		};
		Thread leaseHolder = new Thread(runnable);
		leaseHolder.start();

		// Iterate through blocks, allocate a block ID and upload block to allocated datanode, special case for rest
		for(int i = 0; i <= nBlocks; i++) {
			startIndex = i * BLOCK_SIZE;
			if(i == nBlocks) {
				if(restBlockSize > 0) {
					arraySlice = Arrays.copyOfRange(byteFile, startIndex, startIndex + restBlockSize);
				} else {
					break;
				}
			} else {
				arraySlice = Arrays.copyOfRange(byteFile, startIndex, startIndex + BLOCK_SIZE);
			}
			allocationResponse = namenode.path(String.format("%s/alloc", filename)).request().post(Entity.text(""));
			addressWrapper = allocationResponse.readEntity(MWBlockAddressWrapper.class);
			allocationResponse.close();
			if(checkHTTPStatus(allocationResponse)) {
				uploadBlock(arraySlice, addressWrapper.blockID, addressWrapper.datanodeAddress, DATAPORT);
			} else {
				System.out.printf("Block no %d could not be allocated. HTTP error %d", i, allocationResponse.getStatus());
			}
		}
		leaseHolder.interrupt();
		//TODO: update file meta data in name node
		leaseResponse = namenode.path(filename).path("unlock").request().post(Entity.text(""));
		checkHTTPStatus(leaseResponse);
	}

	private void downloadFile(String path) throws MWWebServiceException {
		List<byte[]> fileBlocks = new ArrayList<>();
		// Get metadata
		Response response = namenode.path(path).request().get();
		if(!checkHTTPStatus(response))
			return;

		// Iterate through blocks and download each to assemble the file
		MWFileMetaData fileMetaData = response.readEntity(MWFileMetaData.class);
		List<MWFileMetaData.DataBlock> blockList = fileMetaData.getDataBlocks();
		byte[] assembledFile = new byte[fileMetaData.getSize()];
		int i = 0;
		for(MWFileMetaData.DataBlock block : blockList) {
			byte[] byteBlock = downloadBlock(block.getBlockId(), block.getHost(), block.getPort());
			for(byte b : byteBlock) {
				assembledFile[i] = b;
				i++;
			}
		}

		// Save file in specified path
		try {
			FileOutputStream fos = new FileOutputStream(path);
			DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(fos));
			dos.write(assembledFile);
		} catch(IOException e) {
			e.printStackTrace();
			System.out.printf("Could not save the file under '%s'", path);
		}
	}

	private void removeFile(String path) throws MWWebServiceException {
		Response response = namenode.path(path).request().delete();
		checkHTTPStatus(response);
	}


	// #########
	// # SHELL #
	// #########

	public void shell() {
		// Create input reader and process commands
		BufferedReader commandLine = new BufferedReader(new InputStreamReader(System.in));
		while(true) {
			// Print prompt
			System.out.print("[DFS]> ");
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
			String[] args = splitUnescapeArgs(command);
			if(args.length == 0) continue;
			args[0] = args[0].toLowerCase();

			try {
				// Process command
				boolean loop = processCommand(args);
				if(!loop) break;
			} catch(IllegalArgumentException iae) {
				System.err.println(iae.getMessage());
			} catch(MWWebServiceException wse) {
				System.err.println("Web service error: " + wse.getMessage());
			}
		}

		// Close input reader
		try {
			commandLine.close();
		} catch(IOException ioe) {
			// Ignore
		}
	}

	// Internal function for argument parsing. Do not use.
	private static String[] splitUnescapeArgs(String x) {
		boolean quoted = false, escaping = false;
		LinkedList<String> result = new LinkedList<>();
		StringBuilder sb = new StringBuilder();

		for (int i = 0; i < x.length(); i++) {
			Character c = x.charAt(i);

			if (escaping) {
				escaping = false;
				sb.append(c);
				continue;
			}

			if (c == '\\') { escaping = true; continue; }
			if (c == '"')  { quoted = ! quoted; continue; }
			if (Character.isWhitespace(c) && ! quoted) {
				if (sb.length() == 0) continue;

				result.add(sb.toString());
				sb = new StringBuilder();
				continue;
			}
			sb.append(c);
		}
		if (sb.length() > 0) result.add(sb.toString());
		return result.toArray(new String[0]);
	}

	private boolean processCommand(String[] args) throws MWWebServiceException {
		switch(args[0]) {
			case "help":
			case "h":
				System.out.println("The following commands are available:\n"
						+ "  help                     Print this text\n"
						+ "  list                     List current directory content\n"
						+ "  upload <file> [replicas] Uploads file to current directory\n"
						+ "  download <file>          Download given file\n"
						+ "  remove <file>            Delete given file\n"
						+ "  quit                     Exit this program"
				);
				break;
			case "list":
			case "ls":
				if (args.length > 1) throw new IllegalArgumentException("Usage: list");
				listFiles();
				break;
			case "upload":
			case "up":
			case "u":
				if(args.length < 2 || args.length > 3) throw new IllegalArgumentException("Usage: upload <file> [replicas]");

				int replicas = 1;
				if (args.length == 3) replicas = tryParseInt(args[2], -1);
				if (replicas < 1 || replicas > 100) {
					throw new IllegalArgumentException("Bad number of replicas specified.");
				}

				uploadFile(args[1], replicas);
				break;
			case "download":
			case "down":
			case "d":
				if (args.length != 2) throw new IllegalArgumentException("Usage: download <file>");
				downloadFile(args[1]);
				break;
			case "remove":
			case "rm":
				if (args.length != 2) throw new IllegalArgumentException("Usage: remove <file>");
				removeFile(args[1]);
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

	private static int tryParseInt(String str, int fallback) {
		try {
			return Integer.parseInt(str);
		} catch (NumberFormatException ignore) {}
		return fallback;
	}

	public static void main(String[] args) {
		System.out.println(args.length);
		if (args.length != 1) {
			System.err.println("Usage: MWDFSClient <namenode>");
			System.exit(1);
		}

		new MWDFSClient(args[0]).shell();
	}
}
