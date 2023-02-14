package mw.zookeeper;

import java.util.HashMap;
import java.util.UUID;

public class MWZooKeeperImpl {

	/* Every node (ZKServer each) gets an object of this class, read requests are given to this object all the time,
	write requests only if the server knows it is the leader or if version == -1
	 */
	private MWZooKeeperStat state;
	private HashMap<String, byte[]> confirmedData;
	//Current changes is a Hashmap which only holds changes and is empty for replicas
	private HashMap<String, byte[]> currentChanges;
	private boolean isLeader;

	public MWZooKeeperImpl() {
		state = new MWZooKeeperStat();
		confirmedData = new HashMap<>();
		currentChanges = new HashMap<>();
	}

	/**
	 *
	 * @param request read request which reads from local data
	 * @return response if action succeeded
	 */
	public MWZooKeeperResponse processReadRequest(MWZooKeeperRequest request) {
		byte[] localData = confirmedData.get(request.getPath());
		MWZooKeeperResponse response = new MWZooKeeperResponse();

		if(localData == null) {
			response.setException(new MWZooKeeperException("No data found for given path."));
		}
		response.setPath(request.getPath());
		response.setData(localData);
		response.setStat(state);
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
		// Check for version
		if (request.getVersion() != this.state.getVersion() && request.getVersion() != -1) {
			return new MWZooKeeperTxn(MWZooKeeperOperation.ERROR, request.getPath(), request.getData(),
					                  this.state.getVersion(), zxid, request.getClientId());
		}

		// Check if execution of operation can be done or if the state forbids it
		MWZooKeeperOperation operation = request.getOperation();

		// Write changes in currentChanges
		// For DELETE, this sets the data entry in the node to null
		currentChanges.put(request.getPath(), request.getData());

		System.out.println("[INFO] Write operation successful.");
		return new MWZooKeeperTxn(operation, request.getPath(), request.getData(), request.getVersion(), zxid, request.getClientId());
	}


	// Apply transaction and delete the corresponding entry from currentChanges if isLeader
	public MWZooKeeperResponse applyTxn(MWZooKeeperTxn txn, long zxid) {
		MWZooKeeperResponse response = new MWZooKeeperResponse();
		response.setClientID(txn.getClientID());
		MWZooKeeperOperation transactionType = txn.getTransactionType();
		String path = txn.getPath();
		byte[] changedData = txn.getData();

		// Check for version and error transaction
		if (!(txn.getVersion() == -1 || txn.getVersion() == this.state.getVersion()))
			return new MWZooKeeperResponse(txn.getPath(), txn.getData(), this.state, new MWZooKeeperException("Versions did not match"), txn.getClientID());
		if(transactionType == MWZooKeeperOperation.ERROR) {
			MWZooKeeperException exception =
					new MWZooKeeperException("The given transaction is an error transaction that cannot be applied!");
			return new MWZooKeeperResponse(txn.getPath(), txn.getData(), this.state, exception, txn.getClientID());
		}
		if(!checkForValidData(txn.getTransactionType(), path)) {
			return new MWZooKeeperResponse(txn.getPath(), txn.getData(), this.state, new MWZooKeeperException("Transaction is not applicable on current state."), txn.getClientID());
		}

		// Apply the transaction to the confirmed data and remove the changes from current changes
		if(transactionType == MWZooKeeperOperation.DELETE) {
			confirmedData.remove(path);
		} else {
			confirmedData.put(path, changedData);
		}
		if(isLeader)
			currentChanges.remove(path);
		this.state.incrVersion(); // TODO: Maybe certain version numbers ought to be set
		this.state.setLastModifiedZXID(zxid);
		response.setStat(this.state);

		System.out.println("[INFO] Txn applied.");

		return response;
	}


	public boolean checkForValidData(MWZooKeeperOperation operation, String path) {
		boolean keyIsEmpty = !confirmedData.containsKey(path);
		if(operation == MWZooKeeperOperation.CREATE) {
			String parentNode = path.replaceFirst("\\/[^\\/]+$", "");
			return (confirmedData.containsKey(parentNode) || parentNode.equals("")) && keyIsEmpty;
		}

		// For (DELETE or SET_DATA) Check if there is an existing key to change/delete the value to
		return !keyIsEmpty;
	}


	public void setLeader(){
		this.isLeader = true;
	}


	public void unsetLeader(){
		this.isLeader = false;
		// TODO: This needs to handle the currentChanges somehow
	}
}
