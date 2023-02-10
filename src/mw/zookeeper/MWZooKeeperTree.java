package mw.zookeeper;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class MWZooKeeperTree {
    // root node of the tree
    private MWZooKeeperTreeNode root;

    // only used for dump
    public int nodeID = 0;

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

        // if (path.isEmpty() && root.hasWalAlternative()) {
        // if (root.getWalAlternative().isDeleted()) {
        // root.setWalAlternative(new MWZooKeeperTreeNode(this));
        // return root.getWalAlternative();
        // }
        // }
        // }

        // if (path.isEmpty()) {
        // if (root == null) {
        // root = new MWZooKeeperTreeNode(this);
        // return root;
        // } else {
        // if (root.getWalAlternative().isDeleted()) {
        // root.setWalAlternative(new MWZooKeeperTreeNode(this));
        // return root.getWalAlternative();
        // } else {
        // return null;
        // }
        // }
        // }
        // if (path.isEmpty())
        // return root;
    }

    public MWZooKeeperTreeNode get(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty())
            return root;

        return root.get(path);
    }

    public MWZooKeeperTreeNode get(String path, boolean wal) {
        if (!wal)
            return get(path);

        return null;
    }

    public boolean remove(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);

        if (root == null)
            return false;

        if (path.isEmpty()) {
            if (root.getConfirmedChildCount() == 0) {
                root = root.getWalAlternative();
                return true;
            } else {
                return false;
            }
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
            if (tmpRoot.getAllChildCount() == 0) {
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

    public void dump(String file) throws IOException {
        BufferedWriter bw = new BufferedWriter(new FileWriter(file));

        bw.write("digraph G {\n\tgraph [ordering=\"out\"];\n");

        nodeID = 0;
        if (root != null)
            root.dump(bw, nodeID, "/");

        bw.write("}");
        bw.flush();
        bw.close();
    }

    public void dump(String file, boolean wal) throws IOException {
        if (!wal)
            dump(file);

        return;
    }
}
