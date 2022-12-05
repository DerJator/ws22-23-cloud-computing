package mw.dfsclient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MWFileMetaData {
    private String name;
    private int size;
    private List<DataBlock> dataBlocks;

    public MWFileMetaData(String name) {
        this.name = name;
        this.size = 0;
        this.dataBlocks = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public int getSize() {
        return size;
    }

    public List<DataBlock> getDataBlocks() {
        return Collections.unmodifiableList(dataBlocks);
    }

    public void appendDataBlock(String host, int port, String blockId) {
        this.dataBlocks.add(new DataBlock(host, port, blockId));
    }

    public class DataBlock {
        private String host;
        private int port;
        private String blockId;

        public DataBlock(String host, int port, String blockId) {
            this.host = host;
            this.port = port;
            this.blockId = blockId;
        }

        public String getHost() {
            return host;
        }

        public int getPort() {
            return port;
        }

        public String getBlockId(){
            return blockId;
        }
    }
}
