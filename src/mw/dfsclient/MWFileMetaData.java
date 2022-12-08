package mw.dfsclient;

import java.util.*;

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
        for (DataBlock dataBlock : this.dataBlocks) {
            if (Objects.equals(dataBlock.getId(), id)) {
                ArrayList<String> newHosts = new ArrayList<>(dataBlock.getHosts());
                newHosts.add(host);
                dataBlock.setHosts(newHosts);

                ArrayList<Integer> newPorts = new ArrayList<>(dataBlock.getPorts());
                System.out.println(newPorts);
                newPorts.add(port);
                System.out.println(port);
                dataBlock.setPorts(newPorts);
                return;
            }
        }
        this.dataBlocks.add(new DataBlock(id, new ArrayList<>(Collections.singletonList(host)),
                new ArrayList<>(Collections.singletonList(port))));
    }

    public void increaseSize(int i) {
        this.size += Math.abs(i);
    }
}
