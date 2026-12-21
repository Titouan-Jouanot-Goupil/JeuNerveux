package com.example.app.utils;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Files the player cannot lose (saves, records, achievements, keys, the world's index): written beside, flushed to the
 * disk, then put in place in one step. The file is always whole, the old one or the new one, even after a power cut.
 */
public final class SafeFile {

    /** The copy of the file before, kept beside it. */
    public static final String BACKUP = ".bak";
    /** The new file while it is written. */
    public static final String NEW = ".tmp";

    /** Tries and wait between them when another program (antivirus, backup) holds the file. */
    private static final int TRIES = 5;
    private static final long WAIT_MS = 30;

    /** Writes a file's content. */
    public interface Body {
        void write(OutputStream out) throws IOException;
    }

    private SafeFile() {
    }

    /** Replaces a file with this content; `backup` keeps the one it replaces as {@link #BACKUP}. */
    public static void write(Path file, boolean backup, Body body) throws IOException {
        Path next = beside(file, NEW);
        try (FileOutputStream out = new FileOutputStream(next.toFile()); OutputStream buffer = new BufferedOutputStream(out)) {
            body.write(buffer);
            buffer.flush();
            out.getFD().sync();
        }
        if (backup && Files.exists(file)) {
            try {
                Files.copy(file, beside(file, BACKUP), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                System.err.println("No backup of " + file.getFileName() + ": " + e);     // the save itself still goes on
            }
        }
        replace(next, file);
    }

    /** The keys of a file written by {@link #write}, or of its backup if it is damaged or gone; empty when there is neither. */
    public static Properties properties(Path file) {
        for (Path p : new Path[]{file, beside(file, BACKUP)}) {
            try {
                if (Files.exists(p)) {
                    return read(p);
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("Could not read " + p.getFileName() + ": " + e);
            }
        }
        return new Properties();
    }

    /** The keys of a file; an IOException if it is empty, full of zeros or cut in a line (a power cut while it was written). */
    public static Properties read(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        if (text.isBlank() || text.indexOf('\0') >= 0 || !text.endsWith("\n")) {
            throw new IOException(file.getFileName() + " is damaged (" + bytes.length + " bytes)");
        }
        Properties keys = new Properties();
        keys.load(new StringReader(text));
        return keys;
    }

    /** The file named like this one plus an ending, in the same folder. */
    public static Path beside(Path file, String ending) {
        return file.resolveSibling(file.getFileName() + ending);
    }

    private static void replace(Path next, Path file) throws IOException {
        for (int i = 1; ; i++) {
            try {
                Files.move(next, file, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (FileSystemException e) {
                if (i == TRIES) {
                    throw e;
                }
                try {
                    Thread.sleep(WAIT_MS);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
