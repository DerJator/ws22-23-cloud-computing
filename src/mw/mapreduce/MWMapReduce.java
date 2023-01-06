package mw.mapreduce;

import java.io.File;
import java.io.IOException;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import mw.mapreduce.core.MWJob;
import mw.mapreduce.core.MWMapContext;
import mw.mapreduce.core.MWMapper;
import mw.mapreduce.core.MWReduceContext;
import mw.mapreduce.reader.MWMergingReader;
import mw.mapreduce.reader.MWReader;
import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

public class MWMapReduce {

    private static int MAPPER_COUNT = 8;
    private static int REDUCER_COUNT = 4;

    private static File infile;
    private static MWJob jobFactory;
    private static Comparator<MWPair<String, String>> pairComparator;

    private static void mapPhase(String tmpPrefix) throws InterruptedException, IOException {
        ExecutorService mapExecutor = Executors.newFixedThreadPool(MAPPER_COUNT);
        // partition the input data
        long inputPartitionSize = infile.length() / MAPPER_COUNT;
        for (int i = 0; i < MAPPER_COUNT; ++i) {
            long currentUpperBoundary = (i + 1) * inputPartitionSize;
            if (i == MAPPER_COUNT - 1)
                currentUpperBoundary += infile.length() % MAPPER_COUNT;

            // create a reader that supplies one partition of infile for one mapper
            MWReader<MWPair<String, String>> reader = jobFactory.createInputReader(infile.getName(),
                    i * inputPartitionSize,
                    currentUpperBoundary);

            MWMapContext mapContext = new MWMapContext(String.format("%s_%d", tmpPrefix, i), reader,
                    jobFactory.getComparator());
            MWMapper mapper = jobFactory.createMapper();
            mapper.setContext(mapContext);

            mapExecutor.execute(mapper);
        }

        mapExecutor.shutdown();
        mapExecutor.awaitTermination(5, TimeUnit.MINUTES);
    }

    private static void reducePhase(String outPrefix) {
        ExecutorService reduceExecutor = Executors.newFixedThreadPool(REDUCER_COUNT);

        try {
            MWReduceContext reduceContext = new MWReduceContext(
                    new MWReduceReader(new MWMergingReader(pairComparator, "")));
        } catch (IOException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }

    }

    public static void main(String[] args) throws InterruptedException {
        if (args.length != 4) {
            System.err.println("Usage: MWMapReduce <app> <infile> <tmpprefix> <outprefix>");
            System.exit(1);
        }
        String tmpPrefix = args[2];
        String outPrefix = args[3];

        String mapperCount = System.getenv("MAPPER_COUNT");
        String reducerCount = System.getenv("REDUCER_COUNT");
        if (mapperCount != null)
            MAPPER_COUNT = Integer.parseInt(mapperCount);
        if (reducerCount != null)
            REDUCER_COUNT = Integer.parseInt(reducerCount);

        infile = new File(args[1]);
        if (!infile.exists() || !infile.isFile()) {
            System.err.println(String.format("%s does not exist or is not a file.", infile.getName()));
            System.exit(1);
        }

        // determine which app should be run and select the job factory accordingly
        switch (args[0]) {
            case "friendsort":
                // jobFactory = new MWFriendSortJob();
                jobFactory = null;
                break;
            case "firendextract":
                // jobFactory = new MWFirendExtractJob();
                jobFactory = null;
                break;
            default:
                jobFactory = new MWJob();
                break;
        }

        pairComparator = new Comparator<>() {
            @Override
            public int compare(MWPair<String, String> p1, MWPair<String, String> p2) {
                return jobFactory.getComparator().compare(p1.getKey(), p2.getKey());
            }

        };

        try {
            mapPhase(tmpPrefix);
        } catch (IOException e) {
            e.printStackTrace();
            System.exit(1);
        }
        // sort();
        reducePhase(outPrefix);

        // get the user configured comparator
        java.util.Comparator<String> comparator = jobFactory.getComparator();
    }
}
