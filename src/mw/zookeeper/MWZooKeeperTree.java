package mw.zookeeper;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

public class MWZooKeeperTree {
    // root node of the tree
    private MWZooKeeperTreeNode root;

    private long currentTime;

    public MWZooKeeperTree() {
        root = new MWZooKeeperTreeNode(this);
    }

    public MWZooKeeperTreeNode add(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);

        if (root == null)
            root = new MWZooKeeperTreeNode(this);

        if (path.isEmpty() && root.isConfirmed())
            return null;

        root.confirm();

        if (path.isEmpty())
            return root;

        return root.add(path);
    }

    public MWZooKeeperTreeNode add(String path, boolean wal) {
        if (!wal)
            return add(path);

        if (path.charAt(0) == '/')
            path = path.substring(1);

        boolean rootExisted = true;
        if (root == null) {
            root = new MWZooKeeperTreeNode(this);
            rootExisted = false;
        }

        MWZooKeeperTreeNode tmpRoot = root;
        if (root.hasWalAlternative()) {
            if (root.getWalAlternative().isDeleted()) {
                root.setWalAlternative(new MWZooKeeperTreeNode(this));
                rootExisted = false;
            }

            tmpRoot = root.getWalAlternative();
        }

        if (path.isEmpty()) {
            if (rootExisted)
                return null;
            else
                return tmpRoot;
        }

        return tmpRoot.addUnconfirmed(path);
    }

    public MWZooKeeperTreeNode get(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (root == null)
            return null;

        return root.get(path);
    }

    public MWZooKeeperTreeNode get(String path, boolean wal) {
        if (!wal)
            return get(path);

        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (root == null)
            return null;

        return root.getUnconfirmed(path);
    }

    public boolean remove(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);

        if (root == null)
            return false;

        if (path.isEmpty()) {
            if (root.getConfirmedChildCount() != 0)
                return false;

            if (root.hasWalAlternative() && root.getWalAlternative().isDeleted())
                root = null;
            else
                root = root.getWalAlternative();
            return true;
        }

        return root.remove(path);
    }

    public boolean remove(String path, boolean wal) {
        if (!wal)
            return remove(path);

        if (path.charAt(0) == '/')
            path = path.substring(1);

        if (root == null)
            return false;

        MWZooKeeperTreeNode tmpRoot = (root.hasWalAlternative()) ? root.getWalAlternative() : root;

        if (tmpRoot.isDeleted())
            return false;

        if (path.isEmpty()) {
            if (tmpRoot.getActualChildCount() == 0) {
                tmpRoot = new MWZooKeeperTreeNode(this);
                tmpRoot.setDeleted();
                root.setWalAlternative(tmpRoot);

                return true;
            } else {
                return false;
            }
        }

        return tmpRoot.removeUnconfirmed(path);
    }

    public void setTime(long timeMillis) {
        this.currentTime = timeMillis;
    }

    public void dump(String file) throws IOException {
        BufferedWriter bw = new BufferedWriter(new FileWriter(file));

        bw.write("digraph G {\n\tgraph [ordering=\"out\"];\n");

        if (root != null)
            root.dump(bw, "/");

        bw.write("}");
        bw.flush();
        bw.close();
    }
}
