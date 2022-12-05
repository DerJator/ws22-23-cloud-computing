package mw.dfsclient;

public class MWBlockAddressWrapper {
    public String blockID;
    public String datanodeAddress;

    public MWBlockAddressWrapper(String newID, String nodeAddress) {
        blockID = newID;
        datanodeAddress = nodeAddress;
    }
}
