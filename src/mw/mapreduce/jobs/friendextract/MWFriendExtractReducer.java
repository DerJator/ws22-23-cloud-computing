package mw.mapreduce.jobs.friendextract;

import mw.mapreduce.core.MWContext;
import mw.mapreduce.core.MWReducer;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public class MWFriendExtractReducer extends MWReducer {
    @Override
    protected void reduce(String key , Iterable<String> values, MWContext <?> context) throws Exception {
        Iterator<String> iterator = values.iterator();
        Set<String> knownValues = new HashSet<>();

        while(iterator.hasNext()){
            String value = iterator.next();
            if (knownValues.add(value))
                context.write(key, value);
        }
    }
}
