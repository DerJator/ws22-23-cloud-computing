package mw.mapreduce.jobs.friendcount;

import mw.mapreduce.core.MWContext;
import mw.mapreduce.core.MWReducer;
import java.util.Iterator;

public class MWFriendCountReducer extends MWReducer {

    public MWFriendCountReducer(){
        super();
    }

    @Override
    protected void reduce(String key, Iterable<String> values, MWContext<?> context) throws Exception {
        int friendCounter = 0;
        Iterator<String> iterator = values.iterator();
        String nextLine = "", clearName = "";
        while(iterator.hasNext()){
            nextLine = iterator.next();
            if(nextLine.charAt(0) == '|'){
                clearName = nextLine.substring(1);
            } else {
                friendCounter++;
            }
        }
        context.write(clearName, String.valueOf(friendCounter));
        context.outputComplete();
    }
}
