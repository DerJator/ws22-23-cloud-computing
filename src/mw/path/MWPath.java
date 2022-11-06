package mw.path;

public class MWPath {
    private String[] path;
    private int numberOfIDs;
    private int numberOfCalls;

    public MWPath() {
    }

    public MWPath(String[] path, int numberOfIDs, int numberOfCalls) {
        this.path = path;
        this.numberOfIDs = numberOfIDs;
        this.numberOfCalls = numberOfCalls;
    }

    public String[] getPath() {
        return path;
    }

    public void setPath(String[] path) {
        this.path = path;
    }

    public int getNumberOfIDs() {
        return numberOfIDs;
    }

    public void setNumberOfIDs(int numberOfIDs) {
        this.numberOfIDs = numberOfIDs;
    }

    public int getNumberOfCalls() {
        return numberOfCalls;
    }

    public void setNumberOfCalls(int numberOfCalls) {
        this.numberOfCalls = numberOfCalls;
    }
}
