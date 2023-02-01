package mw.zookeeper;

import java.io.Serializable;
import java.util.UUID;


/**
 * Class representing the information necessary to invoke a method at the ZooKeeper service. 
 */
public class MWZooKeeperRequest implements Serializable {

	private MWZooKeeperOperation operation;
	private String path;
	private int version;
	private byte[] data;
	private boolean ephemeral;
	private UUID clientId;


	public MWZooKeeperRequest(MWZooKeeperOperation operation, String path) {
		this.operation = operation;
		this.path = path;
		this.version = -1;
		this.data = null;
		this.ephemeral = false;
		this.clientId = null;
	}


	public void setClientId(UUID id){
		this.clientId = id;
	}

	public UUID getClientId(){
		return this.clientId;
	}

	public MWZooKeeperOperation getOperation() {
		return operation;
	}

	public String getPath() {
		return path;
	}

	public void setVersion(int version) {
		this.version = version;
	}
	
	public int getVersion() {
		return version;
	}
	
	public void setData(byte[] data) {
		if(this.operation != MWZooKeeperOperation.DELETE)
			this.data = data;
	}
	
	public byte[] getData() {
		return data;
	}
	
	public void setEphemeral(boolean ephemeral) {
		this.ephemeral = ephemeral;
	}
	
	public boolean getEphemeral() {
		return ephemeral;
	}

}
