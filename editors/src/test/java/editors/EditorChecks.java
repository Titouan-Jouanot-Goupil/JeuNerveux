package editors;

import editors.common.OpenFiles;
import editors.creature.PaintingsChecks;
import editors.settings.SettingsChecks;
import editors.table.TableChecks;
import editors.tile.TileChecks;
import editors.tilemap.TileSetChecks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The editors' tests, in a folder of their own (gradlew :editors:editorTests). */
public final class EditorChecks {

    private static int failed;

    private EditorChecks() {
    }

    public static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok    " : "  FAIL  ") + what);
        failed += ok ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        Path f = Files.createTempDirectory("editors").resolve("a.properties");
        Files.writeString(f, "k=1\n");
        OpenFiles.read(f, Files::readString);
        check("a file nobody touched may be written", !OpenFiles.changedOutside(f) && OpenFiles.mayWrite(null, f));
        OpenFiles.write(f, "k=2\n".getBytes());
        check("the editor's own save is not a change from outside", !OpenFiles.changedOutside(f));
        Files.writeString(f, "k=33\n");
        check("another program's change is seen", OpenFiles.changedOutside(f));
        try {
            OpenFiles.read(f, p -> {
                throw new IOException("not text");
            });
        } catch (IOException refused) {
            check("a file that could not be read again is still asked about", OpenFiles.changedOutside(f));
        }
        OpenFiles.read(f, Files::readString);
        check("read again, it is known", !OpenFiles.changedOutside(f));
        Files.delete(f);
        check("removed by another program", OpenFiles.changedOutside(f));
        check("no temporary file is left", !Files.exists(f.resolveSibling("a.properties.tmp")));
        check("a file never opened here is not asked about", !OpenFiles.changedOutside(Path.of("other.txt")));
        SettingsChecks.run();
        PixelChecks.run();
        TileChecks.run();
        TableChecks.run();
        PaintingsChecks.run();
        TileSetChecks.run();
        System.out.println(failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
