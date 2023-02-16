package mw.zookeeper;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.HashMap;
import java.util.Properties;
import java.util.Scanner;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.apache.zookeeper.zab.MultiZab;
import org.apache.zookeeper.zab.Zab;
import org.apache.zookeeper.zab.ZabCallback;
import org.apache.zookeeper.zab.ZabStatus;

/**
 * Every ZKServer is a ZAB Callback object, read requests are delivered to the
 * Thread-Worker,
 * write requests are automatically forwarded to the leader via ZAB, the leader
 * creates a transaction which is delivered
 * to all replicas via ZAB. This transaction needs to be assigned to the right
 * Thread / client (the one that received the original
 * request) and then the thread creates a response.
 * Each MWZKServer holds one object of ZKImpl with which the ZK logic is
 * handled.
 * Server needs to remember clients that are connected by a unique ID.
 */

public class MWZooKeeperServer implements ZabCallback {
    // Connection
    private ServerSocket serverSocket;
    private int port;

    // Thread information
    public ExecutorService threadPool = Executors.newCachedThreadPool();
    private MWZooKeeperCommunicationThread commThread;
    private HashMap<String, MWZooKeeperClientWorker> clients;
    private HashMap<String, Thread> workerThreads;

    // Zookeeper information
    private boolean isLeader;
    private volatile ZabStatus status;
    private MWZooKeeperImpl zookeeper;
    private Zab zabNode;

    private boolean stopped = false;

    public MWZooKeeperServer(int port) throws IOException, InterruptedException {
        Properties zabProperties = new Properties();

        String myHostname = InetAddress.getLocalHost().getCanonicalHostName();
        Scanner scanner = new Scanner(new File("./zookeeper-replica-addresses.txt"));
        while (scanner.hasNextLine()) {
            String line = scanner.nextLine();
            if (line.isBlank())
                continue;

            String[] lineFields = line.split(" ");
            int id = Integer.parseInt(lineFields[0]);
            String hostname = lineFields[1];
            int replicaPort = Integer.parseInt(lineFields[2]);

            if (hostname.equals(myHostname)) {
                zabProperties.setProperty("myid", String.valueOf(id));
            }
            zabProperties.setProperty("peer" + id, String.format("%s:%d", hostname, replicaPort));
        }
        scanner.close();
        zabNode = new MultiZab(zabProperties, this);

        this.isLeader = false;
        this.port = port;
        this.clients = new HashMap<>();
        this.workerThreads = new HashMap<>();
        zookeeper = new MWZooKeeperImpl();
    }

    /**
     * On startup, the server initializes a CommunicationThread to handle inbound
     * first requests
     */
    public void startServer() throws MWZooKeeperException, IOException, InterruptedException {
        zabNode.startup();
        try {
            serverSocket = new ServerSocket(port);
        } catch (Exception e) {
            throw new MWZooKeeperException(e.getMessage());
        }

        // Start Communication Thread
        commThread = new MWZooKeeperCommunicationThread(this);
        commThread.run();
    }

    public void stop() {
        this.stopped = true;
        zabNode.shutdown();
    }

    /** Forward write requests to the leader, work on read requests locally */
    public void handleRequest(MWZooKeeperRequest request) {
        System.out.println("[INFO] Start to handle the request with status " + status + " and request version " +
                request.getVersion());
        MWZooKeeperResponse response;
        if (request.getOperation() != MWZooKeeperOperation.GET_DATA && this.status != ZabStatus.LEADING) {
            // A write request, forward request to leader
            zabNode.forwardRequest(request);
        } else if (request.getOperation() != MWZooKeeperOperation.GET_DATA) {
            // A write request and this node is leading, process request
            long zxid;
            MWZooKeeperTxn txn;
            synchronized (this) {
                zxid = zabNode.createZXID();
                txn = zookeeper.processWriteRequest((MWZooKeeperRequest) request, zxid);
            }
            zabNode.proposeTxn(txn, zxid);
        } else {
            // A read request, let this node work on it
            response = zookeeper.processReadRequest(request);
            UUID clientID = request.getClientId();
            MWZooKeeperClientWorker client = clients.get(clientID.toString());
            if (client != null) {
                client.returnResponse(response); // TODO: Interrupt Thread
            }
        }
    }

    public static int checkPortFromString(String portString) {
        int port = -1;
        try {
            port = Integer.parseInt(portString);
        } catch (NumberFormatException nfe) {
            System.err.println("The port must be a number with 5 digits");
            return -1;
        }
        if (!(port / 1e4 >= 1 && port / 1e5 < 1)) {
            System.err.println("The port must be a 5-digit number");
            return -1;
        }
        return port;
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        // Read cmd arguments
        if (args.length != 1) {
            System.err.println("Usage: MWZookeeperServer <Port>");
            System.exit(1);
        }

        // Get port from String
        int port = MWZooKeeperServer.checkPortFromString(args[0]);
        if (port == -1) // The specified port was not valid
            return;

        // Create and start server
        MWZooKeeperServer serverInstance = new MWZooKeeperServer(port);
        try {
            System.out.println("Starting server on port " + port);
            serverInstance.startServer();
        } catch (Exception e) {
            e.printStackTrace();
        }

    }

    public ServerSocket getServerSocket() {
        return this.serverSocket;
    }

    public void addClient(String id, MWZooKeeperClientWorker worker) {
        this.clients.put(id, worker);
    }

    public void addWorkerThread(String id, Thread worker) {
        workerThreads.put(id, worker);
    }

    public void removeWorkerThread(String id) {
        workerThreads.remove(id);
    }

    public void removeClient(String id) {
        this.clients.remove(id);
    }

    public void setLeader() {
        this.isLeader = true;
    }

    public void unsetLeader() {
        this.isLeader = false;
    }

    @Override
    public void deliverTxn(Serializable txn, long zxid) {
        MWZooKeeperResponse response = zookeeper.applyTxn((MWZooKeeperTxn) txn, zxid);
        UUID clientID = response.getClientID();
        MWZooKeeperClientWorker client = clients.get(clientID.toString());
        if (client != null) {
            client.cachedResponse.offer(response);
        } else {
            System.out.println("[INFO] No connection to the client for this txn.");
        }
    }

    @Override
    public void deliverRequest(Serializable request) {
        long zxid;
        MWZooKeeperTxn txn;
        synchronized (this) {
            zxid = zabNode.createZXID();
            txn = zookeeper.processWriteRequest((MWZooKeeperRequest) request, zxid);
        }
        zabNode.proposeTxn(txn, zxid);
        System.out.println("[INFO] Proposed txn.");
    }

    @Override
    public void status(ZabStatus status, String leader) {
        this.status = status;
    }

}
