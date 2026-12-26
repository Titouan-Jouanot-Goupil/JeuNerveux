package com.example.app.debug;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Keeps the last console lines (System.out) for the debug panel's Log tab; the console still gets everything. */
public final class LogCapture {

    private static final int MAX = 400;
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();
    private static boolean installed;

    private LogCapture() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        PrintStream original = System.out;
        OutputStream tee = new OutputStream() {
            private final ByteArrayOutputStream line = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) {
                original.write(b);
                if (b == '\n') {
                    add(new String(line.toByteArray(), StandardCharsets.UTF_8).replace("\r", ""));
                    line.reset();
                } else {
                    line.write(b);
                }
            }

            @Override
            public synchronized void flush() {
                if (line.size() == 0) {        // whole lines: a formatted one is written in many parts on Android
                    original.flush();
                }
            }
        };
        try {
            System.setOut(new PrintStream(tee, true, "UTF-8"));
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);      // every Java has it
        }
    }

    public static synchronized void add(String s) {
        LINES.addLast(s);
        while (LINES.size() > MAX) {
            LINES.removeFirst();
        }
    }

    /** The last n lines, oldest first. */
    public static synchronized List<String> last(int n) {
        List<String> all = new ArrayList<>(LINES);
        return all.subList(Math.max(0, all.size() - n), all.size());
    }
}
