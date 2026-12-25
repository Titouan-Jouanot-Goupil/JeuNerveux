package com.example.app.debug;

import com.example.app.utils.FileUtils;
import com.example.app.utils.GameVersion;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** An error that stopped the game, kept in a text file: <user home>/.myapp/theDarkCultsHope/crashes/crash-<date>.txt. */
public final class CrashFile {

    private static final int LOG_LINES = 60;

    private CrashFile() {
    }

    /** Writes the error with the version, the system and the last console lines; null if even that fails. */
    public static Path write(Throwable error) {
        error.printStackTrace();
        try {
            LocalDateTime now = LocalDateTime.now();
            StringWriter text = new StringWriter();
            PrintWriter out = new PrintWriter(text);
            out.println(GameVersion.NAME + " " + GameVersion.get() + ", " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            out.println(System.getProperty("os.name") + " " + System.getProperty("os.version") + ", Java "
                    + System.getProperty("java.version"));
            out.println();
            error.printStackTrace(out);
            out.println();
            out.println("Last lines of the console:");
            LogCapture.last(LOG_LINES).forEach(out::println);
            Path file = FileUtils.getUserGameDir("crashes").resolve("crash-"
                    + now.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt");
            Files.writeString(file, text.toString());
            System.out.println("[CRASH] details in " + file);
            return file;
        } catch (Exception e) {
            System.err.println("Could not write the crash file: " + e);
            return null;
        }
    }
}
