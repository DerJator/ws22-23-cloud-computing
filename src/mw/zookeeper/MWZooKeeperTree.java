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
    public static int nodeID = 0;

    public MWZooKeeperTree() {
        root = new MWZooKeeperTreeNode();
    }

    public MWZooKeeperTreeNode add(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty()) {
            if (root != null && root.isConfirmed())
                return null;

            if (root == null)
                root = new MWZooKeeperTreeNode();
            root.confirm();
            return root;
        }

        return root.add(path);
    }

    public MWZooKeeperTreeNode add(String path, boolean wal) {
        if (!wal)
            return add(path);

        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty()) {
            if (root == null) {
                root = new MWZooKeeperTreeNode();
                return root;
            } else {
                if (root.getWalAlternative() == MWZooKeeperTreeNode.DELETED) {
                    root.setWalAlternative(new MWZooKeeperTreeNode());
                    return root.getWalAlternative();
                } else {
                    return null;
                }
            }
        }

        return root.addUnconfirmed(path);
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
        if (path.isEmpty()) {
            if (root.getChildCount() == 0) {
                root = null;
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

        return false;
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
