package mw.zookeeper;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class MWZooKeeperTree {
    // root node of the tree
    private MWZooKeeperTreeNode root;

    private Map<String, Set<String>> confirmedEphemerals;
    private Map<String, Set<String>> walEphemerals;

    public MWZooKeeperTree() {
        root = null;
        confirmedEphemerals = new HashMap<>();
        walEphemerals = new HashMap<>();
    }

    private String preparePath(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.charAt(path.length() - 1) == '/')
            path = path.substring(0, path.length() - 1);

        return path;
    }

    public synchronized boolean add(String path) {
        path = preparePath(path);

        if (root == null)
            root = new MWZooKeeperTreeNode(this);

        if (path.isEmpty() && root.isConfirmed())
            return false;

        root.confirm();

        if (path.isEmpty())
            return true;

        return root.add(path);
    }

    public synchronized boolean add(String path, boolean wal) {
        if (!wal)
            return add(path);

        path = preparePath(path);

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
                return false;
            else
                return true;
        }

        return tmpRoot.addUnconfirmed(path);
    }

    public synchronized boolean add(String path, boolean wal, boolean ephemeral, String ephemeralOwner) {
        if (!ephemeral)
            return add(path, wal);

        if (!add(path, wal))
            return false;

        Map<String, Set<String>> ephemerals = (wal) ? this.walEphemerals : this.confirmedEphemerals;

        MWZooKeeperTreeNode node = ((MWZooKeeperTreeNode) get(path, wal));
        node.setEphemeral();
        node.setEphemeralOwner(ephemeralOwner);
        Set<String> ephemeralsOfOwner = ephemerals.putIfAbsent(ephemeralOwner, new HashSet<>());
        ephemeralsOfOwner.add(path);

        return true;
    }

    public synchronized MWZooKeeperNode get(String path) {
        path = preparePath(path);
        if (root == null)
            return null;

        return root.get(path);
    }

    public synchronized MWZooKeeperNode get(String path, boolean wal) {
        if (!wal)
            return get(path);

        path = preparePath(path);
        if (root == null)
            return null;

        return root.getUnconfirmed(path);
    }

    public synchronized MWZooKeeperNode set(String path, long zxid) {
        MWZooKeeperTreeNode node = (MWZooKeeperTreeNode) get(path);
        node.setAlternativeID(zxid);

        if (node.walIsEquivalent())
            node.mergeWalAlternative();

        return node;

    }

    public synchronized MWZooKeeperNode set(String path, long zxid, boolean wal) {
        if (!wal)
            return set(path, zxid);

        MWZooKeeperTreeNode node = (MWZooKeeperTreeNode) get(path, true);

        if (node == null)
            return null;

        if (node.isConfirmed()) {
            MWZooKeeperTreeNode walAlternative = new MWZooKeeperTreeNode(node);
            walAlternative.setAlternativeID(zxid);
            node.setWalAlternative(walAlternative);

            return walAlternative;
        } else {
            node.setAlternativeID(zxid);

            return node;
        }
    }

    public synchronized boolean remove(String path) {
        path = preparePath(path);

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

    public synchronized boolean remove(String path, boolean wal) {
        if (!wal)
            return remove(path);

        path = preparePath(path);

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

    public synchronized boolean removeEphemerals(String ephemeralOwner, boolean wal) {
        boolean removedAtLeastOneNode = false;
        Map<String, Set<String>> ephemerals = (wal) ? this.walEphemerals : this.confirmedEphemerals;
        for (String nodePath : ephemerals.get(ephemeralOwner)) {
            MWZooKeeperTreeNode node = ((MWZooKeeperTreeNode) get(nodePath, wal));
            if (!node.isEphemeral())
                continue;
            if (!node.getEphemeralOwner().equals(ephemeralOwner))
                continue;

            if (remove(nodePath, wal))
                removedAtLeastOneNode = true;
        }
        ephemerals.remove(ephemeralOwner);

        return removedAtLeastOneNode;
    }

    public synchronized void dump(String file) throws IOException {
        BufferedWriter bw = new BufferedWriter(new FileWriter(file));

        bw.write("digraph G {\n\tgraph [ordering=\"out\"];\n");

        if (root != null)
            root.dump(bw, "/");

        bw.write("}");
        bw.flush();
        bw.close();
    }
}
