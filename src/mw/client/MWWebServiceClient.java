package mw.client;

import javax.ws.rs.ProcessingException;
import javax.ws.rs.client.ClientBuilder;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.core.Response;

import mw.path.MWPath;

public class MWWebServiceClient extends MWShell {

    private WebTarget facebookClient = null;
    private WebTarget pathClient = null;
    MWRegistryClient registryClient = null;

    public MWWebServiceClient() {
        registryClient = new MWRegistryClient();
        String facebookAddress = null;
        String pathAddress = null;
        try {
            facebookAddress = registryClient.getValue("i4", "facebook", "address");
            pathAddress = registryClient.getValue("gruppe9", "path", "address");
        } catch (MWWebServiceException e) {
            e.printStackTrace();
        }

        facebookClient = ClientBuilder.newClient().target(facebookAddress);
        pathClient = ClientBuilder.newClient().target(pathAddress);
    }

    public String[] search(String string) throws MWWebServiceException {
        Response res = facebookClient.path("search").queryParam("string", string).request().get();
        String[] s = res.readEntity(String[].class);
        res.close();
        switch (res.getStatus()) {
            case 200:
                return s;
            case 400:
                throw new MWWebServiceException("[400 Bad Request]");
            default:
                throw new MWWebServiceException("[Unknown Status Code]");
        }
    }

    public String getName(String id) throws MWWebServiceException {
        Response res = facebookClient.path("names").path(id).request().get();
        String s = res.readEntity(String.class);
        res.close();
        switch (res.getStatus()) {
            case 200:
                break;
            case 404:
                throw new MWWebServiceException("[404 Not Found]");
            default:
                throw new MWWebServiceException("[Unknown Status Code]");
        }
        return s;
    }

    public String[] getFriends(String id) throws MWWebServiceException {
        Response res = facebookClient.path("friends").path(id).request().get();
        String[] s = res.readEntity(String[].class);
        res.close();
        switch (res.getStatus()) {
            case 200:
                return s;
            case 404:
                throw new MWWebServiceException("[404 Not Found]");
            default:
                throw new MWWebServiceException("[Unknown Status Code]");
        }
    }

    public MWPath getPath(String startID, String endID) throws MWWebServiceException {
        Response res = pathClient.path(startID).path(endID).request().get();
        MWPath pathWrapper = null;
        try {
            pathWrapper = res.readEntity(MWPath.class);
        } catch (ProcessingException e) {
        }
        res.close();
        switch (res.getStatus()) {
            case 200:
                return pathWrapper;
            case 404:
                throw new MWWebServiceException("[404 Not Found]");
            default:
                throw new MWWebServiceException("[Unknown Status Code]");
        }
    }

    @Override
    protected boolean processCommand(String[] args) throws MWWebServiceException {
        switch (args[0]) {
            case "help":
                System.out.println("The following commands are available:\n"
                        + "  help\n"
                        + "  search <string>\n"
                        + "  friends <id>\n"
                        + "  get-name <id>\n"
                        + "  path <startID> <endID>\n"
                        + "  quit");
                break;
            case "h":
                break;
            case "search":
            case "s":
                if (args.length < 2)
                    throw new IllegalArgumentException("Usage: search <string>");
                String[] IDs = search(args[1]);
                for (String id : IDs)
                    System.out.println(id);
                break;
            case "friends":
            case "f":
                if (args.length < 2)
                    throw new IllegalArgumentException("Usage: friends <id>");
                String[] friendIDs = getFriends(args[1]);
                for (String id : friendIDs)
                    System.out.println(id);
                break;
            case "get-name":
            case "gn":
                if (args.length < 2)
                    throw new IllegalArgumentException("Usage: get-name <id>");
                String name = getName(args[1]);
                System.out.println(name);
                break;
            case "path":
            case "p":
                if (args.length < 3)
                    throw new IllegalArgumentException("Usage: path <startID> <endID>");
                MWPath pathWrapper = getPath(args[1], args[2]);
                String[] shortestPath = pathWrapper.getPath();
                System.out.println("\nPath:\n");
                for (String s : shortestPath) {
                    System.out.println(s + "\t" + getName(s));
                }
                System.out.println();
                System.out.println("Number of IDs: " + pathWrapper.getNumberOfIDs());
                System.out.println("Number of Calls: " + pathWrapper.getNumberOfCalls());
                System.out.println("");

                registryClient.createService("gruppe9", "path");
                registryClient.putValue("gruppe9", "path", "number-of-ids",
                        String.valueOf(pathWrapper.getNumberOfIDs()));
                registryClient.putValue("gruppe9", "path", "number-of-calls",
                        String.valueOf(pathWrapper.getNumberOfCalls()));
                break;
            case "exit":
            case "quit":
            case "x":
            case "q":
                return false;
            default:
                throw new IllegalArgumentException(
                        "Unknown command: " + args[0] + "\nUse \"help\" to list available commands");
        }
        return true;
    }

    public static void main(String[] args) {
        MWWebServiceClient webServiceClient = new MWWebServiceClient();
        webServiceClient.shell();
    }
}