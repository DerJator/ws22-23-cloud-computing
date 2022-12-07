package mw.dfsclient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MWFileMetaData {
    private String name;
    private int size;
    private List<DataBlock> dataBlocks;

    public MWFileMetaData() {
    }
    public MWFileMetaData(String name) {
        this.name = name;
        this.size = 0;
        this.dataBlocks = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public List<DataBlock> getDataBlocks() {
        return Collections.unmodifiableList(dataBlocks);
    }

    public void setDataBlocks(List<DataBlock> dataBlocks) {
        this.dataBlocks = new ArrayList<>(dataBlocks);
    }

    public void appendDataBlock(String id, String host, int port) {
        this.dataBlocks.add(new DataBlock(id, host, port));
    }

    public void increaseSize(int i) {
        this.size += Math.abs(i);
    }
}
