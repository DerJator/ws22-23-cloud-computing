package mw.mapreduce.core;

import java.io.IOException;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

public class MWMapper implements Runnable {

    private MWMapContext context;

    public MWMapper() {
        context = null;
    }

    @Override
    public void run() {
        if (context == null) {
            System.out.printf("Mapper %s has no context", Thread.currentThread().getName());
            return;
        }

        MWReader<MWPair<String, String>> reader = context.getReader();

        MWPair<String, String> pair = null;
        try {
            while ((pair = reader.read()) != null) {
                map(pair.getKey(), pair.getValue(), context);
            }
            context.outputComplete();
        } catch (IOException e) {
            e.printStackTrace();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setContext(MWMapContext context) {
        this.context = context;
    }

    protected void map(String key, String value, MWContext<?> context) throws Exception {
        context.write(key, value);
    }
}
