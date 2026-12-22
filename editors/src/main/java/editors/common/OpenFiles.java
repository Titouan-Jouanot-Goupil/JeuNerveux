package editors.common;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * The files the editors opened: written in one step, through a temporary file, and never over what another program (a text
 * editor, git, the game's Tune tab) wrote since without asking.
 */
public final class OpenFiles {

    /** Size and time of each file when it was last read or written here. */
    private static final Map<Path, String> KNOWN = new HashMap<>();

    private OpenFiles() {
    }

    /** Call right before reading the file. */
    public static void opened(Path file) {
        KNOWN.put(key(file), stamp(file));
    }

    /** Another program changed or removed the file since it was opened or saved here. */
    public static boolean changedOutside(Path file) {
        String known = KNOWN.get(key(file));
        return known != null && !known.equals(stamp(file));
    }

    /** True when the file may be written: nobody else changed it, or the user replaces it all the same. */
    public static boolean mayWrite(Component parent, Path file) {
        return !changedOutside(file) || JOptionPane.showConfirmDialog(parent, file.getFileName()
                        + " was changed by another program since it was opened.\nReplace it with yours? Its changes would be lost.",
                "Changed outside the editor", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static void write(Path file, byte[] content) throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, content);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        opened(file);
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
