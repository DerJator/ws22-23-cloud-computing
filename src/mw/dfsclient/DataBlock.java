package mw.dfsclient;

import java.util.ArrayList;
import java.util.List;

public class DataBlock {
    private String id;
    private List<String> hosts;
    private List<Integer> ports;

    public DataBlock() {

    }

    public DataBlock(String id, List<String> hosts, List<Integer> ports) {
        this.id = id;
        this.hosts = hosts;
        this.ports = ports;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public List<String> getHosts() {
        return hosts;
    }

    public void setHosts(List<String> hosts) {
        this.hosts = hosts;
    }

    public List<Integer> getPorts() {
        return ports;
    }

    public void setPorts(List<Integer> ports) {
        this.ports = ports;
    }
}

