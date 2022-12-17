package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;
import java.util.Comparator;

public class MWMapContext implements MWContext {
    MWReader<MWPair> mwMapReader;
    Comparator<String> comparator;
    boolean outputCompleted;

    public MWMapContext(MWReader<MWPair> mwMapReader, Comparator<String> comparator) {
        this.mwMapReader = mwMapReader;
        this.comparator = comparator;
        outputCompleted = false;
    }
    @Override
    public MWReader<MWPair> getReader() {
        return mwMapReader;
    }

    @Override
    public void write(String key, String value) throws IOException {
        // TODO: use comparator to sort key value pairs

    }

    @Override
    public void outputComplete() throws IOException {
        outputCompleted = true;
    }
}
