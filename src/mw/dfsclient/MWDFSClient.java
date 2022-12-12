package mw.dfsclient;

import java.io.*;
import java.net.ConnectException;
import java.nio.file.Paths;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import javax.print.attribute.standard.Media;
import javax.ws.rs.ProcessingException;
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
	public static final int DATAPORT = 38667;
	String currentBlockID = "";

	public MWDFSClient(String namenodeAddress) {
		Client client = ClientBuilder.newClient();
		URI uri = UriBuilder.fromUri("http://" + namenodeAddress).port(MWNameNode.PORT).build();
		namenode = client.target(uri).path("/namenode");
	}


	public WebTarget getDatanode(String hostAddress, int port){
		URI uri = UriBuilder.fromUri("http://" + hostAddress).port(port).build();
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
			throw new MWWebServiceException(e.getCause());
		}
	}

	private byte[] downloadBlock(String blockId, String hostAddress, int port) throws MWWebServiceException {
		byte[] block = null;
		WebTarget datanode = getDatanode(hostAddress, port);
		try {
			Response response = datanode.path(blockId).request().get();
			if(checkHTTPStatus(response)){
				block = response.readEntity(byte[].class);
			}
			response.close();
		} catch (ProcessingException pe) {
			System.out.println("Data node not reachable. Try to use next node...");
		}
		return block;
	}

	private boolean checkHTTPStatus(Response response) {
		switch(response.getStatus()) {
			case 200 -> {
				//System.out.println("OK - Request successful");
				return true;
			}
			case 400 -> System.out.println("Bad Request - Invalid name");
			case 401 -> System.out.println("Bad Request - Number of replica too high");
			case 404 -> System.out.println("No File Found");
			case 409 -> System.out.println("This file is currently locked, try again.");
			case 413 -> System.out.println("Request Entity Too Large - Block exceeds block size of 2^20 bytes");
			case 500 -> System.out.println("Internal Server Error");
			default -> System.out.printf("Status-checking for %d is not yet implemented.%n", response.getStatus());
		}
		return false;
	}

	// Function to lock or unlock a file and give error message, returns "ERROR" if lease action fails
	private String editFileLease(String filename, String action, String leaseID) {
		String returnVal = "ERROR";
		if(!(action.equals("lock") || action.equals("unlock"))) {
			System.out.println("This action is not defined for a file lock.");
			return returnVal;
		}
		WebTarget target = namenode.path(filename).path(action);
		if(!leaseID.equals(""))
			target = target.queryParam("lease-id", leaseID);
		Response response = target.request().post(Entity.text(""));
		boolean responseOk = checkHTTPStatus(response);
		if(responseOk && action.equals("lock")) {
			returnVal = response.readEntity(String.class);
		} else if(responseOk){
			returnVal = "EMPTY";
		} else {
			System.out.println("Lease action was not successful.");
		}
		response.close();

		return returnVal;
	}



	// ###########################
	// # COMMAND IMPLEMENTATIONS #
	// ###########################

	private void listFiles() throws MWWebServiceException {
		Response response = namenode.request().get();
		if(checkHTTPStatus(response)) {
			String[] fileNames = response.readEntity(String[].class);
			for (String fileName : fileNames) {
				System.out.println(fileName);
			}
		}
	}

	private void uploadFile(String path, int replicas) throws MWWebServiceException {
		// Check if there are enough data nodes for given  number of replicas
		Response replicationResponse = namenode.path("replication").path(String.valueOf(replicas)).request().get();
		replicationResponse.close();
		if(!checkHTTPStatus(replicationResponse)) {
			return;
		}

		// Load file from path
		String filename = Paths.get(path).getFileName().toString();
		byte[] byteFile = null;
		try {
			FileInputStream fis = new FileInputStream(path);
			DataInputStream dis = new DataInputStream(new BufferedInputStream(fis));
			byteFile = dis.readAllBytes();
		} catch (IOException e) {
			System.out.printf("The file '%s' cannot be found!%n", filename);
			return;
		}

		byte[] arraySlice = null;
		Response allocationResponse = null;
		MWBlockAddressWrapper addressWrapper = null;

		// Try to get lease
		final String leaseID = editFileLease(filename, "lock", "");
		if(leaseID.equals("ERROR"))
			return;

		// Create Thread that sends request to renew lease after 90% of the lease duration
		Runnable runnable = () ->
		{
			while(!Thread.currentThread().isInterrupted()) {
				if(editFileLease(filename, "lock", leaseID).equals("ERROR")) {
					System.out.println("Renewing lease has failed.");
					break;
				}
				try {
					Thread.sleep((long) (0.9 * MWNameNode.LEASE_DURATION * 1000));
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		};
		Thread leaseHolder = new Thread(runnable);
		leaseHolder.start();

		// Determine number of blocks and rest, initialize loop variables
		int nBlocks = byteFile.length / BLOCK_SIZE,
				restBlockSize = byteFile.length % BLOCK_SIZE,
				startIndex, currentBlockSize,
				port = DATAPORT;
		boolean fileUploaded = true, oneBlockUploaded;

		// Iterate through blocks, allocate a block ID and upload block to allocated datanode, special case for rest
		for(int i = 0; i <= nBlocks; i++) {
			// Slice part of file into block
			startIndex = i * BLOCK_SIZE;
			if(i == nBlocks) {
				if(restBlockSize > 0)
					currentBlockSize = restBlockSize;
				else
					break;
			} else {
				currentBlockSize = BLOCK_SIZE;
			}
			arraySlice = Arrays.copyOfRange(byteFile, startIndex, startIndex + currentBlockSize);

			// Allocate block ID and upload block
			oneBlockUploaded = false;
			for (int repIdx = 0; repIdx < replicas; repIdx++) {
				allocationResponse = namenode.path(String.format("%s/alloc", filename))
						.request()
						.post(Entity.text(""));
				addressWrapper = allocationResponse.readEntity(MWBlockAddressWrapper.class);
				allocationResponse.close();
				if (repIdx == 0) {
					currentBlockID = addressWrapper.blockID;
				}
				if (checkHTTPStatus(allocationResponse)) {
					try {
						uploadBlock(arraySlice, currentBlockID, addressWrapper.datanodeAddress, port);
						oneBlockUploaded = true;
					} catch (MWWebServiceException e) {
						e.printStackTrace();
						System.out.printf("Upload of block no %d failed.", i);
					}
				} else {
					System.out.printf("Block no %d could not be allocated. HTTP error %d%n", i, allocationResponse.getStatus());
				}

				Response metadataResponse = namenode.path(filename).path("commit")
						.queryParam("lease-id", leaseID)
						.queryParam("append-block", currentBlockID)
						.queryParam("block-node-host", addressWrapper.datanodeAddress)
						.queryParam("block-node-port", port)
						.request().post(Entity.text(""));
				if (!checkHTTPStatus(metadataResponse)) {
					System.out.println("Update of file meta data failed. Stop upload.");
					return;
				}
				metadataResponse.close();
			}
			if(!oneBlockUploaded)
				fileUploaded = false;
			Response metadataResponse = namenode.path(filename).path("commit")
					.queryParam("lease-id", leaseID)
					.queryParam("size-inc", currentBlockSize)
					.request().post(Entity.text(""));
			if (!checkHTTPStatus(metadataResponse)) {
				System.out.println("Update of file meta data failed. Stop upload.");
				leaseHolder.interrupt();
				return;
			}
			metadataResponse.close();
		}
		leaseHolder.interrupt();

		// Unlock file
		if(editFileLease(filename, "unlock", leaseID).equals("ERROR"))
			return;
		if(fileUploaded)
			System.out.printf("Successfully uploaded file '%s'.%n", path);
	}

	private void downloadFile(String path) throws MWWebServiceException {
		// Get metadata
		Response response = namenode.path(path).request().get();
		if(!checkHTTPStatus(response))
			return;

		// Iterate through blocks and download each to assemble the file
		MWFileMetaData fileMetaData = response.readEntity(MWFileMetaData.class);
		List<DataBlock> blockList = fileMetaData.getDataBlocks();
		System.out.println(blockList.size());
		System.out.println(fileMetaData.getSize());
		byte[] assembledFile = new byte[fileMetaData.getSize()];
		int i = 0;
		for(DataBlock block : blockList) {
			// Consider other replicas if byteBlock remains null
			byte[] byteBlock = null;
			for (int try_replica = 0; try_replica < block.getHosts().size(); try_replica++) {
				System.out.printf("Search for replica #%s", try_replica);
				byteBlock = downloadBlock(
						block.getId(), block.getHosts().get(try_replica), block.getPorts().get(try_replica));
				if (byteBlock != null) break;	// Found a useful replica
			}
			if (byteBlock == null) throw new MWWebServiceException("Unable to download the file.");
			System.out.println(byteBlock.length);
			for(byte b : byteBlock) {
				assembledFile[i] = b;
				i++;
				if (i == fileMetaData.getSize()) break;
			}
		}
		// Save file in specified path
		try {
			new File("dfs-download").mkdirs();
			FileOutputStream fos = new FileOutputStream("dfs-download/" + path);
			DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(fos));
			dos.write(assembledFile);
			System.out.printf("Successfully downloaded '%s' into 'dfs-download/%s'%n", path, path);
		} catch(IOException e) {
			e.printStackTrace();
			System.out.printf("Could not save the file under '%s'%n", path);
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
