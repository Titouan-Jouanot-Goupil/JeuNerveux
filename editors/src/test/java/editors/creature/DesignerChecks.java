package editors.creature;

import editors.EditorChecks;
import editors.common.Ask;
import editors.common.EditorConfig;
import editors.pixel.CanvasChecks;
import editors.pixel.Drawing;
import editors.pixel.Painter;
import editors.pixel.PictureList;
import editors.pixel.PixelCanvas;
import editors.pixel.Pixels;
import editors.pixel.Pixels.Brush;
import editors.pixel.Sheet;
import editors.table.Table;
import editors.table.TableCommands;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static editors.EditorChecks.check;
import static editors.EditorChecks.field;

/** The creature designer's window, built but not shown: nothing painted is lost without a word. */
public final class DesignerChecks {

    private static final int RED = 0xFFC02020, BLUE = 0xFF2040C0;

    private final Path dir = EditorChecks.folder("designer"), painted = dir.resolve("painted"), csv = dir.resolve("t.csv");
    private final List<String> asked = new ArrayList<>();
    private int answer = JOptionPane.CANCEL_OPTION;
    private CreatureDesigner window;

    private DesignerChecks(String rows) throws IOException {
        Files.writeString(csv, "id,size\n" + rows);
        Files.writeString(dir.resolve("d.properties"), "file = t.csv\ncolumn.size = number 0..9\nrequired = size\npainted = painted\nsquares = 16\n"
                + "squares.column = size\nstrip.1 = walk 7 Walk\noption.1 = hop true A hop\noption.2 = stride 0 Way of a round\nsteps = walk:stride\nlooks.command = none\n");
        Ask.answeredBy(q -> {
            asked.add(q);
            return answer;
        });
        open();
    }

    private void open() throws IOException {
        window = new CreatureDesigner(EditorConfig.load(dir.resolve("d.properties")));
        window.open("");
    }

    public static void run() throws Exception {
        String three = "fox,1\nwolf,1\nbear,1\n";
        new DesignerChecks(three).heldPart();
        new DesignerChecks(three).capitals();
        new DesignerChecks(three).names();
        new DesignerChecks(three).changedOutside();
        new DesignerChecks(three).today();
        new DesignerChecks(three).lateFollower();
        new DesignerChecks(three).commandLine();
        new DesignerChecks(three).feet();
        new DesignerChecks(three).marksUndone();
        new DesignerChecks(three).wrongNumber();
        new DesignerChecks(three).pointOrComma();
        DesignerChecks none = new DesignerChecks("");
        check("a table without a row opens with one to fill in", none.table().rows.size() == 1 && !none.window.save());
        Ask.answeredBy(null);
    }

    private PaintingPage page() {
        return field(window, "painting");
    }

    private Painter desk() {
        return field(page(), "painter");
    }

    private Table table() {
        return field(window, "table");
    }

    private void paint(String key, int argb) {
        page().choose(table().row(key));
        desk().canvas().finish(desk().canvas().picture().rect(2, 2, 5, 5, true, Brush.of(argb)));
    }

    private void rename(String from, String to) {
        Table.Row r = table().row(from);
        table().set(r, table().keyColumn(), to);
    }

    private String status() {
        JLabel status = field(window, "status");
        return status.getText();
    }

    private void heldPart() {
        paint("fox", RED);
        window.save();
        desk().canvas().lay(Pixels.empty(4, 4).rect(0, 0, 3, 3, true, Brush.of(BLUE)));
        check("closed with a part still held, the window asks", !window.mayClose() && asked.size() == 1);
        desk().canvas().select(new Rectangle(2, 2, 4, 4));
        window.save();
        desk().canvas().lay(Pixels.empty(2, 2).rect(0, 0, 1, 1, true, Brush.of(BLUE)));
        asked.clear();
        window.revert();
        check("and so does Revert", asked.size() == 1 && desk().dirty());
    }

    private void capitals() throws IOException {
        paint("wolf", RED);
        window.save();
        rename("wolf", "Wolf");
        boolean saved = window.save();
        try (var files = Files.list(painted)) {
            check("a creature renamed by a capital keeps its painting", saved
                    && files.map(f -> f.getFileName().toString()).sorted().toList().equals(List.of("Wolf.png", "Wolf.properties")));
        }
    }

