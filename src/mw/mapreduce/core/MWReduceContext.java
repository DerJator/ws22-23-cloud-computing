package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;

public class MWReduceContext implements MWContext{

    @Override
    public MWReader<MWPair> getReader() {
        return null;
    }

    @Override
    public void write(String key, String value) throws IOException {

    }

    @Override
    public void outputComplete() throws IOException {

    }
}
