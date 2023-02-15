package mw.zookeeper;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ConnectException;
import java.net.Socket;
import java.util.Arrays;
import java.util.Objects;


/**
 * Proxy class allowing a client to access the ZooKeeper service.
 * 
 * Note: The implementation of this class is not thread-safe.
 */
public class MWZooKeeper {

	// #####################
	// # ZOOKEEPER METHODS #
	// #####################

	public String create(String path, byte[] data, boolean ephemeral) throws MWZooKeeperException {
		MWZooKeeperRequest request = new MWZooKeeperRequest(MWZooKeeperOperation.CREATE, path);
		request.setData(data);
		request.setEphemeral(ephemeral);
		MWZooKeeperResponse response = sendReceive(request);
		return response.getPath(); // Throws an exception in case of error
	}

	public void delete(String path, int version) throws MWZooKeeperException {
		MWZooKeeperRequest request = new MWZooKeeperRequest(MWZooKeeperOperation.DELETE, path);
		request.setVersion(version);
		MWZooKeeperResponse response = sendReceive(request);
		response.getPath(); // Throws an exception in case of error
	}

	public MWZooKeeperStat setData(String path, byte[] data, int version) throws MWZooKeeperException {
		MWZooKeeperRequest request = new MWZooKeeperRequest(MWZooKeeperOperation.SET_DATA, path);
		request.setData(data);
		request.setVersion(version);
		MWZooKeeperResponse response = sendReceive(request);
		return response.getStat(); // Throws an exception in case of error
	}
	
	public byte[] getData(String path, MWZooKeeperStat stat) throws MWZooKeeperException {
		MWZooKeeperRequest request = new MWZooKeeperRequest(MWZooKeeperOperation.GET_DATA, path);
		MWZooKeeperResponse response = sendReceive(request);
		MWZooKeeperStat responseStat = response.getStat(); // Throws an exception in case of error
		if(responseStat == null) throw new MWZooKeeperException("The response did not include a stat object");
		responseStat.copyTo(stat);
		return response.getData();
	}


	// ##########################
	// # COMMUNICATION HANDLING #
	// ##########################

	private Socket socket;
	private ObjectOutputStream socketOutput;
	private ObjectInputStream socketInput;


	public void openConnection(String host, int port) throws IOException {
		System.out.println("[CLIENT] Trying to connect to server.");
		socket = new Socket(host, port);
		socket.setTcpNoDelay(true);
		socketOutput = new ObjectOutputStream(socket.getOutputStream());
		socketInput = new ObjectInputStream(socket.getInputStream());
	}
	
	public void closeConnection() throws IOException {
		socketOutput.close();
		socketInput.close();
		socket.close();
	}

	private MWZooKeeperResponse sendReceive(MWZooKeeperRequest request) throws MWZooKeeperException {
		// Check whether connection has been established
		if((socketOutput == null) || (socketInput == null)) throw new MWZooKeeperException("No connection to ZooKeeper. Please call openConnection() first.");
		
		// Exchange messages
		try {
			socketOutput.writeObject(request);
			socketOutput.flush();
			return (MWZooKeeperResponse) socketInput.readObject();
		} catch(Exception e) {
			throw new MWZooKeeperException(e.toString());
		}
	}

	/**
	 * Method to establish a connection with the given ZooKeeper server.
	 * @param serverIp server ip
	 * @param port port
	 * @return MWZookeper instance with an open connection.
	 */
	private static MWZooKeeper establishConnection(String serverIp, int port) {
		MWZooKeeper instance = new MWZooKeeper();
		try {
			instance.openConnection(serverIp, port);
			System.out.println("[CLIENT] Connected to server.");
		} catch(ConnectException ce) {
			System.err.println("[CLIENT] Could not reach server. Maybe it is not started yet?");
			return instance;
		} catch(Exception e) {
			e.printStackTrace();
		}
		return instance;
	}

