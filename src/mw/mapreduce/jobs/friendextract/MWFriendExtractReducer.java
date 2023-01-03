package mw.mapreduce.jobs.friendextract;

import mw.mapreduce.core.MWContext;
import mw.mapreduce.core.MWReducer;

public class MWFriendExtractReducer extends MWReducer {
    @Override
    protected void map(String key , String value , MWContext<?> context) throws Exception {
        context.write(value, key);
    }

}
