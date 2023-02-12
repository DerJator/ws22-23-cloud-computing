package mw.zookeeper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.LinkedList;

public class MWZooKeeperTreeTester {

    private static MWZooKeeperTree tree = new MWZooKeeperTree();

    public static boolean processCommand(String[] args) {
        switch (args[0]) {
            case "add": {
                MWZooKeeperTreeNode node;
                if (args.length == 3)
                    node = tree.add(args[1], Boolean.parseBoolean(args[2]));
                else
                    node = tree.add(args[1]);
                System.out.println(node);
                break;
            }
            case "addu": {
                MWZooKeeperTreeNode node;
                node = tree.add(args[1], true);
                System.out.println(node);
                break;
            }
            case "remove": {
                boolean removed;
                if (args.length == 3)
                    removed = tree.remove(args[1], Boolean.parseBoolean(args[2]));
                else
                    removed = tree.remove(args[1]);
                System.out.println(removed);
                break;
            }
            case "removeu": {
                boolean removed;
                removed = tree.remove(args[1], true);
                System.out.println(removed);
                break;
            }
            case "get": {
                MWZooKeeperTreeNode node = tree.get(args[1]);
                System.out.println(node);
                break;
            }
            case "getu": {
                MWZooKeeperTreeNode node = tree.get(args[1], true);
                System.out.println(node);
                break;
            }
            case "set": {
                // MWZooKeeperTreeNode node;
                // if (args.length == 3)
                // node = tree.set(args[1], Boolean.parseBoolean(args[2]));
                // else
                // node = tree.set(args[1]);
                // System.out.println(node);
                break;
            }
            case "setu": {

            }
            case "dump": {
                try {
                    if (args.length < 2)
                        tree.dump("dump.dot");
                    else
                        tree.dump(args[1]);
                } catch (IOException e) {
                    e.printStackTrace();
                }
                break;
            }
            case "q":
            case "quit":
            case "exit":
                return false;
            default:
        }
        return true;
    }

    public static void main(String[] args) {
        BufferedReader commandLine = new BufferedReader(new InputStreamReader(System.in));

        while (true) {
            System.out.print("[ZKTree]> ");
            System.out.flush();
            String command;
            try {
                command = commandLine.readLine();
            } catch (IOException ioe) {
                break;
            }
            if (command == null)
                break;
            if (command.isEmpty())
                continue;

            String[] cmdArgs = splitUnescapeArgs(command);
            if (cmdArgs.length == 0)
                continue;
            cmdArgs[0] = cmdArgs[0].toLowerCase();

            boolean loop = processCommand(cmdArgs);
            if (!loop)
                break;
        }

        try {
            commandLine.close();
        } catch (IOException ioe) {
        }
    }

    private static String[] splitUnescapeArgs(String x) {
        boolean quoted = false;
        boolean escaping = false;
        LinkedList<String> result = new LinkedList<>();
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < x.length(); i++) {
            Character c = x.charAt(i);

            if (escaping) {
                escaping = false;
                sb.append(c);
                continue;
            }

            if (c == '\\') {
                escaping = true;
                continue;
            }
            if (c == '"') {
                quoted = !quoted;
                continue;
            }
            if (Character.isWhitespace(c) && !quoted) {
                if (sb.length() == 0)
                    continue;

                result.add(sb.toString());
                sb = new StringBuilder();
                continue;
            }
            sb.append(c);
        }
        if (sb.length() > 0)
            result.add(sb.toString());
        return result.toArray(new String[0]);
    }
}
