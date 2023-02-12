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
    private int confirmedChildCount;
    private MWZooKeeperTree tree;
    private boolean confirmed;
    private boolean deleted;
    private MWZooKeeperTreeNode walAlternative;

    public MWZooKeeperTreeNode(MWZooKeeperTree tree) {
        this.children = new HashMap<>();
        this.metadata = new MWZooKeeperStat();
        // TODO should be a timestamp that is the same for all replicas
        this.metadata.setLastModifiedTime(System.currentTimeMillis());

        this.tree = tree;
        this.confirmed = false;
        this.deleted = false;
        this.walAlternative = null;
        this.confirmedChildCount = 0;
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

            child = new MWZooKeeperTreeNode(this.tree);
            children.put(splitpath[0], child);
        }

        if (!child.isConfirmed()) {
            child.confirm();
            ++this.confirmedChildCount;
        }

        if (splitpath.length != 2)
            return child;
        else
            return child.add(splitpath[1]);
    }

    public MWZooKeeperTreeNode addUnconfirmed(String path) {
        if (this.hasWalAlternative()) {
            if (this.walAlternative.isDeleted()) {
                this.walAlternative = new MWZooKeeperTreeNode(this.tree);
            }

            return this.walAlternative.addUnconfirmed(path);
        }

        if (this.ephemeral)
            return null;

        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        boolean childExisted = (child != null) ? true : false;
        if (childExisted && child.hasWalAlternative()) {
            if (child.walAlternative.isDeleted()) {
                child.walAlternative = new MWZooKeeperTreeNode(this.tree);
                childExisted = false;
            }

            child = child.walAlternative;
        }

        if (childExisted && splitpath.length != 2)
            return null;

        if (child == null) {
            child = new MWZooKeeperTreeNode(this.tree);
            children.put(splitpath[0], child);
        }

        if (splitpath.length != 2)
            return child;
        else
            return child.addUnconfirmed(splitpath[1]);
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
            if (child.getConfirmedChildCount() != 0)
                return false;

            if (child.hasWalAlternative()) {
                if (child.getWalAlternative().isDeleted())
                    children.remove(splitpath[0]);
                else
                    children.put(splitpath[0], child.getWalAlternative());
            } else {
                children.remove(splitpath[0]);
            }

            --this.confirmedChildCount;
            return true;
        } else

        {
            return child.remove(splitpath[1]);
        }
    }

    public boolean removeUnconfirmed(String path) {
        if (this.hasWalAlternative()) {
            return this.walAlternative.removeUnconfirmed(path);
        }

        if (this.isDeleted())
            return false;

        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        if (child == null)
            return false;

        MWZooKeeperTreeNode tmpChild = child;
        if (child.hasWalAlternative())
            tmpChild = child.getWalAlternative();

        if (tmpChild.isDeleted())
            return false;

        if (splitpath.length != 2) {
            if (tmpChild.getActualChildCount() != 0)
                return false;

            tmpChild = new MWZooKeeperTreeNode(tree);
            tmpChild.setDeleted();
            child.setWalAlternative(tmpChild);

            return true;
        } else {
            return tmpChild.removeUnconfirmed(splitpath[1]);
        }
    }

    public void dump(BufferedWriter bw, int nodeID, String name) throws IOException {
        dump(bw, nodeID, name, false);
    }

    public void dump(BufferedWriter bw, int nodeID, String name, boolean isAlternative) throws IOException {
        String style = (!isAlternative) ? "filled" : "dotted";
        String color = "black";
        if (this.isDeleted())
            color = "red";
        String fillcolor = (this.isConfirmed()) ? "green" : "grey";
        bw.write(String.format("\tnode_%d [label=\"%s\\nephemeral: %b\",style=%s,color=%s,fillcolor=%s];\n", nodeID,
                name,
                ephemeral, style, color, fillcolor));

        for (String child : children.keySet()) {
            int childID = ++tree.nodeID;
            children.get(child).dump(bw, childID, child);
            bw.write(String.format("\tnode_%d -> node_%d;\n", nodeID, childID));
        }

        if (this.hasWalAlternative()) {
            int alternativeID = ++tree.nodeID;
            this.walAlternative.dump(bw, alternativeID, name, true);
            bw.write(String.format("\tnode_%d -> node_%d;\n", nodeID, alternativeID));
        }
    }

    public int getActualChildCount() {
        int childCount = this.children.size();
        for (MWZooKeeperTreeNode child : this.children.values()) {
            if (child.hasWalAlternative() && child.getWalAlternative().isDeleted())
                --childCount;
        }

        return childCount;
    }

    public int getConfirmedChildCount() {
        return this.confirmedChildCount;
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

    public void setDeleted() {
        this.deleted = true;
    }

    public boolean isDeleted() {
        return this.deleted;
    }

    public MWZooKeeperTreeNode getWalAlternative() {
        return walAlternative;
    }

    public boolean hasWalAlternative() {
        return walAlternative != null;
    }

    public void setWalAlternative(MWZooKeeperTreeNode walAlternative) {
        this.walAlternative = walAlternative;
    }
}
