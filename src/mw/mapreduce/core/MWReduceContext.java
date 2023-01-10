package mw.mapreduce.core;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

public class MWReduceContext implements MWContext<Iterable<String>> {
    private MWReduceReader reduceReader;
    private BufferedWriter writer;

    public MWReduceContext(String outFilename, MWReduceReader reduceReader)
            throws IOException {
        this.reduceReader = reduceReader;

        FileWriter fWriter = new FileWriter(outFilename);
        this.writer = new BufferedWriter(fWriter);
    }

    @Override
    public MWReader<MWPair<String, Iterable<String>>> getReader() {
        return this.reduceReader;
    }

    @Override
    public void write(String key, String value) throws IOException {
        writer.write(key + "\t" + value);
        writer.newLine();
    }

    @Override
    public void outputComplete() throws IOException {
        this.writer.close();
    }
}
