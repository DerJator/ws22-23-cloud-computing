package mw.dfsclient;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

import mw.dfsclient.MWNameNode.LockStatus;
import mw.dfsclient.MWNameNode.MetaDataLockStatusWrapper;

public class MWNameNodeJournal {

    private FileOutputStream stateFos;
    private DataOutputStream stateDos;

    private FileOutputStream journalFos;
    private DataOutputStream journalDos;

    private MWNameNode nameNode;

    private int journalSize;
    private static final int MAX_SIZE = 20;

    String stateFilename;
    String journalFilename;

    public MWNameNodeJournal(String fileName, MWNameNode nameNode) throws FileNotFoundException {
        stateFilename = fileName + ".state";
        journalFilename = fileName + ".journal";

        this.nameNode = nameNode;
        this.journalSize = 0;

        stateFos = new FileOutputStream(stateFilename, true);
        stateDos = new DataOutputStream(new BufferedOutputStream(stateFos));

        journalFos = new FileOutputStream(journalFilename, true);
        journalDos = new DataOutputStream(new BufferedOutputStream(journalFos));

    }

    public enum JournalEntryType {
        CreateFile(0),
        DeleteFile(1),
        LockFile(2),
        UnlockFile(3),
        AllocBlock(4),
        UpdateMetaDataBlock(5),
        UpdateMetaDataSize(6),
        RefreshLock(7);

        private JournalEntryType(int id) {
            this.id = id;
        }

        public int id;

        public static JournalEntryType getById(int id) {
            switch (id) {
                case 0:
                    return CreateFile;
                case 1:
                    return DeleteFile;
                case 2:
                    return LockFile;
                case 3:
                    return UnlockFile;
                case 4:
                    return AllocBlock;
                case 5:
                    return UpdateMetaDataBlock;
                case 6:
                    return UpdateMetaDataSize;
                case 7:
                    return RefreshLock;
                default:
                    System.out.println("JournalEntryType: " + id);
                    return null;
            }
        }
    }

