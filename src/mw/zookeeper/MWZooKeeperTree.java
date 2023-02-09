package mw.zookeeper;

public class MWZooKeeperTree {
    private MWZooKeeperTreeNode root;

    public MWZooKeeperTreeNode add(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty())
            // muss root geloescht und neu erstellt werden?
            return root;

        return root.add(path);
    }

    public MWZooKeeperTreeNode get(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty())
            return root;

        return root.get(path);
    }

    public void remove(String path) {
        if (path.charAt(0) == '/')
            path = path.substring(1);
        if (path.isEmpty())
            // remove root?
            return;

        root.remove(path);
    }
}