    private void names() throws IOException {
        String before = Files.readString(csv);
        rename("bear", "bear?");
        check("a name no file can have is not saved, and it is said", !window.save() && status().contains("bear?") && Files.readString(csv).equals(before));
        rename("bear?", "FOX");
        check("nor two names that differ by capitals only", !window.save() && status().contains("capitals"));
        Files.writeString(csv, before + "owl?,1\n");
        open();
        check("a table that has one already opens", table().rows.size() == 4);
    }

    private void changedOutside() throws IOException {
        paint("fox", RED);
        window.save();
        paint("fox", BLUE);
        Drawing other = new Drawing(16, 16, List.of(new Drawing.Strip("walk", 7, List.of(Pixels.empty(16, 16).rect(0, 0, 9, 9, true, Brush.of(BLUE))))));
        Sheet.write(dir.resolve("other"), "fox", other, Map.of(), "Another program's");
        Files.copy(dir.resolve("other/fox.png"), painted.resolve("fox.png"), StandardCopyOption.REPLACE_EXISTING);
        PictureList list = field(page(), "list");
        list.redraw(null);
        list.setSize(230, 600);
        layOut(list);
        list.paint(new BufferedImage(230, 600, BufferedImage.TYPE_INT_RGB).createGraphics());       // the list reads what it shows
        answer = JOptionPane.NO_OPTION;
        check("a painting another program changed meanwhile is asked about", !window.save() && asked.size() == 1);
    }

    /** A window that is not shown does not lay its parts out. */
    private static void layOut(Container c) {
        c.doLayout();
        for (Component inside : c.getComponents()) {
            if (inside instanceof Container more) {
                layOut(more);
            }
        }
    }

    private void marksUndone() {
        paint("fox", RED);
        CanvasChecks.button(desk(), "Copy frame").doClick();
        Options options = field(page(), "options");
        options.put("stride", 0.8);
        desk().open("walk", 0);
        FeetPage feet = field(page(), "feet");
        feet.take(1);
        CanvasChecks.press(desk().canvas(), new Point(10, 14), true);
        CanvasChecks.press(desk().canvas(), new Point(8, 14), true);
        boolean set = !options.values().get("stride").equals("0.8");
        desk().undo();
        desk().undo();
        check("marks undone, the way of a round is the one it had before them", set && options.values().get("stride").equals("0.8"));
    }

    /** Written by hand: the drawing on the desk must be that of the creature named above it. */
    private void wrongNumber() throws IOException {
        paint("wolf", RED);
        window.save();
        paint("fox", BLUE);
        window.save();
        Path text = painted.resolve("wolf.properties");
        Files.writeString(text, Files.readString(text).replaceAll("stride = .*", "stride = much"));
        page().choose(table().row("wolf"));
        Options options = field(page(), "options");
        check("a number that is none is said, and the creature opened is the one shown", desk().drawing().colours().contains(RED)
                && options.values().get("stride").equals("0.0") && status().contains("much"));
    }

    private void pointOrComma() {
        paint("fox", RED);
        Options options = field(page(), "options");
        List<String> read = new ArrayList<>();
        for (String typed : List.of("0.85", "0,65")) {
            JSpinner stride = spinner(options);
            ((JSpinner.DefaultEditor) stride.getEditor()).getTextField().setText(typed);
            page().putDown();
            read.add(options.values().get("stride"));
        }
        check("a number is typed with a point or a comma, whatever the computer's language", read.equals(List.of("0.85", "0.65")));
    }

