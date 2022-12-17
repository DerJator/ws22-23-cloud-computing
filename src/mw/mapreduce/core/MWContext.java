package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;

public interface MWContext <VALUETYPE> {
    // Input
    MWReader<MWPair<String, VALUETYPE>> getReader();

    // Output
    void write(String key, String value) throws IOException;
    void outputComplete() throws IOException;
}
