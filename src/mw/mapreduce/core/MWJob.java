package mw.mapreduce.core;

import java.io.IOException;
import java.util.Comparator;

import mw.mapreduce.reader.MWKeyValueReader;
import mw.mapreduce.reader.MWReader;
import mw.mapreduce.util.MWPair;

public class MWJob {
   protected MWReader<MWPair<String, String>> reader;
   protected java.util.Comparator<String> comparator;

   public MWJob() {
      this.comparator = new Comparator<String>() {
         @Override
         public int compare(String s1, String s2) {
            return s1.compareTo(s2);
         }
      };
   }

   public MWMapper createMapper() {
      return new MWMapper();
   }

   public MWReducer createReducer() {
      return new MWReducer();
   }

   public MWReader<MWPair<String, String>> createInputReader(String filepath, long start_index, long length)
         throws IOException {
      this.reader = new MWKeyValueReader(filepath, start_index, length);
      return this.reader;
   }

   public java.util.Comparator<String> getComparator() {
      return this.comparator;
   }
}
