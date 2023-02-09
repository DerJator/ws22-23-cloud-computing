package mw.zookeeper;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

public class MWZooKeeperTree {
    private MWZooKeeperTreeNode root;

    public static int nodeID = 0;

    public MWZooKeeperTree() {
        root = new MWZooKeeperTreeNode();
    }

    public MWZooKeeperTreeNode add(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty()) {
            if (root == null) {
                root = new MWZooKeeperTreeNode();
                return root;
            } else {
                return null;
            }
        }

        return root.add(path);
    }

    public MWZooKeeperTreeNode get(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty())
            return root;

        return root.get(path);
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
}
