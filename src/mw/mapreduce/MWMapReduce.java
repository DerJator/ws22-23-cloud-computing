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
import mw.mapreduce.core.MWReducer;
import mw.mapreduce.jobs.friendcount.MWFriendCountJob;
import mw.mapreduce.jobs.friendextract.MWFriendExtractJob;
import mw.mapreduce.jobs.friendsort.MWFriendSortJob;
import mw.mapreduce.reader.MWMergingReader;
import mw.mapreduce.reader.MWReader;
import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

public class MWMapReduce {

    private static int MAPPER_COUNT = 4;
    private static int REDUCER_COUNT = 2;

    private static File infile;
    private static MWJob jobFactory;
    private static Comparator<MWPair<String, String>> pairComparator;

    private static void mapPhase(String tmpPrefix) throws InterruptedException, IOException {
        ExecutorService mapExecutor = Executors.newFixedThreadPool(MAPPER_COUNT);
        // partition the input data
        long inputPartitionSize = infile.length() / MAPPER_COUNT;
        for (int i = 0; i < MAPPER_COUNT; ++i) {
            long bytesToRead = inputPartitionSize;
            if (i == MAPPER_COUNT - 1)
                bytesToRead += infile.length() % MAPPER_COUNT;

            // create a reader that supplies one partition of infile for one mapper
            MWReader<MWPair<String, String>> reader = jobFactory.createInputReader(infile.getName(),
                    i * inputPartitionSize,
                    bytesToRead);

            MWMapContext mapContext = new MWMapContext(String.format("%s_%d", tmpPrefix, i), reader,
                    pairComparator, REDUCER_COUNT);
            MWMapper mapper = jobFactory.createMapper();
            mapper.setContext(mapContext);

            mapExecutor.execute(mapper);
        }

        mapExecutor.shutdown();
        mapExecutor.awaitTermination(5, TimeUnit.MINUTES);
    }

    private static void reducePhase(String outPrefix, String tmpPrefix) throws IOException, InterruptedException {
        ExecutorService reduceExecutor = Executors.newFixedThreadPool(REDUCER_COUNT);

        for (int i = 0; i < REDUCER_COUNT; ++i) {
            // get all the filenames of partitions created by the mappers that this reducer
            // shall process
            String[] partitions = new String[MAPPER_COUNT];
            for (int j = 0; j < MAPPER_COUNT; ++j) {
                partitions[j] = String.format("%s_%d_p-%d", tmpPrefix, j, i);
            }
            // create a reader over all the partitions for this reducer
            MWReduceReader reader = new MWReduceReader(new MWMergingReader(pairComparator, partitions));
            MWReduceContext reduceContext = new MWReduceContext(String.format("%s_%d", outPrefix, i), reader);

            MWReducer reducer = jobFactory.createReducer();
            reducer.setContext(reduceContext);

            reduceExecutor.execute(reducer);
        }

        reduceExecutor.shutdown();
        reduceExecutor.awaitTermination(5, TimeUnit.MINUTES);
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
                System.out.println("Executing FriendSortJob");
                jobFactory = new MWFriendSortJob();
                break;
            case "friendextract":
                System.out.println("Executing FriendExtractJob");
                jobFactory = new MWFriendExtractJob();
                break;
            case "friendcount":
                System.out.println("Executing FriendCountJob");
                jobFactory = new MWFriendCountJob();
                break;
            default:
                System.out.println("Executing default job");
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

        try {
            reducePhase(outPrefix, tmpPrefix);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
