package mw.mapreduce.reader;

import java.io.IOException;

import mw.mapreduce.util.MWPair;
import mw.mapreduce.util.MWSplitTextFileInput;

public class MWKeyValueReader implements MWReader<MWPair<String, String>> {
    private MWSplitTextFileInput splitReader;

    public MWKeyValueReader(String filepath) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath);
    }

    @Override
    public MWPair<String, String> read() throws IOException {
        String line = this.splitReader.readLine();
        if (line == null)
            return null;

        String[] kv = line.split("\t", 2);
        if (kv.length != 2)
            return null;

        return new MWPair<>(kv[0], kv[1]);
    }

    public void close() throws IOException {
        this.splitReader.close();
    }
}
