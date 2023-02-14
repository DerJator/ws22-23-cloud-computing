package mw.zookeeper;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class MWZooKeeperTreeNode implements MWZooKeeperNode {

    private final Map<String, MWZooKeeperTreeNode> children;
    private boolean ephemeral;
    private String ephemeralOwner;
    private byte[] data;
    private MWZooKeeperStat metadata;

    // only used internally for managing the write ahead log
    private int confirmedChildCount;
    private MWZooKeeperTree tree;
    private boolean confirmed;
    private boolean deleted;
    private MWZooKeeperTreeNode walAlternative;
    private long alternativeID;

    public MWZooKeeperTreeNode(MWZooKeeperTree tree) {
        this.children = new HashMap<>();
        this.metadata = new MWZooKeeperStat();
        this.ephemeral = false;
        this.ephemeralOwner = null;

        this.tree = tree;
        this.confirmedChildCount = 0;
        this.confirmed = false;
        this.deleted = false;
        this.walAlternative = null;
        this.alternativeID = 0;
    }

    public MWZooKeeperTreeNode(MWZooKeeperTreeNode other) {
        // this.children = new HashMap<>();
        // for (String childName : other.children.keySet()) {
        // this.children.put(childName, other.children.get(childName));
        // }
        this.children = other.children;
        this.ephemeral = other.ephemeral;
        this.ephemeralOwner = other.ephemeralOwner;

        this.tree = other.tree;
        this.confirmedChildCount = other.confirmedChildCount;
        this.confirmed = false;
        this.deleted = false;
        this.walAlternative = null;
        this.alternativeID = 0;
    }

    public boolean walIsEquivalent() {
        if (!this.hasWalAlternative())
            return false;

        return this.alternativeID == this.walAlternative.alternativeID;
    }

    public void mergeWalAlternative() {
        if (!this.hasWalAlternative())
            return;

        this.walAlternative = null;
    }

    public boolean add(String path) {
        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);

        if (child != null && child.isConfirmed() && splitpath.length != 2)
            return false;

        if (child == null) {
            if (this.ephemeral)
                return false;

            child = new MWZooKeeperTreeNode(this.tree);
            children.put(splitpath[0], child);
            child.confirm();
            ++this.confirmedChildCount;
        } else if (!child.isConfirmed()) {
            if (child.alternativeID == 0) {
                child.confirm();
                ++this.confirmedChildCount;
            } else {
                MWZooKeeperTreeNode confirmedChild = new MWZooKeeperTreeNode(this.tree);
                confirmedChild.confirm();
                confirmedChild.setWalAlternative(child);
                children.put(splitpath[0], confirmedChild);
                ++this.confirmedChildCount;

                child = confirmedChild;
            }
        }

        if (splitpath.length != 2)
            return true;
        else
            return child.add(splitpath[1]);
    }

    public boolean addUnconfirmed(String path) {
        if (this.hasWalAlternative()) {
            if (this.walAlternative.isDeleted()) {
                this.walAlternative = new MWZooKeeperTreeNode(this.tree);
            }

            return this.walAlternative.addUnconfirmed(path);
        }

        if (this.ephemeral)
            return false;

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
            return false;

        if (child == null) {
            child = new MWZooKeeperTreeNode(this.tree);
            children.put(splitpath[0], child);
        }

        if (splitpath.length != 2)
            return true;
        else
            return child.addUnconfirmed(splitpath[1]);
    }

    public MWZooKeeperTreeNode get(String path) {
        if (!this.isConfirmed())
            return null;

        if (path.isEmpty())
            return this;

        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        if (child == null)
            return null;

        if (splitpath.length != 2)
            return child.get("");
        else
            return child.get(splitpath[1]);
    }

    public MWZooKeeperTreeNode getUnconfirmed(String path) {
        if (this.hasWalAlternative())
            return this.walAlternative.getUnconfirmed(path);

        if (this.isDeleted())
            return null;

        if (path.isEmpty())
            return this;

        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        if (child == null)
            return null;

        if (splitpath.length != 2)
            return child.getUnconfirmed("");
        else
            return child.getUnconfirmed(splitpath[1]);
    }

    public boolean remove(String path) {
        String[] splitpath = path.split("/", 2);
        MWZooKeeperTreeNode child = children.get(splitpath[0]);
        if (child == null)
            return false;

        if (splitpath.length != 2) {
            if (child.getConfirmedChildCount() != 0)
                return false;

            if (child.hasWalAlternative() && !child.getWalAlternative().isDeleted()) {
                children.put(splitpath[0], child.getWalAlternative());
            } else {
                children.remove(splitpath[0]);
            }

            --this.confirmedChildCount;
            return true;
        } else {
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

            if (child.isConfirmed()) {
                tmpChild = new MWZooKeeperTreeNode(tree);
                tmpChild.setDeleted();
                child.setWalAlternative(tmpChild);

                return true;
            } else {
                children.remove(splitpath[0]);

                return true;
            }
        } else {
            return tmpChild.removeUnconfirmed(splitpath[1]);
        }
    }

    public void dump(BufferedWriter bw, String name) throws IOException {
        dump(bw, name, 0);
    }

    // isAlternative =
    // 0 : normal node, dump children
    // 1 : alternative node, dump children
    // 2 : alternative node, do not dump children
    public void dump(BufferedWriter bw, String name, int isAlternative) throws IOException {
        String style = (isAlternative < 1) ? "filled" : "dotted";
        String color = "black";
        if (this.isDeleted())
            color = "red";
        String fillcolor = (this.isConfirmed()) ? "green" : "grey";
        String ephem = (this.ephemeral) ? "ephemeral" : "";
        bw.write(String.format("\tnode_%d [label=\"%s\\n%s\\n%x\\nv: %d\",style=%s,color=%s,fillcolor=%s];\n",
                this.hashCode(),
                name, ephem, this.hashCode(), this.alternativeID,
                style, color, fillcolor));

        for (String child : children.keySet()) {
            MWZooKeeperTreeNode c = children.get(child);
            if (isAlternative < 2)
                c.dump(bw, child);
            bw.write(String.format("\tnode_%d -> node_%d;\n", this.hashCode(), c.hashCode()));
        }

        if (this.hasWalAlternative()) {
            if (this.children == this.walAlternative.children)
                this.walAlternative.dump(bw, name, 2);
            else
                this.walAlternative.dump(bw, name, 1);
            bw.write(String.format("\tnode_%d -> node_%d;\n", this.hashCode(), this.walAlternative.hashCode()));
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

    public void setEphemeral() {
        this.ephemeral = true;
    }

    public boolean isEphemeral() {
        return this.ephemeral;
    }

    public void setEphemeralOwner(String owner) {
        this.ephemeralOwner = owner;
    }

    public String getEphemeralOwner() {
        return this.ephemeralOwner;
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

    public void setAlternativeID(long id) {
        this.alternativeID = id;
    }

    @Override
    public void setData(byte[] data) {
        this.data = data;
    }

    @Override
    public byte[] getData() {
        return this.data;
    }

    @Override
    public void setMetadata(MWZooKeeperStat metadata) {
        this.metadata = metadata;
    }

    @Override
    public MWZooKeeperStat getMetadata() {
        return this.metadata;
    }
}
