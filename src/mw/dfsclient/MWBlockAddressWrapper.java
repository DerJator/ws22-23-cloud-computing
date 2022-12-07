package mw.dfsclient;

public class MWBlockAddressWrapper {
    public String blockID;
    public String datanodeAddress;

    public MWBlockAddressWrapper() {
    }
    public MWBlockAddressWrapper(String newID, String nodeAddress) {
        blockID = newID;
        datanodeAddress = nodeAddress;
    }

    public String getBlockID() {
        return blockID;
    }

    public void setBlockID(String blockID) {
        this.blockID = blockID;
    }

    public String getDatanodeAddress() {
        return datanodeAddress;
    }

    public void setDatanodeAddress(String datanodeAddress) {
        this.datanodeAddress = datanodeAddress;
    }
}
