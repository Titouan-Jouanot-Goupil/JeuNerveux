package editors.creature;

import editors.EditorChecks;
import editors.common.EditorConfig;
import editors.pixel.Drawing;
import editors.pixel.Pixels;
import editors.pixel.Pixels.Brush;
import editors.pixel.Sheet;
import editors.table.Table;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static editors.EditorChecks.check;

/** The paintings of a table's rows: a row renamed or deleted on the table's page takes its painting along, at the save only. */
public final class PaintingsChecks {

    private static final int RED = 0xFFC02020, BLUE = 0xFF2040C0;
    private static final String NAME = "id";

    private PaintingsChecks() {
    }

    private static Drawing drawing(int argb) {
        return new Drawing(4, 4, List.of(new Drawing.Strip("walk", 7, List.of(Pixels.empty(4, 4).rect(0, 0, 3, 3, true, Brush.of(argb))))));
    }

    public static void run() throws IOException {
        Path dir = EditorChecks.folder("paintings"), painted = dir.resolve("painted");
        Files.writeString(dir.resolve("t.csv"), "id,size\nfox,1\nwolf,1\nbear,1\n");
        Files.writeString(dir.resolve("t.properties"), "file = t.csv\ncolumn.size = number 0..9\n");
        Table t = Table.read(EditorConfig.load(dir.resolve("t.properties")));
        Paintings p = new Paintings(painted, Map.of("walk", 7.0));
        p.read(t);
        Table.Row fox = t.row("fox"), wolf = t.row("wolf"), bear = t.row("bear");
        p.write(fox, drawing(RED), Map.of());
        p.write(wolf, drawing(BLUE), Map.of());
        int id = t.column(NAME);
        t.set(fox, id, "wolf");
        t.set(wolf, id, "fox");
        check("two rows change names: before the save nothing moves on disk", p.of(fox).drawing().equals(drawing(RED)) && Sheet.exists(painted, "fox"));
        p.follow(t);
        check("saved, each has its own painting still", p.of(fox).drawing().equals(drawing(RED)) && p.of(wolf).drawing().equals(drawing(BLUE))
                && p.key(fox).equals("wolf"));
        t.set(fox, id, "red_fox");
        p.follow(t);
        check("a row renamed leaves nothing under its old name", p.has(fox) && Sheet.exists(painted, "red_fox") && !Sheet.exists(painted, "wolf"));
        t.delete(wolf);
        t.set(bear, id, "fox");
        Table.Row fresh = t.duplicate(bear);
        check("a row deleted keeps its painting until the save, and no other row wears it", Sheet.exists(painted, "fox") && !p.has(bear) && !p.has(fresh));
        p.follow(t);
        check("then it is gone", !Sheet.exists(painted, "fox") && !p.has(bear));
        p.write(bear, drawing(BLUE), Map.of("hop", "false"));
        p.write(bear, new Drawing(4, 4, List.of(new Drawing.Strip("walk", 7, List.of()))), Map.of());
        check("a painting wiped clean is taken away", !p.has(bear));
        options();
    }

    private static void options() {
        int[] told = {0};
        Options o = new Options(List.of("hop true A hop", "stride 0 How far a walk goes"), () -> told[0]++, s -> { });
        check("a painting without options has the usual ones", o.values().equals(Map.of("hop", "true", "stride", "0.0")));
        Map<String, String> own = Map.of("hop", "false", "stride", "0.822");
        o.show(own);
        check("a painting shows its own options, ticks and numbers, and nothing is to save", o.values().equals(own) && !o.changed() && told[0] == 0);
        o.show(Map.of());
        o.take(own);
        check("the project's drawing taken over brings its options, to save", o.values().equals(own) && o.changed());
        o.saved();
        check("saved, they are not to save again", !o.changed());
    }
}
