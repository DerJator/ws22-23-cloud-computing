package mw.zookeeper;

public interface MWZooKeeperNode {
    public void setData(byte[] data);

    public byte[] getData();

    public void setMetadata(MWZooKeeperStat metadata);

    public MWZooKeeperStat getMetadata();
}
