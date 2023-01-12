package mw.mapreduce.reader;

import mw.mapreduce.util.MWPair;
import mw.mapreduce.util.MWSplitTextFileInput;

import java.io.IOException;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MWDumpReader implements MWReader<MWPair<String, String>>{
    private MWSplitTextFileInput splitReader;
    private String currentId = null;      // indicates if reader is in profile

    public MWDumpReader(String filepath) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath);
    }

    public MWDumpReader(String filepath, long start_index, long length) throws IOException {
        this.splitReader = new MWSplitTextFileInput(filepath, start_index, length);
    }

    @Override
    public MWPair<String, String> read() throws IOException {
        if (currentId == null && !findProfile())
            return null;

        while (true) {
            String friendId = getNextFriendId();
            if (friendId == null) {
                if (!findProfile())
                    return null;
                else
                    continue;
            }
            return new MWPair<>(currentId, friendId);
        }
    }

    private boolean findProfile() throws IOException {
        String line;
        while ((line = this.splitReader.readLine()) != null) {
            if (line.matches(".*\\| Facebook</title>$")) {
                this.currentId = getNextId();
                return true;
            }
        }
        return false;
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
            if (line.matches(".*\\| Facebook</title>$")) return null;

            if (line.contains("rel=\"friend\"")) {
                // found line containing the friend id
                // extract id
                Pattern pattern = Pattern.compile(".*facebook.com(/people/[\\w-]+)?/([\\w-]+)");
                Matcher matcher = pattern.matcher(line);
                if (!matcher.find())
                    throw new RuntimeException("Friend syntax does not include a friend id");
                return matcher.group(2);
            }
        }
    }
}
