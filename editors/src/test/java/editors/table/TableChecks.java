package editors.table;

import editors.EditorChecks;
import editors.common.EditorConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static editors.EditorChecks.check;

/** The table without its window: what a column takes, what a save changes in the file, and its command line. */
public final class TableChecks {

    private TableChecks() {
    }

    public static void run() throws Exception {
        Path dir = EditorChecks.folder("table"), csv = dir.resolve("t.csv");
        String text = "# The beasts\r\nid,kind,wild,boss\r\nfox,swift,true,\r\n\r\n# Strong ones\r\nbear,slow,,fox\r\n";
        Files.writeString(csv, text);
        Files.writeString(dir.resolve("t.properties"), "file = t.csv\ncolumn.kind = choice swift slow\nrequired = kind\ncolumn.wild = bool\ncolumn.boss = ref\n");
        EditorConfig config = EditorConfig.load(dir.resolve("t.properties"));
        Table t = Table.read(config);
        check("a column's choices, an empty one where it is allowed", t.columns.get(1).choices().equals(List.of("swift", "slow"))
                && t.columns.get(2).choices().equals(List.of("", "true", "false")) && t.columns.get(3).choices().isEmpty());
        t.set(t.row("fox"), 0, "red_fox");
        check("a name others point at is not changed alone", t.problems().equals(List.of("bear, boss: no row has the key fox")));
        t.set(t.row("bear"), 3, "red_fox");
        t.save();
        check("a save changes the rows edited, nothing else", Files.readString(csv).equals(text.replace("fox", "red_fox")));
        check("the command line: a wrong value saves nothing", TableCommands.run(config, List.of("--set", "bear", "kind=quick", "wild=true"), k -> false) == 1
                && !Files.readString(csv).contains("slow,true"));
        check("the command line: a right one is saved", TableCommands.run(config, List.of("--set", "bear", "wild=true"), k -> false) == 0
                && Files.readString(csv).contains("bear,slow,true,red_fox") && TableCommands.run(config, List.of("--check"), k -> false) == 0);
    }
}
