package mw.mapreduce.reader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import mw.mapreduce.util.MWPair;

public class MWMergingReader implements MWReader<MWPair<String, String>> {
    private Comparator<MWPair<String, String>> comparator;
    private List<MWKeyValueReader> readers = new ArrayList<>();
    private PriorityQueue<MWPair<String, String>> queue;

    // these two are used to keep the size of the queue small.
    // the queue contains only one pair of each reader at a time.
    // these two collections store information about which reader the pairs in queue
    // originate from. This can be used to only read a new value from a reader, when
    // the previously read value is not in the queue anymore.
    private Map<MWPair<String, String>, MWKeyValueReader> pairOriginReader = new HashMap<>();
    private Set<MWKeyValueReader> readerWithUnusedPair = new HashSet<>();

    public MWMergingReader(Comparator<MWPair<String, String>> comparator, String... files) throws IOException {
        this.comparator = comparator;
        this.queue = new PriorityQueue<>(this.comparator);

        for (String file : files) {
            this.readers.add(new MWKeyValueReader(file));
        }
    }

    @Override
    public MWPair<String, String> read() throws IOException {
        for (MWKeyValueReader reader : this.readers) {
            if (readerWithUnusedPair.contains(reader))
                continue;

            MWPair<String, String> pair = reader.read();
            if (pair != null) {
                queue.add(pair);
                pairOriginReader.put(pair, reader);
                readerWithUnusedPair.add(reader);
            }
        }

        MWPair<String, String> retPair = this.queue.poll();
        MWKeyValueReader retPairReader = pairOriginReader.remove(retPair);
        readerWithUnusedPair.remove(retPairReader);

        return retPair;
    }

    private void close() throws IOException {
        for (MWKeyValueReader reader : this.readers) {
            reader.close();
        }
    }
}
