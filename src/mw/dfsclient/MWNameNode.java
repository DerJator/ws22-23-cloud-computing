package mw.dfsclient;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import javax.inject.Singleton;
import javax.ws.rs.DELETE;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.QueryParam;
import javax.ws.rs.client.Entity;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.Response.Status;
import javax.ws.rs.core.UriBuilder;

import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.server.ResourceConfig;

import mw.dfsclient.MWNameNodeJournal.JournalEntryType;
import mw.path.MWErrorHandler;

@Singleton
@Path("namenode")
public class MWNameNode {
    public static final int PORT = 60998;
    public static final int LEASE_DURATION = 60;

    private final ReadWriteLock rwLock;
    final Lock rLock;
    final Lock wLock;

    final Map<String, MetaDataLockStatusWrapper> files;
    // basically we only need a Set. But the atomic putIfAbsent method of Map is
    // quite convenient for synchronization. So we use a map and put this UNASSIGNED
    // constant as value so we can differentiate between previous mapping was "null"
    // or non-existent
    final Map<String, MWFileMetaData> allocatedBlockIds;
    static final MWFileMetaData UNASSIGNED = new MWFileMetaData("");

    private static final List<String> dataNodes = new ArrayList<>();
    private static int currentDataNode = 0;
    private static final String alphanum = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final SecureRandom secRandom = new SecureRandom();

    private final MWNameNodeJournal journal;

