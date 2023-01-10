package mw.mapreduce.reader;

import mw.mapreduce.util.MWPair;

import java.io.IOException;

public class MWDumpReader implements MWReader<MWPair<String, String>>{
    @Override
    public MWPair<String, String> read() throws IOException {
        return null;
    }
}
