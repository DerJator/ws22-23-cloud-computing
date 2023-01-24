package mw.zookeeper;

import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class MWZooKeeperClientWorker implements Runnable {
    private final Socket client;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;


    public MWZooKeeperClientWorker(Socket clientSocket) throws MWZooKeeperException{
        this.client = clientSocket;
        try {
            out = new ObjectOutputStream(clientSocket.getOutputStream());
            in = new ObjectInputStream(clientSocket.getInputStream());
        } catch (Exception e) {
            throw new MWZooKeeperException(e.getMessage());
        }

    }
    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                System.out.println("\t[SERVER-WORKER] Waiting for input...");
                System.out.print("\t[SERVER-WORKER] ");
                try {
                    MWZooKeeperRequest request = (MWZooKeeperRequest) in.readObject();
                    System.out.println("Received request");
                    handleRequest(request);
                } catch (EOFException e) {
                    System.out.printf("It seems the socket is closed, interrupt Thread %s.%n", Thread.currentThread().getName());
                    Thread.currentThread().interrupt();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            System.out.printf("\t[SERVER-WORKER] Thread %s successfully interrupted.%n", Thread.currentThread().getName());
        }
    }

    public void handleRequest(MWZooKeeperRequest request) throws MWZooKeeperException{
        // Handle request here
        System.out.println("\t[SERVER-WORKER] At the moment, there is no real implementation to handle a request, only a test one.");
        MWZooKeeperResponse response = new MWZooKeeperResponse();
        response.setPath("/TESTPFAD");
        try {
            System.out.println("\t[SERVER-WORKER] Send test response");
            out.writeObject(response);
        } catch(Exception e){
            throw new MWZooKeeperException(e.getMessage());
        }
    }
}