    public MWNameNode() throws FileNotFoundException {
        this.files = new HashMap<>();
        this.allocatedBlockIds = new ConcurrentHashMap<>();
        rwLock = new ReentrantReadWriteLock();
        rLock = rwLock.readLock();
        wLock = rwLock.writeLock();
        this.journal = new MWNameNodeJournal("journal", this);
        try {
            this.journal.loadJournal();
        } catch (IOException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
    }

    private static void addDataNode(String node) {
        dataNodes.add(node);
    }

    private static String getNextDataNode() {
        String r = dataNodes.get(currentDataNode);
        currentDataNode = (currentDataNode + 1) % dataNodes.size();

        return r;
    }

    @GET
    public Response listFiles() {
        rLock.lock();

        if (files.isEmpty()) {
            rLock.unlock();
            return Response.status(Status.NOT_FOUND).build();
        }

        String[] f = new String[files.size()];
        int i = 0;
        for (MetaDataLockStatusWrapper metaWrapper : files.values()) {
            f[i] = String.format("name: %s\t%s", metaWrapper.getMetaData().getName(),
                    metaWrapper.getMetaData().getSize());
            ++i;
        }

        rLock.unlock();
        return Response.ok(f).build();
    }

    @GET
    @Path("replication/{replica}")
    public Response requestReplication(@PathParam("replica") String replica) {
        if (Integer.parseInt(replica) <= dataNodes.size()) {
            return Response.ok().build();
        }
        return Response.status(Status.fromStatusCode(401)).build();
    }

    @GET
    @Path("{fileName}")
    public Response stat(@PathParam("fileName") String fileName) {
        rLock.lock();
        MetaDataLockStatusWrapper w = files.get(fileName);
        rLock.unlock();
        if (w == null) {
            return Response.status(Status.NOT_FOUND).build();
        } else {
            return Response.ok(w.getMetaData()).build();
        }
    }

    @POST
    @Path("{fileName}/lock")
    public synchronized Response lockFile(@PathParam("fileName") String fileName,
            @QueryParam("lease-id") @DefaultValue("") String leaseId) {
        wLock.lock();

        MetaDataLockStatusWrapper newFileWrapper = new MetaDataLockStatusWrapper();
        MetaDataLockStatusWrapper oldEntry = files.putIfAbsent(fileName, newFileWrapper);
        if (oldEntry == null) {
            // create new file and lock it
            newFileWrapper.setMetaData(new MWFileMetaData(fileName));
            newFileWrapper.setLockStatus(new LockStatus());

            wLock.unlock();

            journal.writeJournal(newFileWrapper, null, JournalEntryType.CreateFile);
            return Response.ok(newFileWrapper.getLockStatus().getLeaseId()).build();
        } else {
            // file already exists. try to lock it or refresh lease
            boolean locked = oldEntry.getLockStatus().isValid();

            if (locked) {
                if (leaseId.equals(oldEntry.getLockStatus().getLeaseId())) {
                    // refresh lock
                    oldEntry.getLockStatus().refreshLease();

                    wLock.unlock();

                    journal.writeJournal(oldEntry, null, JournalEntryType.RefreshLock);
                    return Response.ok(Entity.text(oldEntry.getLockStatus().getLeaseId())).build();
                } else {
                    // file is locked by other client
                    wLock.unlock();
                    return Response.status(Status.CONFLICT).build();
                }
            } else {
                // lock file
                oldEntry.setLockStatus(new LockStatus());
                wLock.unlock();

                journal.writeJournal(oldEntry, null, JournalEntryType.LockFile);
                return Response.ok(Entity.text(oldEntry.getLockStatus().getLeaseId())).build();
            }
        }
    }

    // TODO REMOVE
    // just here for testing purposes
    @GET
    @Path("{fileName}/lock-status")
    public synchronized Response lockStatus(@PathParam("fileName") String fileName) {
        return Response.ok(Entity.text(String.valueOf(files.get(fileName).getLockStatus().isValid()))).build();
    }

    @POST
    @Path("{fileName}/unlock")
    public synchronized Response unlockFile(@PathParam("fileName") String fileName,
            @QueryParam("lease-id") @DefaultValue("") String leaseId) {
        MetaDataLockStatusWrapper w = files.get(fileName);
        if (w == null || !w.getLockStatus().isValid())
            return Response.status(Status.NOT_FOUND).build();

        if (leaseId.equals(w.getLockStatus().getLeaseId())) {
            w.getLockStatus().invalidate();

            journal.writeJournal(w, null, JournalEntryType.UnlockFile);
            return Response.ok().build();
        } else {
            return Response.status(Status.FORBIDDEN).build();
        }
    }

    @POST
    @Path("{fileName}/alloc")
    public Response allocateBlock(@PathParam("fileName") String fileName) {
        String id;
        do {
            int length = 32;
            StringBuilder sb = new StringBuilder(length);
            for (int i = 0; i < length; ++i)
                sb.append(alphanum.charAt(secRandom.nextInt(alphanum.length())));

            id = sb.toString();
        } while (allocatedBlockIds.putIfAbsent(id, UNASSIGNED) != null);

        MWBlockAddressWrapper addressWrapper = null;
        try {
            addressWrapper = new MWBlockAddressWrapper(id, getNextDataNode());
        } catch (IndexOutOfBoundsException e) {
            System.out.println("Could not allocate block because no datanode address was given upon creation!");
            return Response.status(Status.INTERNAL_SERVER_ERROR).build();
        }

        journal.writeJournal(null, id, JournalEntryType.AllocBlock);
        return Response.ok(addressWrapper).build();
    }

    @POST
    @Path("{fileName}/commit")
    public Response updateMetaData(@PathParam("fileName") String fileName,
            @QueryParam("lease-id") @DefaultValue("") String leaseId,
            @QueryParam("size-inc") @DefaultValue("") String sizeInc,
            @QueryParam("append-block") @DefaultValue("") String blockId,
            @QueryParam("block-node-host") @DefaultValue("") String nodeHost,
            @QueryParam("block-node-port") @DefaultValue("") String nodePort) {
        MetaDataLockStatusWrapper w = files.get(fileName);
        if (w == null)
            return Response.status(Status.NOT_FOUND).build();
        if (!w.getLockStatus().isValid() || !w.getLockStatus().getLeaseId().equals(leaseId))
            return Response.status(Status.CONFLICT).build();
        if ((!blockId.equals("") || !nodeHost.equals("") || !nodePort.equals(""))
                && !(!blockId.equals("") && !nodeHost.equals("") && !nodePort.equals(""))) {
            return Response.status(Status.BAD_REQUEST).build();
        }

        MWFileMetaData metaData = w.getMetaData();

        if (!sizeInc.equals("")) {
            metaData.increaseSize(Integer.parseInt(sizeInc));
            journal.writeJournal(w, null, JournalEntryType.UpdateMetaDataSize);
        }

        if (!blockId.equals("") && !nodeHost.equals("") && !nodePort.equals("")) {
            metaData.appendDataBlock(blockId, nodeHost, Integer.parseInt(nodePort));
            journal.writeJournal(w, blockId, JournalEntryType.UpdateMetaDataBlock);
        }

        return Response.ok().build();
    }

    @DELETE
    @Path("{fileName}")
    public synchronized Response deleteFile(@PathParam("fileName") String fileName) {
        wLock.lock();

        MetaDataLockStatusWrapper w = files.get(fileName);
        if (w == null) {
            wLock.unlock();
            return Response.status(Status.NOT_FOUND).build();
        }

        if (w.getLockStatus().isValid()) {
            wLock.unlock();
            return Response.status(Status.CONFLICT).build();
        }

        files.remove(fileName);
        wLock.unlock();

        journal.writeJournal(w, null, JournalEntryType.DeleteFile);
        return Response.ok().build();
    }

    public static void main(String[] args) {
        for (String node : args) {
            addDataNode(node);
        }

        URI uri = UriBuilder.fromUri("http://[::]/").port(PORT).build();
        ResourceConfig config = new ResourceConfig(MWNameNode.class);
        // config.register(MWErrorHandler.class);
        GrizzlyHttpServerFactory.createHttpServer(uri, config);
    }

    class MetaDataLockStatusWrapper {
        private MWFileMetaData metaData;
        private LockStatus lockStatus;

        public MetaDataLockStatusWrapper() {
        }

        public MWFileMetaData getMetaData() {
            return metaData;
        }

        public void setMetaData(MWFileMetaData metaData) {
            this.metaData = metaData;
        }

        public LockStatus getLockStatus() {
            return lockStatus;
        }

        public void setLockStatus(LockStatus lockStatus) {
            this.lockStatus = lockStatus;
        }
    }

    class LockStatus {
        private volatile String leaseId;
        private volatile Instant validUntil;

        public LockStatus() {
            generateLeaseId();
            refreshLease();
        }

        public LockStatus(String leaseId, long validUntil) {
            this.leaseId = leaseId;
            this.validUntil = Instant.ofEpochMilli(validUntil);
        }

        public String getLeaseId() {
            return leaseId;
        }

        public Instant getValidUntil() {
            return validUntil;
        }

        public boolean isValid() {
            return this.validUntil.compareTo(Instant.now()) > 0;
        }

        public void refreshLease() {
            this.validUntil = Instant.now().plusSeconds(LEASE_DURATION);
        }

        public void invalidate() {
            this.validUntil = Instant.ofEpochSecond(0);
        }

        private void generateLeaseId() {
            int length = 32;
            StringBuilder sb = new StringBuilder(length);
            for (int i = 0; i < length; ++i)
                sb.append(alphanum.charAt(secRandom.nextInt(alphanum.length())));

            this.leaseId = sb.toString();
        }
    }
}
