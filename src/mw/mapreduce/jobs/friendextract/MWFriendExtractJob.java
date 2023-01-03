package mw.mapreduce.jobs.friendextract;

import mw.mapreduce.jobs.friendsort.FriendSortComparator;

import java.util.Comparator;

public class MWFriendExtractJob extends MWJob {
    public MWFriendExtractMapper createMapper(){
        return new MWFriendExtractMapper();
    }

    public MWFriendExtractReducer createReducer(){
        return new MWFriendExtractReducer();
    }

    @Override
    public Comparator<String> getComparator(){
        return new FriendSortComparator();
    }
}