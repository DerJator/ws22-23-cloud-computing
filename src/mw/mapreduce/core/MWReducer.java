package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;
import java.util.Iterator;

public abstract class MWReducer implements Runnable {
    private MWReduceContext context;

    public MWReducer(){
        context = null;
    }

    @Override
    public void run() {
        MWReduceReader reader;
        if(context != null) {
            reader = context.getReader();
        } else {
            System.out.printf("Reducer %s has no context", Thread.currentThread().getName());
            return;
        }
        try {
            MWPair<String, Iterable<String>> valuesForKey = reader.read();
            reduce(valuesForKey.getKey(), valuesForKey.getValue(), context);
        } catch(Exception e) {
            e.printStackTrace();
        }
    }

    public void setContext(MWReduceContext context){
        this.context = context;
    }


    // Method takes key and iterator of values to that key, as provided by the context
    protected void reduce(String key , Iterable<String> values, MWContext <?> context) throws Exception {
        Iterator<String> iterator = values.iterator();
        while(iterator.hasNext()){
            context.write(key, iterator.next());
        }
        context.outputComplete();
    }

    // Key: ID, value: n of friends
    protected abstract void map(String key, String value, MWContext<?> context) throws Exception;
}
