package mw.path;

import java.io.FileNotFoundException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;

import javax.inject.Singleton;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.QueryParam;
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

    public MWPathServer() throws FileNotFoundException {
        serviceClient = new MWWebServiceClient();
    }

    @GET
    @Path("{startID}/{endID}")
    public Response shortestPath(@PathParam("startID") String startID, @PathParam("endID") String endID,
            @QueryParam("batching") @DefaultValue("false") String batchingParam) {
        boolean batching = batchingParam.equals("true") ? true : false;

        HashMap<String, Collection<String>> startMap = new HashMap<>();
        HashMap<String, Collection<String>> endMap = new HashMap<>();

        ArrayDeque<String> idQueueStart = new ArrayDeque<>();
        ArrayDeque<String> idQueueEnd = new ArrayDeque<>();
        idQueueStart.add(startID);
        idQueueEnd.add(endID);

        int calls = 0;

        if (batching) {
            HashSet<String> requestSet = new HashSet<>();
            ArrayList<String> nextRequests = new ArrayList<>();
            Map<String, HashSet<String>> newFriends = null;

            OUTER: while ((idQueueStart.size() | idQueueEnd.size()) > 0) {
                requestSet.clear();
                requestSet.addAll(idQueueStart);
                requestSet.addAll(idQueueEnd);
                String[] ids = requestSet.toArray(new String[requestSet.size()]);
                try {
                    newFriends = serviceClient.getFriends(ids);
                    ++calls;
                } catch (MWWebServiceException e) {
                    return Response.status(Status.BAD_REQUEST).build();
                }

                if (newFriends.size() != requestSet.size())
                    return Response.status(Status.BAD_REQUEST).build();

                for (String id : idQueueStart) {
                    if (endMap.containsKey(id))
                        break OUTER;

                    HashSet<String> newFriendsCurr = newFriends.get(id);
                    startMap.put(id, newFriendsCurr);
                    newFriendsCurr.forEach(friend -> {
                        if (!startMap.containsKey(friend))
                            nextRequests.add(friend);
                    });
                }
                idQueueStart.clear();
                idQueueStart.addAll(nextRequests);
                nextRequests.clear();

                for (String id : idQueueEnd) {
                    if (startMap.containsKey(id))
                        break OUTER;

                    HashSet<String> newFriendsCurr = newFriends.get(id);
                    endMap.put(id, newFriendsCurr);
                    newFriendsCurr.forEach(friend -> {
                        if (!endMap.containsKey(friend))
                            nextRequests.add(friend);
                    });
                }
                idQueueEnd.clear();
                idQueueEnd.addAll(nextRequests);
                nextRequests.clear();
            }
        } else {
            while ((idQueueStart.size() | idQueueEnd.size()) > 0) {
                if (startMap.containsKey(idQueueEnd.peek()) || endMap.containsKey(idQueueStart.peek())) {
                    break;
                }
                try {
                    calls += getFriends(idQueueStart, startMap);
                    calls += getFriends(idQueueEnd, endMap);
                } catch (MWWebServiceException e) {
                    return Response.status(Status.BAD_REQUEST).build();
                }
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
        if (shortestPath.length == 0)
            return Response.status(Status.NOT_FOUND).build();

        MWPath path = new MWPath(shortestPath, unionMap.size(), calls);

        return Response.ok(path).build();
    }

    private int getFriends(Queue<String> idQueue, Map<String, Collection<String>> map)
            throws MWWebServiceException {
        String currentID = idQueue.poll();

        if (null != map.putIfAbsent(currentID, new ArrayList<String>())) {
            return 0;
        }
        String[] currentIDFriendsArray = null;
        currentIDFriendsArray = serviceClient.getFriends(currentID);

        // reduces the number of IDs but increases calls
        // boolean safeToDelete = true;
        // for (String s : currentIDFriendsArray) {
        // if (!map.containsKey(s))
        // safeToDelete = false;
        // }
        // if (safeToDelete) {
        // // map.remove(currentID);
        // return 1;
        // }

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

    public static void main(String[] args) throws MWWebServiceException, FileNotFoundException {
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
        // config.register(MWErrorHandler.class);
        GrizzlyHttpServerFactory.createHttpServer(uri, config);
    }
}
