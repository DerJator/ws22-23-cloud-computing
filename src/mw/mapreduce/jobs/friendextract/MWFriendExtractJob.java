package mw.mapreduce.jobs.friendextract;

import mw.mapreduce.jobs.friendsort.FriendSortComparator;
import mw.mapreduce.core.MWJob;
import mw.mapreduce.reader.MWDumpReader;
import mw.mapreduce.reader.MWKeyValueReader;
import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

import java.io.IOException;
import java.util.Comparator;

public class MWFriendExtractJob extends MWJob {
    public MWFriendExtractJob(){
        super();
    }
    @Override
    public MWFriendExtractMapper createMapper(){
        return new MWFriendExtractMapper();
    }

    @Override
    public MWFriendExtractReducer createReducer(){
        return new MWFriendExtractReducer();
    }

    @Override
    public Comparator<String> getComparator(){
        return new FriendSortComparator();
    }

    @Override
    public MWReader<MWPair<String, String>> createInputReader(String filepath, long start_index, long length) throws IOException {
        return new MWDumpReader(filepath, start_index, length);
    }
}