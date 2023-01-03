package mw.mapreduce.jobs.friendsort;

import java.util.Comparator;

public class FriendSortComparator implements Comparator<String> {

    @Override
    public int compare(String o1, String o2) {
        return -o1.compareTo(o2); // Flip sign since we need a descending order
    }
}
