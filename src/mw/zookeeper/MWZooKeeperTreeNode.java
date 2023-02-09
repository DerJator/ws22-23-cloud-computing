package mw.zookeeper;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class MWZooKeeperTreeNode {

    private final Map<String, MWZooKeeperTreeNode> children;
    private boolean ephemeral;
    private String ephemeralOwner;
    private byte[] data;
    private MWZooKeeperStat metadata;

    // for managing the write ahead log
    private boolean confirmed;
    private MWZooKeeperTreeNode walAlternative;
    public static final MWZooKeeperTreeNode DELETED = new MWZooKeeperTreeNode();

    public MWZooKeeperTreeNode() {
        this.children = new HashMap<>();
        this.metadata = new MWZooKeeperStat();
        this.metadata.setLastModifiedTime(System.currentTimeMillis());
        this.confirmed = false;
    }

    // public MWZooKeeperTreeNode(MWZooKeeperTreeNode other) {
    // }

    public MWZooKeeperTreeNode add(String path) {
        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);

        if (child != null && child.isConfirmed() && splitpath.length != 2)
            return null;

        if (child == null) {
            if (this.ephemeral)
                return null;

            child = new MWZooKeeperTreeNode();
            children.put(splitpath[0], child);
        }

        child.confirm();

        if (splitpath.length != 2)
            return child;
        else
            return child.add(splitpath[1]);
    }

    public MWZooKeeperTreeNode addUnconfirmed(String path) {
        if (this.walAlternative != null) {
            if (this.walAlternative == DELETED) {
                this.walAlternative = new MWZooKeeperTreeNode();
            }

            return this.walAlternative.addUnconfirmed(path);
        }

        if (this.ephemeral)
            return null;

        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        boolean childExisted = (child != null) ? true : false;
        if (childExisted && child.walAlternative != null) {
            if (child.walAlternative == DELETED) {
                child.walAlternative = new MWZooKeeperTreeNode();
                childExisted = false;
            }

            child = child.walAlternative;
        }

        if (childExisted && splitpath.length != 2)
            return null;

        if (child == null) {
            child = new MWZooKeeperTreeNode();
            children.put(splitpath[0], child);
        }

        if (splitpath.length != 2)
            return child;
        else
            return child.add(splitpath[1]);
    }

    public MWZooKeeperTreeNode get(String path) {
        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        if (splitpath.length != 2 || child == null)
            return child;

        return child.get(splitpath[1]);
    }

    public boolean remove(String path) {
        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        if (child == null)
            return false;

        if (splitpath.length != 2) {
            if (child.getChildCount() != 0)
                return false;

            children.remove(splitpath[0]);
            return true;
        } else {
            return child.remove(splitpath[1]);
        }
    }

    public void dump(BufferedWriter bw, int nodeID, String name) throws IOException {
        bw.write(String.format("\tnode_%d [label=\"%s\\nconfirmed: %b\\nephemeral: %b\"];\n", nodeID, name, confirmed,
                ephemeral));

        for (String child : children.keySet()) {
            int childID = ++MWZooKeeperTree.nodeID;
            children.get(child).dump(bw, childID, child);
            bw.write(String.format("\tnode_%d -> node_%d;\n", nodeID, childID));
        }
    }

    public int getChildCount() {
        return this.children.size();
    }

    public void setData(byte[] data) {
        this.data = data;
    }

    public byte[] getData() {
        return this.data;
    }

    public void setMetadata(MWZooKeeperStat metadata) {
        this.metadata = metadata;
    }

    public MWZooKeeperStat getMetadata() {
        return this.metadata;
    }

    public void confirm() {
        this.confirmed = true;
    }

    public boolean isConfirmed() {
        return this.confirmed;
    }

    public MWZooKeeperTreeNode getWalAlternative() {
        return walAlternative;
    }

    public void setWalAlternative(MWZooKeeperTreeNode walAlternative) {
        this.walAlternative = walAlternative;
    }
}
