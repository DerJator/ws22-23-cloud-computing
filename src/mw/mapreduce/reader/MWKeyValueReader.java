package mw.mapreduce.reader;

import java.io.IOException;

import mw.mapreduce.util.MWPair;
import mw.mapreduce.util.MWSplitTextFileInput;

public class MWKeyValueReader implements MWReader<MWPair<String, String>> {
    private MWSplitTextFileInput splitReader;
    private long currentLine = 0;

    public MWKeyValueReader(String filepath) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath);
    }

    public MWKeyValueReader(String filepath, long start_index, long length) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath, start_index, length);
    }

    @Override
    public MWPair<String, String> read() throws IOException {
        String line = this.splitReader.readLine();
        if (line == null)
            return null;

        String key;
        String value;

        String[] kv = line.split("\t", 2);
        if (kv.length == 1) {
            key = String.valueOf(currentLine);
            value = kv[0];
        } else if (kv.length == 2) {
            key = kv[0];
            value = kv[1];
        } else {
            return null;
        }

        ++currentLine;

        return new MWPair<>(key, value);
    }

    public void close() throws IOException {
        this.splitReader.close();
    }
}