	/**
	 * Test case to check if a node can be created.
	 * @param serverIp server ip
	 * @param port port
	 */
	public static void simpleTest(String serverIp, int port) {
		MWZooKeeper instance = establishConnection(serverIp, port);
		System.out.println("[INFO] Starting test.");
		String nodePath = "/test";
		MWZooKeeperResponse response;

		// Create test node
		MWZooKeeperRequest createRequest = new MWZooKeeperRequest(MWZooKeeperOperation.CREATE, nodePath);
		createRequest.setData(new byte[] {42});
		createRequest.setVersion(0);
		try {
			response = instance.sendReceive(createRequest);
			System.out.println("Got response: " + response.getPath());
			instance.socketOutput.close();
		} catch (MWZooKeeperException ze) {
			System.out.println(ze.getMessage());
		} catch(Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Test case to check if write operations take a significant longer time than read operations.
	 * @param serverIp server ip
	 * @param port port
	 */
	private static void testReadWriteTime(String serverIp, int port) {
		MWZooKeeper instance = establishConnection(serverIp, port);
		System.out.println("[INFO] Starting test.");
		String nodePath = "/test";
		MWZooKeeperResponse response;

		// Create node
		MWZooKeeperRequest createRequest = new MWZooKeeperRequest(MWZooKeeperOperation.CREATE, nodePath);
		createRequest.setData(new byte[] {42});
		createRequest.setVersion(0);
		try {
			response = instance.sendReceive(createRequest);
			if (!Objects.equals(response.getPath(), "/test"))
				System.err.println("[ERROR] Got unexpected response: " + response.getPath());
		} catch (MWZooKeeperException ze) {
			System.out.println(ze.getMessage());
		} catch(Exception e) {
			e.printStackTrace();
		}

		// Get write time
		long startWrite = System.nanoTime();
		for (int i = 0; i < 100; i++) {
			MWZooKeeperRequest writeRequest = new MWZooKeeperRequest(MWZooKeeperOperation.SET_DATA, nodePath);
			writeRequest.setData(new byte[]{42});
			writeRequest.setVersion(i);
			try {
				response = instance.sendReceive(writeRequest);
				if (!Objects.equals(response.getPath(), "/test"))
					System.err.println("[ERROR] Got unexpected response: " + response.getPath());
			} catch (MWZooKeeperException ze) {
				System.out.println(ze.getMessage());
				return;
			} catch(Exception e) {
				e.printStackTrace();
				return;
			}
		}
		long finishWrite = System.nanoTime();
		long timeElapsedWrite = finishWrite - startWrite;
		System.out.println("[INFO] Write process completed. Starting read process.");

		// Get read time
		long startRead = System.nanoTime();
		for (int i = 0; i < 100; i++) {
			MWZooKeeperRequest readRequest = new MWZooKeeperRequest(MWZooKeeperOperation.GET_DATA, nodePath);
			try {
				response = instance.sendReceive(readRequest);
				if (!Objects.equals(response.getPath(), "/test"))
					System.err.println("[ERROR] Got unexpected response: " + response.getPath());
			} catch (MWZooKeeperException ze) {
				System.out.println(ze.getMessage());
				return;
			} catch(Exception e) {
				e.printStackTrace();
				return;
			}
		}
		long finishRead = System.nanoTime();
		try {
			instance.socketOutput.close();
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		long timeElapsedRead = finishRead - startRead;
		System.out.println("[INFO] Read process completed.");

		System.out.printf("[INFO] Read time: %f sec \t Write time: %f sec.\n",
				timeElapsedRead / 1000000000f, timeElapsedWrite / 1000000000f);
//		if (timeElapsedRead * 1.1 < timeElapsedWrite)
//			System.out.println("[INFO] Test passed.");
//		else
//			System.out.println("[INFO] Test failed.");
	}

	/**
	 * Test case to prove it is possible that Zookeper returns old data.
	 * @param writeServerIp server ip of server who should receive the write request
	 * @param writePort port of to server who should receive the write request
	 * @param readServerIp server ip of server who should receive the read request
	 * @param readPort port of to server who should receive the read request
	 */
	private static void testConsistency(String writeServerIp, int writePort, String readServerIp, int readPort) {
		MWZooKeeper writeInstance = establishConnection(writeServerIp, writePort);
		MWZooKeeper readInstance = establishConnection(readServerIp, readPort);
		System.out.println("[INFO] Starting test.");
		String nodePath = "/test";
		MWZooKeeperResponse readResponse = null;
		String readData = null;
		String wroteData = null;

		// Set up create, write and read request
		MWZooKeeperRequest createRequest = new MWZooKeeperRequest(MWZooKeeperOperation.CREATE, nodePath);
		createRequest.setData(new byte[] {0});
		createRequest.setVersion(0);
		MWZooKeeperRequest writeRequest = new MWZooKeeperRequest(MWZooKeeperOperation.SET_DATA, nodePath);
		MWZooKeeperRequest readRequest = new MWZooKeeperRequest(MWZooKeeperOperation.GET_DATA, nodePath);

		// Send prepared requests
		try {
			writeInstance.sendReceive(createRequest);
			for (int i = 0; i < 100; i++) {
				writeRequest.setData(new byte[] {(byte) i});
				writeRequest.setVersion(i);
				writeInstance.sendReceive(writeRequest);
			}
			readResponse = readInstance.sendReceive(readRequest);
			readData = Arrays.toString(readResponse.getData());

			readResponse = writeInstance.sendReceive(readRequest);
			wroteData = Arrays.toString(readResponse.getData());

		} catch (MWZooKeeperException ze) {
			System.out.println(ze.getMessage());
		} catch(Exception e) {
			e.printStackTrace();
		}

		System.out.printf("[INFO] Last read data: %s\t Last wrote data: %s\n", readData, wroteData);

	}

	public static void main(String[] args) {
		if (args.length != 2) {
			System.err.println("Usage: MWZookeeper <Server-IP> <Port>");
			System.exit(1);
		}
		String serverIp = args[0];
		int port = Integer.parseInt(args[1]);

		// simpleTest(serverIp, port);
		// testReadWriteTime(serverIp, port);
		testConsistency(serverIp, port, "cip1e3.cip.cs.fau.de", 20000);
	}


}
