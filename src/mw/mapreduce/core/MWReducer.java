package mw.mapreduce.core;

import java.io.IOException;
import java.util.Iterator;

import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

public class MWReducer implements Runnable {
    private MWReduceContext context;

    public MWReducer() {
        context = null;
    }

    @Override
    public void run() {
        if (context == null) {
            System.out.printf("Reducer %s has no context", Thread.currentThread().getName());
            return;
        }

        MWReduceReader reader = (MWReduceReader) context.getReader();

        MWPair<String, Iterable<String>> pair;
        try {
            while ((pair = reader.read()) != null) {
                reduce(pair.getKey(), pair.getValue(), context);
            }
            context.outputComplete();
        } catch (IOException e) {
            e.printStackTrace();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setContext(MWReduceContext context) {
        this.context = context;
    }

    // Method takes key and iterator of values to that key, as provided by the
    // context
    protected void reduce(String key, Iterable<String> values, MWContext<?> context) throws Exception {
        Iterator<String> iterator = values.iterator();
        while (iterator.hasNext()) {
            context.write(key, iterator.next());
        }
    }

}
