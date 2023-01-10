package mw.mapreduce.reader;

import mw.mapreduce.util.MWPair;
import mw.mapreduce.util.MWSplitTextFileInput;

import java.io.IOException;

public class MWDumpReader implements MWReader<MWPair<String, String>>{
    private MWSplitTextFileInput splitReader;
    private long currentLine = 0;

    public MWDumpReader(String filepath) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath);
    }

    public MWDumpReader(String filepath, long start_index, long length) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath, start_index, length);
    }

    @Override
    public MWPair<String, String> read() throws IOException {
        String line = this.splitReader.forceReadLine();
        if (line == null)
            return null;
        String key = null;
        String value = null;

        // Found profile
        if (line.matches("\\| Facebook</title>$")) {

        }

        // Found profil id
        if (line.contains("id=\"next\"")) {
            // extract id
            String[] splitLine = line.split("/");
            line = splitLine[splitLine.length - 2];
            splitLine = line.split("\"", 2);
            key = splitLine[0];
        }


        ++currentLine;

        return new MWPair<>(key, value);
    }
}
