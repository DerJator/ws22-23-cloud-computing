package mw.zookeeper;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.UUID;

public class MWZooKeeperCommunicationThread implements Runnable{

    private final MWZooKeeperServer server;
    private final ServerSocket serverSocket;

    public MWZooKeeperCommunicationThread(MWZooKeeperServer server) {
        this.server = server;
        this.serverSocket = server.getServerSocket();
    }

    @Override
    public void run() {
        MWZooKeeperClientWorker clientThread;

        while(!Thread.currentThread().isInterrupted()) {
            System.out.println("[SERVER] Waiting for new client to request connection...");
            try {
                Socket clientSocket = serverSocket.accept(); // Blocking call
                clientSocket.setTcpNoDelay(true);
                UUID clientId = UUID.randomUUID();
                System.out.printf("[SERVER] Connected to client with new id '%s'.%n", clientId);

                // Create new Thread Worker for new client
                clientThread = new MWZooKeeperClientWorker(clientSocket, server, clientId);
                server.addClient(String.valueOf(clientId), clientThread);
                server.addWorkerThread(clientId.toString(), clientThread.getThread());
                server.threadPool.execute(clientThread);
            } catch(Exception e) {
                System.out.println(e.getMessage());
            }
        }
        System.out.println("[SERVER] The Thread Pool is shut down.");
        server.threadPool.shutdown();
    }
}
