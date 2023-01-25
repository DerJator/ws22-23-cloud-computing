package mw.zookeeper;

import java.io.Serializable;
import java.util.HashMap;


public class MWZooKeeperTxn implements Serializable {
	// Only transmit key and value pairs whose value are changed with this transaction.
    // For write, write the value, for delete write null, for create write the data upon creation
    private final MWZooKeeperOperation transactionType;
    private final String path;
    private final byte[] data;

    public MWZooKeeperTxn(MWZooKeeperOperation type, String path, byte[] data) { // TODO: Change type to own ENUM with READ_SUCCESS, ERROR, DELETE_SUCCESS, etc
        this.transactionType = type;
        this.path = path;
        this.data = data;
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
}
