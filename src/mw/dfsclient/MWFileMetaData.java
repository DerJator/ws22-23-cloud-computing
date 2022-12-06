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


    public void appendDataBlock(String id, String host, int port) {
        this.dataBlocks.add(new DataBlock(id, host, port));
    }

    public void increaseSize(int i) {
        this.size += Math.abs(i);
    }


    public class DataBlock {
        private String id;
        private String host;
        private int port;



        public DataBlock(String id, String host, int port) {
            this.id = id;
            this.host = host;
            this.port = port;
        }

        public String getId() {
            return id;
        }

        public String getHost() {
            return host;
        }

        public int getPort() {
            return port;
        }

    }
}
