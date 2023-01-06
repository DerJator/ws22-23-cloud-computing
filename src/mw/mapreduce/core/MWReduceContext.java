package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;


public class MWReduceContext implements MWContext<Iterable<String>> {
    MWReader<MWPair<String, Iterable<String>>> mwReduceReader;
    boolean outputCompleted;

    public MWReduceContext(MWReader<MWPair<String, Iterable<String>>> mwReduceReader) {
        this.mwReduceReader = mwReduceReader;
        outputCompleted = false;
    }

    @Override
    public MWReader<MWPair<String, Iterable<String>>> getReader() {
        return mwReduceReader;
    }

    @Override
    public void write(String key, String value) throws IOException {
        // TODO: maybe sort key value pairs
    }

    @Override
    public void outputComplete() throws IOException {
        outputCompleted = true;
    }
}
