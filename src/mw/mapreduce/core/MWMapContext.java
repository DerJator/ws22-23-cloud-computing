package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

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
        // Read already written pairs
        FileReader reader = new FileReader("tmpprefix1.txt");
        BufferedReader bufferedReader = new BufferedReader(reader);
        ArrayList<MWPair<String, String>> pairs = new ArrayList<>();
        String rawPair;

        while ((rawPair = bufferedReader.readLine()) != null) {
            String[] pair = rawPair.split("\\$", 0);
            pairs.add(new MWPair<>(pair[0], pair[1]));
        }
        reader.close();

        // Add new pair and sort them
        pairs.add(new MWPair<>(key, value));
        pairs.stream().map(MWPair::getKey).collect(Collectors.toList()).sort(comparator);

        // Overwrite old file by expanded and sorted list of pairs
        FileWriter writer = new FileWriter("tmpprefix1.txt");
        BufferedWriter bufferedWriter = new BufferedWriter(writer);
        for (MWPair<String, String> pair : pairs) {
            bufferedWriter.write(pair.getKey() + "$" + pair.getValue());
            bufferedWriter.newLine();
        }

        bufferedWriter.close();
    }

    @Override
    public void outputComplete() throws IOException {
        outputCompleted = true;
    }
}