    private static JSpinner spinner(Container in) {
        for (Component c : in.getComponents()) {
            JSpinner found = c instanceof JSpinner s ? s : c instanceof Container inside ? spinner(inside) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private void today() throws IOException {
        paint("fox", RED);
        window.save();
        Drawing game = new Drawing(16, 16, List.of(new Drawing.Strip("walk", 7, List.of(Pixels.empty(16, 16).rect(0, 0, 9, 9, true, Brush.of(BLUE))))));
        Path looks = field(field(page(), "looks"), "folder");
        Sheet.write(looks, "fox", game, Map.of("hop", "false"), "The game's");
        answer = JOptionPane.OK_OPTION;
        page().startFromToday();
        Options options = field(page(), "options");
        boolean taken = options.values().get("hop").equals("false") && desk().drawing().colours().contains(BLUE);
        desk().undo();
        boolean back = options.values().get("hop").equals("true") && !page().dirty();
        desk().redo();
        check("the game's look taken over brings its options; undone, both are back; redone, both again", taken && back
                && options.values().get("hop").equals("false"));
    }

    /** The table is saved, the painting cannot follow: it is still to save. */
    private void lateFollower() throws IOException {
        paint("fox", RED);
        window.save();
        rename("fox", "red_fox");
        Path wall = Files.createDirectories(painted.resolve("red_fox.png/in the way"));
        check("a painting that could not take its new name is still to save", !window.save() && !window.mayClose() && asked.size() == 1);
        Files.delete(wall);
        Files.delete(wall.getParent());
        check("and follows at the next save", window.save() && window.mayClose() && Sheet.exists(painted, "red_fox") && !Sheet.exists(painted, "fox"));
    }

    /** Four frames of a square that slides under a creature that goes 2 squares a frame. */
    private void feet() throws IOException {
        paint("fox", RED);
        for (int i = 0; i < 3; i++) {
            CanvasChecks.button(desk(), "Copy frame").doClick();
        }
        FeetPage feet = field(page(), "feet");
        Options options = field(page(), "options");
        desk().open("walk", 0);
        feet.take(2);
        PixelCanvas canvas = desk().canvas();
        for (int x : new int[]{10, 8, 6}) {
            CanvasChecks.press(canvas, new Point(x, 14), true);
        }
        Drawing marked = desk().drawing();
        check("clicks mark a foot frame after frame, paint nothing, and set the way of a round", desk().frame() == 3 && options.values().get("stride").equals("0.5")
                && marked.strip("walk").marks().stream().map(Map::size).toList().equals(List.of(1, 1, 1, 0))
                && marked.strip("walk").frames().stream().distinct().count() == 1);
        BufferedImage seen = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        canvas.setSize(400, 400);
        canvas.fit();
        canvas.paint(seen.createGraphics());
        check("a ring shows where the foot should be next", colours(seen).contains(0xFF40D8FF));
        desk().open("walk", 2);
        CanvasChecks.press(canvas, new Point(1, 1), false);
        boolean taken = desk().drawing().strip("walk").marks().get(2).isEmpty();
        desk().undo();
        check("the right button takes a mark away, undo brings it back", taken && desk().drawing().equals(marked));
        canvas.use(PixelCanvas.Tool.PENCIL);
        CanvasChecks.press(canvas, new Point(1, 1), true);
        check("with a tool in hand again, clicks paint", desk().drawing().strip("walk").marks().equals(marked.strip("walk").marks())
                && !desk().canvas().picture().equals(marked.strip("walk").frames().get(2)));
        boolean saved = window.save();
        Drawing.Spot back = Sheet.read(painted, "fox", Map.of("walk", 7.0)).drawing().strip("walk").marks().get(1).get(2);
        check("marks and way are saved, and read again", saved && Math.abs(back.x() - 8.5 / 16) < 1e-3 && Math.abs(back.y() - 14.5 / 16) < 1e-3
                && Files.readString(painted.resolve("fox.properties")).contains("stride = 0.5"));
    }

    private static List<Integer> colours(BufferedImage image) {
        return Pixels.of(image).colours();
    }

    private void commandLine() throws Exception {
        paint("fox", RED);
        window.save();
        EditorConfig config = EditorConfig.load(dir.resolve("d.properties"));
        check("the command line renames no painted creature", TableCommands.run(config, List.of("--set", "fox", "id=red_fox"), k -> Sheet.exists(painted, k)) == 1
                && Files.readString(csv).contains("fox,1") && !Files.readString(csv).contains("red_fox"));
    }
}
