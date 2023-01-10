package mw.mapreduce.jobs.friendcount;

import mw.mapreduce.core.MWJob;
import mw.mapreduce.core.MWReducer;

public class MWFriendCountJob extends MWJob {

    public MWFriendCountJob(){
        super();
    }

    @Override
    public MWReducer createReducer(){
        return new MWFriendCountReducer();
    }

}

