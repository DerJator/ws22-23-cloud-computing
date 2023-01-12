package mw.mapreduce.jobs.friendextract;

import mw.mapreduce.core.MWContext;
import mw.mapreduce.core.MWMapper;

public class MWFriendExtractMapper extends MWMapper {
    @Override
    protected void map(String key, String value, MWContext<?> context) throws Exception {
        context.write(key, value);
        context.write(value, key);
    }
}
