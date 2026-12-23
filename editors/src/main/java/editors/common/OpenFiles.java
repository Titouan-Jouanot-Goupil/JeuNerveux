package editors.common;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

/**
 * The files the editors opened: written in one step, through a temporary file, and never over what another program (a text
 * editor, git, the game's Tune tab) wrote since without asking.
 */
public final class OpenFiles {

    /** Size and time of each file when it was last read or written here. */
    private static final Map<Path, String> KNOWN = new HashMap<>();

    private OpenFiles() {
    }

    /** Reads a file into what an editor shows. */
    public interface Reader<T> {
        T read(Path file) throws IOException;
    }

    /** Opens a file. When it cannot be read the editor keeps what it had, so what it knew of the file stays too. */
    public static <T> T read(Path file, Reader<T> reader) throws IOException {
        String now = stamp(file);           // before the reading: a change made meanwhile is seen later
        T content = reader.read(file);
        KNOWN.put(key(file), now);
        return content;
    }

    /** The file is opened as it is now, or as missing: what another program does to it from here on is seen. Before reading it. */
    public static void opens(Path file) {
        KNOWN.put(key(file), stamp(file));
    }

    /** What the file holds could not be shown: nothing replaces it without asking. */
    public static void notRead(Path file) {
        KNOWN.put(key(file), "not read");
    }

    /** The editor takes the file away itself. */
    public static void delete(Path file) throws IOException {
        Files.deleteIfExists(file);
        KNOWN.put(key(file), stamp(file));
    }

    /** Another program changed or removed the file since it was opened or saved here. */
    public static boolean changedOutside(Path file) {
        String known = KNOWN.get(key(file));
        return known != null && !known.equals(stamp(file));
    }

    /** True when the file may be written: nobody else changed it, or the user replaces it all the same. */
    public static boolean mayWrite(Component parent, Path file) {
        return !changedOutside(file) || Ask.allSame(parent, file.getFileName() + (KNOWN.get(key(file)).equals("not read")
                        ? " could not be read: what it holds is not what you see.\nReplace it with yours?"
                        : " was changed by another program since it was opened.\nReplace it with yours? Its changes would be lost."),
                "Changed outside the editor");
    }

    public static void write(Path file, byte[] content) throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.write(tmp, content);
            replace(tmp, file);
        } finally {
            Files.deleteIfExists(tmp);
        }
        KNOWN.put(key(file), stamp(file));
    }

    /** Puts the new file in place, tried again for a moment when another program (the running game, an antivirus) holds the old one. */
    private static void replace(Path tmp, Path file) throws IOException {
        for (int tries = 5; ; tries--) {
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (FileSystemException e) {
                if (tries == 1) {
                    throw e;
                }
                LockSupport.parkNanos(30_000_000);
            }
        }
    }

    private static Path key(Path file) {
        return file.toAbsolutePath().normalize();
    }

    private static String stamp(Path file) {
        try {
            return Files.size(file) + " " + Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return "none";
        }
    }
}
