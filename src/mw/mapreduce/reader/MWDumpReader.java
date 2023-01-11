package mw.mapreduce.reader;

import mw.mapreduce.util.MWPair;
import mw.mapreduce.util.MWSplitTextFileInput;

import java.io.IOException;
import java.util.Objects;

public class MWDumpReader implements MWReader<MWPair<String, String>>{
    private MWSplitTextFileInput splitReader;
    private String currentId = "";      // indicates if reader is in profile

    public MWDumpReader(String filepath) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath);
    }

    public MWDumpReader(String filepath, long start_index, long length) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath, start_index, length);
    }

    @Override
    public MWPair<String, String> read() throws IOException {
        String line = "";

        // If reader is not (yet or again) in a profile, use normal readLine
        if (Objects.equals(currentId, "")) {
            while (line != null) {
                line = this.splitReader.readLine();

                if (line.matches("\\| Facebook</title>$")) {
                    // found profile - reader has to read till end of profile
                    currentId = getNextId();
                    String friendId = getNextFriendId();
                    return new MWPair<>(currentId, friendId);
                }
            }
            return null;    // reader reached its capacity or EOF
        } else {
            // If reader was already in profile, get next friend id
            String friendId = getNextFriendId();
            if (friendId == null) {
                currentId = "";     // leave profile
                return null;        // TODO: Should not return null, instead use normal reader
            }
            return new MWPair<>(currentId, friendId);
        }


    }

    private String getNextId() throws IOException {
        String line;
        while (true) {
            line = this.splitReader.forceReadLine();

            if (line.contains("id=\"next\"")) {
                // found line containing the profil id
                // extract id
                String[] splitLine = line.split("/");
                line = splitLine[splitLine.length - 2];
                splitLine = line.split("\"", 2);
                return splitLine[0];
            }
        }
    }

    private String getNextFriendId() throws IOException {
        String line;
        while (true) {
            line = this.splitReader.forceReadLine();

            // If we read the title of the next profile, there were no friends left
            if (line.matches("\\| Facebook</title>$")) return null;

            if (line.contains("rel=\"friend\"")) {
                // found line containing the friend id
                // extract id
                String[] splitLine = line.split("/", 6);
                line = splitLine[splitLine.length - 1];
                splitLine = line.split("\"", 2);
                return splitLine[0];
            }
        }
    }
}
