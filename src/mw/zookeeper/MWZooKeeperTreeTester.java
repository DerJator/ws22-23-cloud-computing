package mw.zookeeper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.LinkedList;

public class MWZooKeeperTreeTester {

    private static MWZooKeeperTree tree = new MWZooKeeperTree();

    public static boolean processCommand(String[] args) {
        switch (args[0]) {
            case "a":
            case "add": {
                if (!checkArgsNum(args, 1))
                    break;

                boolean added;
                if (args.length == 3)
                    added = tree.add(args[1], Boolean.parseBoolean(args[2]));
                else
                    added = tree.add(args[1]);
                System.out.println(added);
                break;
            }
            case "au":
            case "addu": {
                if (!checkArgsNum(args, 1))
                    break;

                boolean added;
                added = tree.add(args[1], true);
                System.out.println(added);
                break;
            }
            case "ae":
            case "addEphemeral": {
                if (!checkArgsNum(args, 1))
                    break;

                boolean added;
                added = tree.add(args[1], false, true, "anon");
                System.out.println(added);
                break;
            }
            case "aeu":
            case "addEphemeralu": {
                if (!checkArgsNum(args, 1))
                    break;

                boolean added;
                added = tree.add(args[1], true, true, "anon");
                System.out.println(added);
                break;
            }
            case "r":
            case "remove": {
                if (!checkArgsNum(args, 1))
                    break;

                boolean removed;
                if (args.length == 3)
                    removed = tree.remove(args[1], Boolean.parseBoolean(args[2]));
                else
                    removed = tree.remove(args[1]);
                System.out.println(removed);
                break;
            }
            case "ru":
            case "removeu": {
                if (!checkArgsNum(args, 1))
                    break;

                boolean removed;
                removed = tree.remove(args[1], true);
                System.out.println(removed);
                break;
            }
            case "g":
            case "get": {
                if (!checkArgsNum(args, 1))
                    break;

                MWZooKeeperNode node = tree.get(args[1]);
                System.out.println(node);
                break;
            }
            case "gu":
            case "getu": {
                if (!checkArgsNum(args, 1))
                    break;

                MWZooKeeperNode node = tree.get(args[1], true);
                System.out.println(node);
                break;
            }
            case "s":
            case "set": {
                if (!checkArgsNum(args, 2))
                    break;

                MWZooKeeperNode node;
                node = tree.set(args[1], Long.parseLong(args[2]));
                System.out.println(node);
                break;
            }
            case "su":
            case "setu": {
                if (!checkArgsNum(args, 2))
                    break;

                MWZooKeeperNode node;
                node = tree.set(args[1], Long.parseLong(args[2]), true);
                System.out.println(node);
                break;
            }
            case "d":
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

    private static boolean checkArgsNum(String[] args, int length) {
        if (args.length < length + 1) {
            System.out.println("Too few arguments provided. Need at least: " + length + ". Got: " + (args.length - 1));
            return false;
        } else {
            return true;
        }
    }
}
