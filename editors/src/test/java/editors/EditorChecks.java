package editors;

import editors.common.OpenFiles;
import editors.creature.DesignerChecks;
import editors.creature.PaintingsChecks;
import editors.creature.StridesChecks;
import editors.pixel.CanvasChecks;
import editors.settings.SettingsChecks;
import editors.table.TableChecks;
import editors.tile.PainterChecks;
import editors.tile.TileChecks;
import editors.tilemap.TileSetChecks;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/** The editors' tests, in a folder of their own (gradlew :editors:editorTests). */
public final class EditorChecks {

    private static int failed;
    /** All that the tests write; gone when they end. */
    private static Path root;

    private EditorChecks() {
    }

    public static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok    " : "  FAIL  ") + what);
        failed += ok ? 0 : 1;
    }

    /** An empty folder for a test. */
    public static Path folder(String name) throws IOException {
        return Files.createTempDirectory(root, name);
    }

    /** A field of a window's own, for its test. */
    @SuppressWarnings("unchecked")
    public static <T> T field(Object of, String name) {
        try {
            Field f = of.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return (T) f.get(of);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("no field " + name, e);
        }
    }

    /** The windows are built and driven, never shown; a computer without a screen cannot even build them. */
    private static void windows() throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("  --    no screen: the windows' checks are left out");
            return;
        }
        System.setProperty("editors.offscreen", "true");
        PainterChecks.run();
        DesignerChecks.run();
    }

    /** Ends the program whatever happens: a window's clock would keep it waiting after an error. */
    public static void main(String[] args) throws IOException {
        root = Files.createTempDirectory("editorChecks");
        try {
            openFiles();
            SettingsChecks.run();
            PixelChecks.run();
            CanvasChecks.run();
            TileChecks.run();
            TableChecks.run();
            PaintingsChecks.run();
            StridesChecks.run();
            TileSetChecks.run();
            windows();
        } catch (Throwable e) {
            e.printStackTrace(System.out);
            check("the tests run to their end", false);
        }
        try (Stream<Path> all = Files.walk(root)) {
            all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
        System.out.println(failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void openFiles() throws IOException {
        Path f = folder("files").resolve("a.properties");
        Files.writeString(f, "k=1\n");
        OpenFiles.read(f, Files::readString);
        check("a file nobody touched may be written", !OpenFiles.changedOutside(f) && OpenFiles.mayWrite(null, f));
        OpenFiles.write(f, "k=2\n".getBytes());
        check("the editor's own save is not a change from outside", !OpenFiles.changedOutside(f));
        Files.writeString(f, "k=33\n");
        check("another program's change is seen", OpenFiles.changedOutside(f));
        boolean refused = false;
        try {
            OpenFiles.read(f, p -> {
                throw new IOException("not text");
            });
        } catch (IOException e) {
            refused = true;
        }
        check("a file that could not be read again is still asked about", refused && OpenFiles.changedOutside(f));
        OpenFiles.read(f, Files::readString);
        check("read again, it is known", !OpenFiles.changedOutside(f));
        Files.delete(f);
        check("removed by another program", OpenFiles.changedOutside(f));
        check("no temporary file is left", !Files.exists(f.resolveSibling("a.properties.tmp")));
        check("a file never opened here is not asked about", !OpenFiles.changedOutside(Path.of("other.txt")));
    }
}