    /*
     * @param mdlsWrapper
     *
     * @param blockId only needs to be set when action is AllocBlock
     *
     * @param action
     */
    public void writeJournal(MetaDataLockStatusWrapper mdlsWrapper, String blockId, JournalEntryType action) {
        nameNode.rLock.lock();

        try {
            journalDos.writeInt(action.id);
            switch (action) {
                case CreateFile:
                case LockFile:
                    journalDos.writeInt(mdlsWrapper.getMetaData().getName().length());
                    journalDos.write(mdlsWrapper.getMetaData().getName().getBytes());
                    journalDos.writeInt(mdlsWrapper.getLockStatus().getLeaseId().length());
                    journalDos.write(mdlsWrapper.getLockStatus().getLeaseId().getBytes());
                    journalDos.writeLong(mdlsWrapper.getLockStatus().getValidUntil().toEpochMilli());
                    break;
                case UnlockFile:
                case DeleteFile:
                    journalDos.writeInt(mdlsWrapper.getMetaData().getName().length());
                    journalDos.write(mdlsWrapper.getMetaData().getName().getBytes());
                    break;
                case RefreshLock:
                    journalDos.writeInt(mdlsWrapper.getMetaData().getName().length());
                    journalDos.write(mdlsWrapper.getMetaData().getName().getBytes());
                    journalDos.writeLong(mdlsWrapper.getLockStatus().getValidUntil().toEpochMilli());
                    break;
                case AllocBlock:
                    if (blockId == null)
                        throw new IllegalArgumentException();
                    journalDos.writeInt(blockId.length());
                    journalDos.write(blockId.getBytes());
                    break;
                case UpdateMetaDataBlock:
                    journalDos.writeInt(mdlsWrapper.getMetaData().getName().getBytes().length);
                    journalDos.write(mdlsWrapper.getMetaData().getName().getBytes());
                    journalDos.writeInt(blockId.length());
                    journalDos.write(blockId.getBytes());
                    for (DataBlock block : mdlsWrapper.getMetaData().getDataBlocks()) {
                        if (block.getId().equals(blockId)) {
                            List<String> hosts = block.getHosts();
                            List<Integer> ports = block.getPorts();
                            journalDos.writeInt(hosts.size());
                            for (int i = 0; i < hosts.size(); ++i) {
                                String host = hosts.get(i);
                                int port = ports.get(i);

                                journalDos.writeInt(host.length());
                                journalDos.write(host.getBytes());
                                journalDos.writeInt(port);
                            }
                            break;
                        }
                    }
                    break;
                case UpdateMetaDataSize:
                    journalDos.writeInt(mdlsWrapper.getMetaData().getName().getBytes().length);
                    journalDos.write(mdlsWrapper.getMetaData().getName().getBytes());
                    journalDos.writeInt(mdlsWrapper.getMetaData().getSize());
                    break;
            }

            journalDos.flush();
            journalFos.getChannel().force(true);

            ++journalSize;
            if (journalSize >= MAX_SIZE) {
                saveState();
                journalSize = 0;
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            nameNode.rLock.unlock();
        }
    }

    public synchronized void loadJournal() throws IOException {
        File stateFile = new File(stateFilename);
        if (stateFile.exists() && stateFile.length() > 0) {
            FileInputStream stateFis = new FileInputStream(stateFile);
            DataInputStream stateDis = new DataInputStream(new BufferedInputStream(stateFis));
            loadState(stateDis);
            stateDis.close();
        }

        File journalFile = new File(journalFilename);
        if (journalFile.exists() && journalFile.length() > 0) {
            FileInputStream journalFis = new FileInputStream(journalFile);
            DataInputStream journalDis = new DataInputStream(new BufferedInputStream(journalFis));

            while (journalDis.available() > 0) {
                switch (JournalEntryType.getById(journalDis.readInt())) {
                    case CreateFile: {
                        int nameLength = journalDis.readInt();
                        String name = new String(journalDis.readNBytes(nameLength));
                        int leaseIdLength = journalDis.readInt();
                        String leaseId = new String(journalDis.readNBytes(leaseIdLength));
                        long validUntil = journalDis.readLong();
                        MetaDataLockStatusWrapper mdlsWrapper = nameNode.new MetaDataLockStatusWrapper();
                        mdlsWrapper.setMetaData(new MWFileMetaData(name));
                        mdlsWrapper.setLockStatus(nameNode.new LockStatus(leaseId, validUntil));
                        nameNode.files.put(name, mdlsWrapper);
                        break;
                    }
                    case DeleteFile: {
                        int nameLength = journalDis.readInt();
                        String name = new String(journalDis.readNBytes(nameLength));
                        nameNode.files.remove(name);
                        break;
                    }
                    case LockFile: {
                        int nameLength = journalDis.readInt();
                        String name = new String(journalDis.readNBytes(nameLength));
                        int leaseIdLength = journalDis.readInt();
                        String leaseId = new String(journalDis.readNBytes(leaseIdLength));
                        long validUntil = journalDis.readLong();
                        MetaDataLockStatusWrapper mdlsWrapper = nameNode.files.get(name);
                        mdlsWrapper.setLockStatus(nameNode.new LockStatus(leaseId, validUntil));
                        break;
                    }
                    case UnlockFile: {
                        int nameLength = journalDis.readInt();
                        String name = new String(journalDis.readNBytes(nameLength));
                        nameNode.files.get(name).getLockStatus().invalidate();
                        break;
                    }
                    case AllocBlock: {
                        int blockIdLength = journalDis.readInt();
                        String blockId = new String(journalDis.readNBytes(blockIdLength));
                        nameNode.allocatedBlockIds.put(blockId, MWNameNode.UNASSIGNED);
                        break;
                    }
                    case UpdateMetaDataBlock: {

                        int fileNameLength = journalDis.readInt();
                        String fileName = new String(journalDis.readNBytes(fileNameLength));

                        MWFileMetaData metaData = nameNode.files.get(fileName).getMetaData();

                        int blockIdLength = journalDis.readInt();
                        String blockId = new String(journalDis.readNBytes(blockIdLength));
                        int hostsSize = journalDis.readInt();
                        for (int i = 0; i < hostsSize; ++i) {
                            int hostLength = journalDis.readInt();
                            String host = new String(journalDis.readNBytes(hostLength));
                            int port = journalDis.readInt();

                            metaData.appendDataBlock(blockId, host, port);
                        }

                        break;
                    }
                    case UpdateMetaDataSize: {
                        int fileNameLength = journalDis.readInt();
                        String fileName = new String(journalDis.readNBytes(fileNameLength));
                        int fileSize = journalDis.readInt();

                        MWFileMetaData metaData = nameNode.files.get(fileName).getMetaData();
                        metaData.setSize(fileSize);

                        break;
                    }
                    case RefreshLock: {
                        int fileNameLength = journalDis.readInt();
                        String fileName = new String(journalDis.readNBytes(fileNameLength));
                        long validUntil = journalDis.readLong();

                        LockStatus oldLockStatus = nameNode.files.get(fileName).getLockStatus();
                        nameNode.files.get(fileName)
                                .setLockStatus(nameNode.new LockStatus(oldLockStatus.getLeaseId(), validUntil));
                        break;
                    }
                    default:
                        journalDis.close();
                        throw new RuntimeException();
                }
                ++journalSize;
            }
            journalDis.close();
        }

    }

    private void saveState() throws IOException {
        // nameNode.rLock.lock();

        journalDos.close();
        // delete .bak journal file
        File oldJournalfile = new File(journalFilename + ".bak");
        if (oldJournalfile.exists())
            oldJournalfile.delete();
        // rename journal file to .bak and open new Streams for new journal file
        File journalfile = new File(journalFilename);
        if (journalfile.exists()) {
            journalfile.renameTo(oldJournalfile);
        }
        journalFos = new FileOutputStream(journalFilename);
        journalDos = new DataOutputStream(new BufferedOutputStream(journalFos));

        stateDos.close();
        // delete .bak state file
        File oldStatefile = new File(stateFilename + ".bak");
        if (oldStatefile.exists())
            oldStatefile.delete();
        // rename state file to .bak and open new Streams for new state file
        File statefile = new File(stateFilename);
        if (statefile.exists()) {
            statefile.renameTo(oldStatefile);
        }
        stateFos = new FileOutputStream(statefile);
        stateDos = new DataOutputStream(new BufferedOutputStream(stateFos));

        // save nameNode.files
        stateDos.writeInt(nameNode.files.size());
        for (MetaDataLockStatusWrapper mdlsWrapper : nameNode.files.values()) {
            // file name
            stateDos.writeInt(mdlsWrapper.getMetaData().getName().getBytes().length);
            stateDos.write(mdlsWrapper.getMetaData().getName().getBytes());
            // file size
            stateDos.writeInt(mdlsWrapper.getMetaData().getSize());
            // file blocks
            stateDos.writeInt(mdlsWrapper.getMetaData().getDataBlocks().size());
            for (DataBlock block : mdlsWrapper.getMetaData().getDataBlocks()) {
                stateDos.writeInt(block.getId().getBytes().length);
                stateDos.write(block.getId().getBytes());

                List<String> hosts = block.getHosts();
                List<Integer> ports = block.getPorts();
                stateDos.writeInt(hosts.size());
                for (int i = 0; i < block.getHosts().size(); ++i) {
                    String host = hosts.get(i);
                    int port = ports.get(i);

                    stateDos.writeInt(host.length());
                    stateDos.write(host.getBytes());
                    stateDos.writeInt(port);
                }
            }
            // lock owner
            stateDos.writeInt(mdlsWrapper.getLockStatus().getLeaseId().getBytes().length);
            stateDos.write(mdlsWrapper.getLockStatus().getLeaseId().getBytes());
            // lock timestamp
            stateDos.writeLong(mdlsWrapper.getLockStatus().getValidUntil().toEpochMilli());
        }

        // save nameNode.allocatedBlockIds
        stateDos.writeInt(nameNode.allocatedBlockIds.size());
        for (String blockId : nameNode.allocatedBlockIds.keySet()) {
            stateDos.writeInt(blockId.length());
            stateDos.write(blockId.getBytes());
        }

        stateDos.flush();
        stateFos.getChannel().force(true);

        // nameNode.rLock.unlock();
    }

    private void loadState(DataInputStream stateDis) throws IOException {
        int fileCount = stateDis.readInt();

        for (int i = 0; i < fileCount; ++i) {
            MetaDataLockStatusWrapper file = nameNode.new MetaDataLockStatusWrapper();
            // file name
            int fileNameLength = stateDis.readInt();
            String fileName = new String(stateDis.readNBytes(fileNameLength));
            // file size
            int fileSize = stateDis.readInt();
            // file blocks

            MWFileMetaData metaData = new MWFileMetaData(fileName);
            metaData.increaseSize(fileSize);

            int numBlocks = stateDis.readInt();
            for (int j = 0; j < numBlocks; ++j) {
                int idLength = stateDis.readInt();
                String id = new String(stateDis.readNBytes(idLength));

                int hostsSize = stateDis.readInt();
                for (int k = 0; k < hostsSize; ++k) {
                    int hostLength = stateDis.readInt();
                    String host = new String(stateDis.readNBytes(hostLength));
                    int port = stateDis.readInt();

                    metaData.appendDataBlock(id, host, port);
                }

            }
            // lock owner
            int lockLeaseIdLength = stateDis.readInt();
            String lockLeaseId = new String(stateDis.readNBytes(lockLeaseIdLength));
            // lock timestamp
            long validUntil = stateDis.readLong();

            file.setMetaData(metaData);
            file.setLockStatus(nameNode.new LockStatus(lockLeaseId, validUntil));

            nameNode.files.put(fileName, file);
        }

        int blockCount = stateDis.readInt();
        for (int i = 0; i < blockCount; ++i) {
            int blockIdLength = stateDis.readInt();
            String blockId = new String(stateDis.readNBytes(blockIdLength));

            nameNode.allocatedBlockIds.put(blockId, MWNameNode.UNASSIGNED);
        }
    }
}
