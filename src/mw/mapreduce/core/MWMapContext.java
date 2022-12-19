package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;
import java.util.Comparator;
import java.util.Iterator;

public class MWMapContext implements MWContext<Iterator<String>> {
    MWReader<MWPair<String, Iterator<String>>> mwMapReader;
    Comparator<String> comparator;
    boolean outputCompleted;

    public MWMapContext(MWReader<MWPair<String, Iterator<String>>> mwMapReader, Comparator<String> comparator) {
        this.mwMapReader = mwMapReader;
        this.comparator = comparator;
        outputCompleted = false;
    }
    @Override
    public MWReader<MWPair<String, Iterator<String>>> getReader() {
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
