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
    public volatile MWZooKeeperResponse cachedResponse;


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
        this.cachedResponse = null;
    }
    @Override
    public void run() {
        try {
            while (true) {
                System.out.println("\t[SERVER-WORKER] Waiting for input...");
                try {
                    MWZooKeeperRequest request = (MWZooKeeperRequest) in.readObject();
                    System.out.println("\t[SERVER-WORKER] Received request");
                    request.setClientId(this.clientId);
                    server.handleRequest(request);
                    Thread.sleep(5000);
                    System.out.println("\t[SERVER-WORKER] Sleep was not interrupted but is supposed to when response is coming in, need to look into that.");
                } catch (InterruptedException wake) {
                    System.out.println("\t[SERVER-WORKER] Thread was woken up. Send response.");
                    if(this.cachedResponse != null) {
                        out.writeObject(this.cachedResponse);
                        this.cachedResponse = null;
                    } else {
                        System.out.println("\t[SERVER-WORKER] Something went wrong, cachedResponse should have been set.");
                    }
                } catch (EOFException e) {
                    System.out.printf("\t[SERVER-WORKER] It seems the socket is closed, interrupt Thread %s.%n", Thread.currentThread().getName());
                    server.removeClient(clientId.toString());
                    server.removeWorkerThread(clientId.toString());
                    break;
                } 
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            System.out.printf("\t[SERVER-WORKER] Thread %s successfully interrupted.%n", Thread.currentThread().getName());
        }
    }


    public Thread getThread(){
        return Thread.currentThread();
    }

    // TODO: I don't know if this method gets executed if the Thread is sleeping
    public void returnResponse(MWZooKeeperResponse response) {
        this.cachedResponse = response;
    }
}
