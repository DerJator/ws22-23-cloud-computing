package mw.zookeeper;

import java.io.Serializable;
import java.util.UUID;


/**
 * Class representing the result of a method that has been invoked at the ZooKeeper service. 
 */
public class MWZooKeeperResponse implements Serializable {

	private String path;
	private byte[] data;
	private MWZooKeeperStat stat;
	private MWZooKeeperException exception;
	private UUID clientID;


	public MWZooKeeperResponse() {
		this.path = null;
		this.data = null;
		this.stat = null;
		this.exception = null;
		this.clientID = null;
	}


	public MWZooKeeperResponse(String path, byte[] data, MWZooKeeperStat stat, MWZooKeeperException exception, UUID id) {
		this.path = path;
		this.data = data;
		this.stat = stat;
		this.exception = exception;
		this.clientID = id;
	}


	public void setClientID(UUID clientID) {
		this.clientID = clientID;
	}

	public UUID getClientID() {
		return clientID;
	}

	public void setPath(String path) {
		this.path = path;
	}

	public String getPath() throws MWZooKeeperException {
		if(exception != null) throw exception;
		return path;
	}

	public void setData(byte[] data) {
		this.data = data;
	}

	public byte[] getData() throws MWZooKeeperException {
		if(exception != null) throw exception;
		return data;
	}

	public void setStat(MWZooKeeperStat stat) {
		this.stat = stat;
	}

	public MWZooKeeperStat getStat() throws MWZooKeeperException {
		if(exception != null) throw exception;
		return stat;
	}

	public void setException(MWZooKeeperException exception) {
		this.exception = exception;
	}
	
}
