package mw.mapreduce.jobs.friendsort;

import mw.mapreduce.core.MWContext;
import mw.mapreduce.core.MWMapper;

public class MWFriendSortMapper extends MWMapper {

    public MWFriendSortMapper(){
        super();
    }

    @Override
    // Key: ID, value: n of friends
    protected void map(String key , String value , MWContext<?> context) throws Exception {
        context.write(value, key); // Flip value and key
    }

}
