package mw.zookeeper;

import java.util.HashMap;

public class MWZooKeeperImpl {

	/* Every node (ZKServer each) gets an object of this class, read requests are given to this object all the time,
	write requests only if the server knows it is the leader or if version == -1
	 */
	private MWZooKeeperStat state;
	private HashMap<String, byte[]> data;

	public MWZooKeeperImpl() {
		state = new MWZooKeeperStat();
		data = new HashMap<>();
	}

	public MWZooKeeperResponse processReadRequest(MWZooKeeperRequest request) {
		byte[] localData = data.get(request.getPath());
		MWZooKeeperResponse response = new MWZooKeeperResponse();

		if(localData == null) {
			response.setException(new MWZooKeeperException("No data found for given path."));
		}
		response.setPath(request.getPath());
		response.setData(localData);
		response.setStat(state);

		return response;
	}

	public MWZooKeeperTxn processWriteRequest(MWZooKeeperRequest request, long zxid) {
		MWZooKeeperOperation operation = request.getOperation();
		MWZooKeeperTxn transaction;

		return null;
	}

	public MWZooKeeperResponse applyTxn(MWZooKeeperTxn txn, long zxid) {
		MWZooKeeperResponse response = new MWZooKeeperResponse();

		if(txn.getTransactionType() == MWZooKeeperOperation.ERROR) {
			response.setException(new MWZooKeeperException("The given transaction is an error transaction that can't be applied!"));
		} else {
			String path = txn.getPath();
			byte[] changedData = txn.getData();
			if(txn.getTransactionType() != MWZooKeeperOperation.DELETE) {
				data.put(path, changedData);
			} else {
				data.remove(path);
			}
			this.state.incrVersion();
			this.state.setLastModifiedZXID(zxid);
		}

		response.setStat(this.state);

		return null;
	}

}
