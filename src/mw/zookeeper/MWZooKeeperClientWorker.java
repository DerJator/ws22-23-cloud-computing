package mw.zookeeper;

import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.UUID;

public class MWZooKeeperClientWorker implements Runnable {
    private final Socket client;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;
    private final MWZooKeeperServer server;
    private final UUID clientId;


    public MWZooKeeperClientWorker(Socket clientSocket, MWZooKeeperServer server, UUID clientId) throws MWZooKeeperException{
        this.client = clientSocket;
        this.server = server;
        this.clientId = clientId;
        try {
            out = new ObjectOutputStream(clientSocket.getOutputStream());
            in = new ObjectInputStream(clientSocket.getInputStream());
        } catch (Exception e) {
            throw new MWZooKeeperException(e.getMessage());
        }

    }
    @Override
    public void run() {
        MWZooKeeperResponse response;
        try {
            while (!Thread.currentThread().isInterrupted()) {
                System.out.println("\t[SERVER-WORKER] Waiting for input...");
                System.out.print("\t[SERVER-WORKER] ");
                try {
                    MWZooKeeperRequest request = (MWZooKeeperRequest) in.readObject();
                    System.out.println("Received request");
                    response = server.handleRequest(request);
                    out.writeObject(response);
                } catch (EOFException e) {
                    System.out.printf("It seems the socket is closed, interrupt Thread %s.%n", Thread.currentThread().getName());
                    server.removeClient(clientId.toString());
                    Thread.currentThread().interrupt();
                } 
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            System.out.printf("\t[SERVER-WORKER] Thread %s successfully interrupted.%n", Thread.currentThread().getName());
        }
    }
}
