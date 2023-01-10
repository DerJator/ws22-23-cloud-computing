package mw.mapreduce.core;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.PriorityQueue;

import mw.mapreduce.reader.MWMergingReader;
import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

public class MWMapContext implements MWContext<String> {
    private MWReader<MWPair<String, String>> mwMapReader;
    private Comparator<MWPair<String, String>> comparator;
    private String tmpprefix;
    private int REDUCER_COUNT;

    private int tmpFileCounter;
    private ArrayList<String> tmpFileNames;
    private PriorityQueue<MWPair<String, String>> tmpList;
    private static final int TMP_LIST_MAX_SIZE = 10_000;

    public MWMapContext(String tmpprefix, MWReader<MWPair<String, String>> mwMapReader,
            Comparator<MWPair<String, String>> comparator, int REDUCER_COUNT) throws IOException {
        this.mwMapReader = mwMapReader;
        this.comparator = comparator;
        this.tmpprefix = tmpprefix;
        this.REDUCER_COUNT = REDUCER_COUNT;

        this.tmpFileCounter = -1;
        this.tmpFileNames = new ArrayList<>();
        this.tmpList = new PriorityQueue<>(comparator);
    }

    @Override
    public MWReader<MWPair<String, String>> getReader() {
        return mwMapReader;
    }

    @Override
    public void write(String key, String value) throws IOException {
        // add pair to sorted list
        tmpList.add(new MWPair<>(key, value));

        // if sorted list exceeds the size we want to hold in the RAM, write the list to
        // a temporary file
        if (tmpList.size() >= TMP_LIST_MAX_SIZE) {
            saveTmpList();
        }
    }

    @Override
    public void outputComplete() throws IOException {
        saveTmpList();

        // open a writer for each partition
        BufferedWriter[] writers = new BufferedWriter[REDUCER_COUNT];
        for (int i = 0; i < REDUCER_COUNT; ++i) {
            FileWriter writer = new FileWriter(String.format("%s_p-%d", tmpprefix, i));
            writers[i] = new BufferedWriter(writer);
        }

        // get a sorted list of all the pairs that this mapper produced
        MWMergingReader allPairs = new MWMergingReader(comparator, tmpFileNames.toArray(new String[0]));
        // assign each pair to a partition
        MWPair<String, String> pair = null;
        while ((pair = allPairs.read()) != null) {
            int partition = (pair.getKey().hashCode() & Integer.MAX_VALUE) % REDUCER_COUNT;
            writers[partition].write(pair.getKey() + "\t" + pair.getValue());
            writers[partition].newLine();
        }

        // close the writers for the partitions
        for (int i = 0; i < REDUCER_COUNT; ++i) {
            writers[i].close();
        }

        // delete all the temporary files
        tmpFileNames.forEach(filename -> {
            File f = new File(filename);
            f.delete();
        });

    }

    /**
     * stores the tmpList to a temporary file in order to keep RAM usage low
     * the tmp file name gets added to the tmpFileNames list
     *
     * @throws IOException
     */
    private void saveTmpList() throws IOException {
        if (tmpList.isEmpty())
            return;

        ++tmpFileCounter;
        String tmpFileName = String.format("%s_%d", tmpprefix, tmpFileCounter);
        this.tmpFileNames.add(tmpFileName);
        FileWriter fWriter = new FileWriter(tmpFileName);
        BufferedWriter writer = new BufferedWriter(fWriter);

        while (tmpList.size() > 0) {
            MWPair<String, String> p = tmpList.poll();
            writer.write(p.getKey() + "\t" + p.getValue());
            writer.newLine();
        }

        writer.close();
    }
}
