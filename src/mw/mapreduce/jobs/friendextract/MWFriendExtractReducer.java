package mw.mapreduce.jobs.friendextract;

import mw.mapreduce.core.MWContext;
import mw.mapreduce.core.MWReducer;

import java.util.Iterator;

public class MWFriendExtractReducer extends MWReducer {
    @Override
    protected void reduce(String key , Iterable<String> values, MWContext <?> context) throws Exception {
        Iterator<String> iterator = values.iterator();
        while(iterator.hasNext()){
            // TODO: Remove duplicates
            context.write(key, iterator.next());
        }
        context.outputComplete();
    }

}
