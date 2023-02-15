package mw.zookeeper;

import javax.ws.rs.DELETE;
import java.util.HashMap;
import java.util.UUID;

public class MWZooKeeperImpl {

	/* Every node (ZKServer each) gets an object of this class, read requests are given to this object all the time,
	write requests only if the server knows it is the leader or if version == -1
	 */
	private MWZooKeeperTree dataTree;

	//Current changes is a Hashmap which only holds changes and is empty for replicas
	private boolean isLeader;

	public MWZooKeeperImpl() {
		dataTree = new MWZooKeeperTree();
	}

	/**
	 *
	 * @param request read request which reads from local data
	 * @return response if action succeeded
	 */
	public MWZooKeeperResponse processReadRequest(MWZooKeeperRequest request) {
		MWZooKeeperNode node = dataTree.get(request.getPath());
		MWZooKeeperResponse response = new MWZooKeeperResponse();
		MWZooKeeperException exception = new MWZooKeeperException("No data found for given path.");

		if(node == null)
			return new MWZooKeeperResponse(request.getPath(), request.getData(), null, exception, request.getClientId());
		if(node.getData() == null)
			response.setException(exception);

		response.setPath(request.getPath());
		response.setData(node.getData());
		response.setStat(node.getMetadata());
		response.setClientID(request.getClientId());

		System.out.println("[INFO] Read operation successful.");
		return response;
	}

	/**
	 * Only called if replica.isLeader is true
	 * @param request Request given to object by the server
	 * @param zxid Unique transaction identifier
	 * @return Transaction for write request
	 */
	public MWZooKeeperTxn processWriteRequest(MWZooKeeperRequest request, long zxid) {
		// check if there is any info on the node in the current data and if not, check info of confirmed data
		String path = request.getPath();
		byte[] data = request.getData();
		MWZooKeeperOperation operation = request.getOperation();
		UUID clientID = request.getClientId();
		MWZooKeeperStat newMeta = new MWZooKeeperStat(request.getVersion() , System.currentTimeMillis(), zxid);

		boolean success = false;

		//Get current node to check if it exists, necessary because version check is needed before changing anything in tree
		MWZooKeeperNode node = dataTree.get(path, true);
		if(node == null && operation != MWZooKeeperOperation.CREATE) {
			System.err.println("[ERROR] Selected node does not exist.");
			return new MWZooKeeperTxn(MWZooKeeperOperation.ERROR, path, data, null, zxid, clientID);
		}
		// Check if request version matches node version. If versions don't match, return Error transaction with current version
		if(operation != MWZooKeeperOperation.CREATE) {
			MWZooKeeperStat nodeMeta = node.getMetadata();
			if (!versionsValid(request.getVersion(), nodeMeta.getVersion())) {
				System.err.println("[ERROR] Invalid request version.");
				return new MWZooKeeperTxn(MWZooKeeperOperation.ERROR, path, data, nodeMeta, zxid, clientID);
			}
		}

		// Apply operation to UNCONFIRMED state, if errors occur: success = false
		switch(operation) {
			case CREATE -> {
				if(dataTree.add(path, true)) {
					node = dataTree.get(path, true);
					node.setMetadata(newMeta);
					node.setData(data);
					success = true;
				}
			}
			case SET_DATA -> {
				node = dataTree.set(path, zxid, true);
				if(node != null) {
					node.setData(data);
					newMeta.incrVersion();
					node.setMetadata(newMeta);
					success = true;
				}
			}
			case DELETE -> {
				if(dataTree.remove(path, true)) {
					success = true;
					node = null;
				}
			}
		}

		// Error upon creation, conditions not met
		if (!success && node != null) {
			System.err.println("[ERROR] Another unknown error.");
			return new MWZooKeeperTxn(MWZooKeeperOperation.ERROR, path, data, node.getMetadata(), zxid, clientID);
		} else if (!success) {
			System.err.println("[ERROR] Unknown error.");
			return new MWZooKeeperTxn(MWZooKeeperOperation.ERROR, path, data, null, zxid, clientID);
		}
		newMeta = operation == MWZooKeeperOperation.DELETE ? null : node.getMetadata();
		return new MWZooKeeperTxn(operation, path, data, newMeta, zxid, clientID);
	}


	public MWZooKeeperResponse applyTxn(MWZooKeeperTxn txn, long zxid) {
		MWZooKeeperOperation transactionType = txn.getTransactionType();
		String path = txn.getPath();
		byte[] newData = txn.getData();
		MWZooKeeperStat metadata = txn.getMetadata();

		MWZooKeeperResponse response = new MWZooKeeperResponse();
		response.setClientID(txn.getClientID());
		response.setPath(path);
		response.setStat(metadata);

		// Apply the transaction to the confirmed data
		// Check necessary?		return new MWZooKeeperResponse(path, newData, txn.getMetadata(), new MWZooKeeperException("Transaction is not applicable on current state."), txn.getClientID());
		// Daten müssen nicht mehr gesetzt werden oder? Da nur der unconfirmed Zustand in den confirmed übergeht
		MWZooKeeperNode node;
		switch(transactionType){
			case CREATE -> {
				if(dataTree.add(path)) {
					node = dataTree.get(path);
					node.setData(newData);
					node.setMetadata(metadata);
				}
			}
			case SET_DATA -> {
				node = dataTree.set(path, metadata.getLastModifiedZXID());
				node.setData(newData);
				node.setMetadata(metadata);
			}
			case DELETE -> {
				dataTree.remove(path);
			}
			case ERROR -> {
				MWZooKeeperException exception = new MWZooKeeperException("The given transaction is an error transaction that cannot be applied!");
				return new MWZooKeeperResponse(path, newData, metadata, exception, txn.getClientID());
			}
		}

		System.out.println("[INFO] Txn applied.");
		return response;
	}



	public void setLeader(){
		this.isLeader = true;
	}


	public void unsetLeader(){
		this.isLeader = false;
		// TODO: This needs to handle the currentChanges somehow
	}


	public boolean versionsValid(int requestVersion, int nodeVersion) {
		return (requestVersion == nodeVersion) || (requestVersion == -1);
	}
}
