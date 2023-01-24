package mw.zookeeper;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MWZooKeeperServer {

    private ServerSocket serverSocket;
    private static ExecutorService threadPool = Executors.newCachedThreadPool();
    private boolean stopped = false;

    public void startServer(int port) throws MWZooKeeperException {
        try {
            serverSocket = new ServerSocket(port);
        } catch (Exception e) {
            throw new MWZooKeeperException(e.getMessage());
        }

        MWZooKeeperClientWorker clientThread;
        // Loop that waits for new client connection in each iteration
        while(!this.stopped) {
                System.out.println("[SERVER] Waiting for new client to request connection...");
            try {
                Socket clientSocket = serverSocket.accept();
                System.out.println("[SERVER] Connected to client.");
                clientSocket.setTcpNoDelay(true);
                clientThread = new MWZooKeeperClientWorker(clientSocket);
                threadPool.execute(clientThread);
            } catch(Exception e) {
                throw new MWZooKeeperException(e.getMessage());
            }
        }
        System.out.println("[SERVER] The Thread Pool is shut down.");
        threadPool.shutdown();
    }

    public void stop(){
        this.stopped = true;
    }

    public int checkPortFromString(String portString) {
        int port = -1;
        try {
            port = Integer.parseInt(portString);
        } catch (NumberFormatException nfe) {
            System.err.println("The port must be a number with 5 digits");
            return -1;
        }
        if(!(port / 1e4 >= 1 && port / 1e5 < 1)) {
            System.err.println("The port must be a 5-digit number");
            return -1;
        }
        return port;
    }

    public static void main(String[] args) {
        // Read cmd arguments
        if (args.length != 1) {
            System.err.println("Usage: MWZookeeperServer <Port>");
            System.exit(1);
        }
        // Get port from String
        MWZooKeeperServer serverInstance = new MWZooKeeperServer();
        int port = serverInstance.checkPortFromString(args[0]);
        if(port == -1) // The specified port was not valid
            return;
        // Start server
        try {
            System.out.println("Starting server on port " + port);
            serverInstance.startServer(port);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}

