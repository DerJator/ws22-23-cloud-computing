package mw.mapreduce.jobs.friendsort;

import mw.mapreduce.core.MWJob;
import mw.mapreduce.core.MWMapper;
import mw.mapreduce.core.MWReducer;

import java.util.Comparator;

public class MWFriendSortJob extends MWJob {

    public MWFriendSortJob(){
        this.comparator = new FriendSortComparator();
    }

    @Override
    public MWMapper createMapper(){
       return new MWFriendSortMapper();
    }

    @Override
    public MWReducer createReducer(){
        return new MWReducer(); // Standard implementations suffices
    }

    @Override
    public Comparator<String> getComparator(){
        return this.comparator;
    }
}
