package mw.client;

import javax.ws.rs.client.ClientBuilder;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.core.Response;

public class MWWebServiceClient extends MWShell {

    private WebTarget client = null;

    public MWWebServiceClient() {
        MWRegistryClient registryClient = new MWRegistryClient();
        String facebookAddress = null;
        try {
            facebookAddress = registryClient.getValue("i4", "facebook", "address");
        } catch (MWWebServiceException e) {
            e.printStackTrace();
        }
        System.out.println(facebookAddress);

        client = ClientBuilder.newClient().target(facebookAddress);
    }

    public String[] search(String string) throws MWWebServiceException {
        Response res = client.path("search").queryParam("string", string).request().get();
        String[] s = res.readEntity(String[].class);
        res.close();
        switch (res.getStatus()) {
            case 200:
                return s;
            case 400:
                System.out.println("[400] Bad Request");
                return new String[0];
            default:
                return null;
        }
    }

    public String getName(String id) throws MWWebServiceException {
        Response res = client.path("names").path(id).request().get();
        String s = res.readEntity(String.class);
        res.close();
        switch (res.getStatus()) {
            case 200:
                break;
            case 404:
                System.out.println("[404] Bad Request");
                break;
            default:
                return null;
        }
        return s;
    }

    public String[] getFriends(String id) throws MWWebServiceException {
        Response res = client.path("friends").path(id).request().get();
        String[] s = res.readEntity(String[].class);
        res.close();
        switch (res.getStatus()) {
            case 200:
                return s;
            case 404:
                System.out.println("[404] Not Found");
                return new String[0];
            default:
                return null;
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