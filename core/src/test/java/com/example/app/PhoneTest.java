package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.screen.App;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The rules stay ready for a phone, whose Java is older. */
final class PhoneTest {

    private static final Set<String> NEW_CALLS = Set.of("getFirst", "getLast", "removeFirst", "removeLast", "addFirst", "addLast", "reversed");
    private static final Set<String> LISTS = Set.of("java/util/List", "java/util/ArrayList", "java/util/LinkedHashSet", "java/util/LinkedHashMap");
    /** Other calls that Android learnt after version 8, found by tools/AndroidCalls in the game's app. */
    private static final Set<String> LATER = Set.of("java/io/InputStream.readAllBytes()[B", "java/lang/String.lines()Ljava/util/stream/Stream;",
            "java/lang/StringBuilder.isEmpty()Z", "java/util/HexFormat.of()Ljava/util/HexFormat;",
            "java/util/regex/Matcher.replaceAll(Ljava/util/function/Function;)Ljava/lang/String;",
            "java/io/ByteArrayOutputStream.toString(Ljava/nio/charset/Charset;)Ljava/lang/String;",
            "java/io/PrintStream.<init>(Ljava/io/OutputStream;ZLjava/nio/charset/Charset;)V");
    /** Kinds of the entries of a class file's table of names */
    private static final int TEXT = 1, LONG = 5, DOUBLE = 6, CLASS = 7, METHOD = 10, INTERFACE_METHOD = 11, NAME_AND_TYPE = 12;

    @Check("neither the rules nor what draws them make a call that Android 8 lacks (getFirst, readAllBytes...)")
    void newCalls() throws Exception {
        Path rules = Path.of(App.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<String> wrong = new ArrayList<>();
        isTrue("the rules' classes were read", read(rules, wrong) > 100);
        Path drawing = rules.resolve("../../../../../gdx/build/classes/java/main").normalize();
        if (Files.isDirectory(drawing)) {       // built with the game, not with the rules alone
            isTrue("the drawing's classes were read", read(drawing, wrong) > 10);
        }
        same("calls", List.of(), wrong);
    }

    /** Adds the calls Android 8 lacks; how many classes there are. */
    private static int read(Path classes, List<String> wrong) throws IOException {
        int read = 0;
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path f : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                read++;
                for (String call : calls(Files.readAllBytes(f))) {
                    String[] c = call.split("[.(]");
                    if (LISTS.contains(c[0]) && NEW_CALLS.contains(c[1]) || LATER.contains(call)) {
                        wrong.add(classes.relativize(f) + " calls " + call);
                    }
                }
            }
        }
        return read;
    }

    /** Every method a class calls, as owner.name(what it takes)what it gives. */
    private static List<String> calls(byte[] file) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(file));
        in.skipBytes(8);
        int size = in.readUnsignedShort();
        String[] texts = new String[size];
        int[][] entries = new int[size][];
        for (int i = 1; i < size; i++) {
            int kind = in.readUnsignedByte();
            switch (kind) {
                case TEXT -> texts[i] = in.readUTF();
                case CLASS -> entries[i] = new int[]{kind, in.readUnsignedShort()};
                case METHOD, INTERFACE_METHOD, NAME_AND_TYPE -> entries[i] = new int[]{kind, in.readUnsignedShort(), in.readUnsignedShort()};
                case LONG, DOUBLE -> {
                    in.skipBytes(8);
                    i++;        // these take two places
                }
                case 8, 16, 19, 20 -> in.skipBytes(2);
                case 15 -> in.skipBytes(3);
                default -> in.skipBytes(4);
            }
        }
        List<String> all = new ArrayList<>();
        for (int[] e : entries) {
            if (e != null && (e[0] == METHOD || e[0] == INTERFACE_METHOD)) {
                int[] named = entries[e[2]];
                all.add(texts[entries[e[1]][1]] + "." + texts[named[1]] + texts[named[2]]);
            }
        }
        return all;
    }
}
