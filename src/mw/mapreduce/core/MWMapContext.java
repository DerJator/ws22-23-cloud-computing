package mw.mapreduce.core;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.Collectors;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

public class MWMapContext implements MWContext<String> {
    MWReader<MWPair<String, String>> mwMapReader;
    Comparator<String> comparator;
    boolean outputCompleted;

    public MWMapContext(String filename, MWReader<MWPair<String, String>> mwMapReader, Comparator<String> comparator) {
        this.mwMapReader = mwMapReader;
        this.comparator = comparator;
        outputCompleted = false;
    }

    @Override
    public MWReader<MWPair<String, String>> getReader() {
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
        // TODO partition pairs
        /*
         * jeder mapper bekommt seine eigene Partition pro reducer
         * e.g. 4 Mapper->8 Partitionen bei 2 reducern
         * reducer bekommt dann merge reader ueber die 4 Partitionen, die fuer ihn
         * gedacht sind.
         * werte muessen sortiert in partition geschrieben werden
         * partitionId = (key.hash() & Integer.MAX_VALUE) % NUM_REDUCERS
         */
    }
}
