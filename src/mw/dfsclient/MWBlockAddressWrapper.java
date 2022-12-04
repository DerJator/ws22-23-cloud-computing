package mw.dfsclient;

public class MWBlockAddressWrapper {
    public int blockID;
    public String datanodeAddress;

    public MWBlockAddressWrapper(int newID, String nodeAddress) {
        blockID = newID;
        datanodeAddress = nodeAddress;
    }
}
