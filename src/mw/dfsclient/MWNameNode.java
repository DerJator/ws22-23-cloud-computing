package mw.dfsclient;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.inject.Singleton;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.client.Entity;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriBuilder;

import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.server.ResourceConfig;

@Singleton
@Path("namenode")
public class MWNameNode {
    private static final int PORT = 60998;

    private final Map<String, MWFileMetaData> files;

    public MWNameNode() {
        this.files = new HashMap<>();
    }

    @GET
    public Response listFiles() {
        return Response.ok(files.values()).build();
    }

    @GET
    @Path("{fileName}")
    public Response stat(@PathParam("fileName") String fileName) {
        return Response.ok(String.format("stats for file %s", fileName)).build();
    }

    @GET
    @Path("")
    public Response createFile() {
        return null;
    }

    @GET
    @Path("")
    public Response deleteFile() {
        return null;
    }

    public static void main(String[] args) {
        URI uri = UriBuilder.fromUri("http://[::]/").port(PORT).build();
        ResourceConfig config = new ResourceConfig(MWNameNode.class);
        GrizzlyHttpServerFactory.createHttpServer(uri, config);
    }
}
