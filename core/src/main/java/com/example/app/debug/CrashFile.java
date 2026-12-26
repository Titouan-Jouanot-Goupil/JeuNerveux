package com.example.app.debug;

import com.example.app.utils.FileUtils;
import com.example.app.utils.GameVersion;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

/** An error that stopped the game, kept in a text file: <user home>/.myapp/theDarkCultsHope/crashes/crash-<date>.txt. */
public final class CrashFile {

    private static final int LOG_LINES = 60;
    private static final String OURS = "com.example.app.";
    private static String last = "";

    private CrashFile() {
    }

    /** The error in one line, with the first place of the game it went through: what a player can show in a picture. */
    public static String inShort(Throwable error) {
        String at = Arrays.stream(error.getStackTrace()).filter(s -> s.getClassName().startsWith(OURS)).findFirst()
                .map(s -> " at " + s.getClassName().substring(s.getClassName().lastIndexOf('.') + 1) + ":" + s.getLineNumber()).orElse("");
        return error.getClass().getSimpleName() + at;
    }

    /** The error written last could not be shown: the next start does it. */
    public static void tellNextTime() {
        try {
            Files.writeString(untold(), last);
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not keep the error for the next start: " + e);
        }
    }

    /** The error that ended the game without a word last time, told once; null when there is none. */
    public static String takeUntold() {
        try {
            Path file = untold();
            if (!Files.exists(file)) {
                return null;
            }
            String text = Files.readString(file);
            Files.delete(file);
            return text.isBlank() ? null : text;
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not read how the game ended last time: " + e);
            return null;
        }
    }

    private static Path untold() throws IOException {
        return FileUtils.getUserGameDir("crashes").resolve("untold.txt");
    }

    /** Writes the error with the version, the system and the last console lines; null if even that fails. */
    public static Path write(Throwable error) {
        error.printStackTrace();
        last = inShort(error);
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
