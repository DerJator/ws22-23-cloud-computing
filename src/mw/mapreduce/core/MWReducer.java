package mw.mapreduce.core;

import java.util.Iterator;

import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

public class MWReducer implements Runnable {
    private MWReduceContext context;

    public MWReducer(){
        context = null;
    }

    @Override
    public void run() {
        MWReduceReader reader;
        if(context != null) {
            reader = (MWReduceReader) context.getReader();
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

}
