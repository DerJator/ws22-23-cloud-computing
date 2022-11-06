package mw.path;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;

import javax.inject.Singleton;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriBuilder;
import javax.ws.rs.core.Response.Status;

import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.server.ResourceConfig;

import mw.client.MWRegistryClient;
import mw.client.MWWebServiceClient;
import mw.client.MWWebServiceException;

@Singleton
@Path("path")
public class MWPathServer {

    private static int PORT = 15243;

    private MWWebServiceClient serviceClient;

    public MWPathServer() {
        serviceClient = new MWWebServiceClient();
    }

    @GET
    @Path("{startID}/{endID}")
    public Response shortestPath(@PathParam("startID") String startID, @PathParam("endID") String endID) {

        HashMap<String, Collection<String>> startMap = new HashMap<>();
        HashMap<String, Collection<String>> endMap = new HashMap<>();

        ArrayDeque<String> idQueueStart = new ArrayDeque<>();
        ArrayDeque<String> idQueueEnd = new ArrayDeque<>();
        idQueueStart.add(startID);
        idQueueEnd.add(endID);
        int calls = 0;

        while (true) {
            if (startMap.containsKey(idQueueEnd.peek()) || endMap.containsKey(idQueueStart.peek())) {
                break;
            }
            try {
                calls += getFriends(idQueueStart, startMap);
                calls += getFriends(idQueueEnd, endMap);
            } catch (MWWebServiceException e) {
                return Response.status(Status.NOT_FOUND).build();
            }
        }

        Map<String, Collection<String>> unionMap = startMap;
        unionMap.putAll(endMap);
        ArrayList<String> cleanupList = new ArrayList<>();
        do {
            cleanupList.clear();
            unionMap.forEach((id, friends) -> {
                if (id == startID || id == endID)
                    return;

                int i = 0;
                for (String f : friends) {
                    if (unionMap.containsKey(f))
                        ++i;
                }
                if (i < 2)
                    cleanupList.add(id);
            });
            cleanupList.forEach(s -> unionMap.remove(s));
        } while (!cleanupList.isEmpty());

        String[] shortestPath = MWDijkstra.getShortestPath(startID, endID, unionMap);

        MWPath path = new MWPath(shortestPath, unionMap.size(), calls);

        return Response.ok(path).build();
    }

    private int getFriends(Queue<String> idQueue, Map<String, Collection<String>> map) throws MWWebServiceException {
        String currentID = idQueue.poll();

        if (null != map.putIfAbsent(currentID, new ArrayList<String>())) {
            return 0;
        }
        String[] currentIDFriendsArray = null;
        currentIDFriendsArray = serviceClient.getFriends(currentID);

        Collection<String> currentIDFriends = map.get(currentID);
        for (String id : currentIDFriendsArray) {
            currentIDFriends.add(id);
            idQueue.add(id);
        }

        return 1;
    }

    private static String getHostname() {
        try {
            return InetAddress.getLocalHost().getCanonicalHostName();
        } catch (UnknownHostException e) {
            e.printStackTrace();
        }
        return null;
    }

    private static int getPort() {
        return PORT;
    }

    public static void main(String[] args) throws MWWebServiceException {
        MWRegistryClient registryClient = new MWRegistryClient();
        try {
            registryClient.createService("gruppe9", "path");
            registryClient.putValue("gruppe9", "path", "address",
                    "http://" + getHostname() + ":" + getPort() + "/path");
        } catch (MWWebServiceException e) {
            throw new MWWebServiceException("Failed to register in the registry");
        }

        URI uri = UriBuilder.fromUri("http://[::]/").port(PORT).build();
        ResourceConfig config = new ResourceConfig(MWPathServer.class);
        GrizzlyHttpServerFactory.createHttpServer(uri, config);
    }
}
