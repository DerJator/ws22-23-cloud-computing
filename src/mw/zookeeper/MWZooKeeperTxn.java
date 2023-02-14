package mw.zookeeper;

import java.io.Serializable;
import java.util.UUID;


public class MWZooKeeperTxn implements Serializable {
	// Only transmit key and value pairs whose value are changed with this transaction.
    // For write, write the value, for delete write null, for create write the data upon creation
    private final MWZooKeeperOperation transactionType;
    private final String path;
    private final byte[] data;
    private final long zxid;
    private final MWZooKeeperStat metadata;
    private final UUID clientID;

    public MWZooKeeperTxn(MWZooKeeperOperation type, String path, byte[] data, MWZooKeeperStat metadata, long zxid, UUID clientID) {
        if((type == MWZooKeeperOperation.CREATE || type == MWZooKeeperOperation.SET_DATA) && data == null) {
            System.err.println("Create and set data cannot be used with null data.");
            this.transactionType = MWZooKeeperOperation.ERROR;
        } else {
            this.transactionType = type;
        }
        this.path = path;
        this.data = data;
        this.metadata = metadata;
        this.zxid = zxid;
        this.clientID = clientID;
    }

    public MWZooKeeperOperation getTransactionType() {
        return transactionType;
    }

    public String getPath() {
        return path;
    }

    public byte[] getData() {
        return data;
    }

    public MWZooKeeperStat getMetadata() {
        return metadata;
    }

    public UUID getClientID() {
        return clientID;
    }
}
