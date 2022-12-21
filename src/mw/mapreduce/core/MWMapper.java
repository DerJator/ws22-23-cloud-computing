package mw.mapreduce.core;

import mw.mapreduce.reader.MWReader;
import mw.mapreduce.reader.MWReduceReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;
import java.util.Iterator;

public class MWMapper implements Runnable {

    private MWMapContext context;

    public MWMapper(){
        context = null;
    }

    @Override
    public void run() {
        MWReader<MWPair<String, Iterator<String>>> reader;
        if(context != null) {
            reader = context.getReader();
        } else {
            System.out.printf("Mapper %s has no context", Thread.currentThread().getName());
            return;
        }
        // Iterate through all the assigned data and map it
        try {
            MWPair<String, Iterator<String>> data = reader.read();
            Iterator<String> iterator = data.getValue();
            while(iterator.hasNext()) {
                map(data.getKey(), iterator.next(), context);
            }
            context.outputComplete();
        } catch(Exception e) {
            e.printStackTrace();
        }
    }

    public void setContext(MWMapContext context){
        this.context = context;
    }

    protected void map(String key , String value , MWContext <?> context) throws Exception {
        context.write(key, value);
    }
}
