package editors.tile;

import editors.EditorChecks;
import editors.common.Ask;
import editors.common.EditorConfig;
import editors.pixel.CanvasChecks;
import editors.pixel.Painter;
import editors.pixel.PictureList;
import editors.pixel.Pixels;
import editors.pixel.Pixels.Brush;
import editors.pixel.Sheet;

import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static editors.EditorChecks.check;
import static editors.EditorChecks.field;

/** The tile painter's window, built but not shown: nothing painted is lost without a word. */
public final class PainterChecks {

    private static final int RED = 0xFFC02020, SIDE = 32;
    private static final String[] GROUNDS = {"grass", "sand", "water"};

    private final Path dir = EditorChecks.folder("tilePainter");
    private final List<String> asked = new ArrayList<>();
    private int answer = JOptionPane.YES_OPTION;
    private TilePainter painter;

    private PainterChecks(int grounds) throws IOException {
        StringBuilder config = new StringBuilder("file = tiles.properties\ndrawn = .\npainted = painted\nedges = edges\nshores = shores\nzones = One|Two\n");
        StringBuilder heights = new StringBuilder();
        for (int i = 0; i < grounds; i++) {
            config.append("tile.").append(i + 1).append(" = ").append(GROUNDS[i]).append(i == 2 ? " liquid " : " ground ").append(GROUNDS[i]).append('\n');
            heights.append("height.").append(GROUNDS[i]).append(" = ").append(20 - 10 * i).append('\n');
        }
        Files.writeString(dir.resolve("tiles.properties"), heights);
        Files.writeString(dir.resolve("a.properties"), config);
        Ask.answeredBy(q -> {
            asked.add(q);
            return answer;
        });
        open();
    }

    private void open() throws IOException {
        painter = new TilePainter(EditorConfig.load(dir.resolve("a.properties")));
        painter.open();
    }

    public static void run() throws IOException {
        new PainterChecks(3).borderKept();
        new PainterChecks(3).onePaintingTaken();
        new PainterChecks(3).changedOutside();
        new PainterChecks(3).unreadable();
        new PainterChecks(3).numbers();
        new PainterChecks(3).madeAndDeleted();
        new PainterChecks(3).madeAndDropped();
        new PainterChecks(3).onlyWhatItWrites();
        new PainterChecks(1);
        check("a project with one ground opens", true);
        Ask.answeredBy(null);
    }

    private Painter desk(Ground.Part p) {
        Map<Ground.Part, Painter> desks = field(painter, "desks");
        return desks.get(p);
    }

    private static void stroke(Painter on) {
        on.canvas().finish(on.canvas().picture().line(3, 3, 12, 3, Brush.of(RED)));
    }

    private static boolean red(Painter on) {
        return on.drawing().colours().contains(RED);
    }

    private Tiles tiles() {
        return field(painter, "tiles");
    }

    private void press(String button) {
        CanvasChecks.button(painter.frame().getContentPane(), button).doClick();
    }

    private void borderKept() throws IOException {
        JComboBox<String> over = field(painter, "over");
        painter.part(Ground.Part.EDGE);
        stroke(desk(Ground.Part.EDGE));
        answer = JOptionPane.CANCEL_OPTION;
        over.setSelectedItem("sand");
        check("a border with changes to keep stays, and so does the ground it is over", asked.size() == 1 && red(desk(Ground.Part.EDGE))
                && over.getSelectedItem().equals("any ground"));
        check("saved, it is the border of that ground", painter.save() && Sheet.exists(dir.resolve("edges"), "grass")
                && !Sheet.exists(dir.resolve("edges"), "grass+sand"));
    }

    private void onePaintingTaken() throws IOException {
        painter.part(Ground.Part.EDGE);
        stroke(desk(Ground.Part.EDGE));
        painter.save();
        stroke(desk(Ground.Part.PICTURE));
        press("Take the painting away");
        check("a border taken away leaves the tile's painting not saved yet", !Sheet.exists(dir.resolve("edges"), "grass") && !red(desk(Ground.Part.EDGE))
                && red(desk(Ground.Part.PICTURE)) && painter.frame().getTitle().startsWith("*"));
    }

    private void changedOutside() throws IOException {
        Painter desk = desk(Ground.Part.PICTURE);
        stroke(desk);
        painter.save();
        Path png = dir.resolve("painted/grass.png");
        Files.write(png, new byte[]{1, 2, 3});
        stroke(desk(Ground.Part.PICTURE));
        desk.canvas().finish(Pixels.empty(SIDE, SIDE).rect(0, 0, 9, 9, true, Brush.of(RED)));
        SceneView scene = field(painter, "scene");
        scene.picture(0);           // the land reads what it shows
        answer = JOptionPane.NO_OPTION;
        check("a painting another program changed meanwhile is asked about", !painter.save() && asked.size() == 1 && Files.size(png) == 3);
    }

    private void unreadable() throws IOException {
        stroke(desk(Ground.Part.PICTURE));
        painter.save();
        Files.createDirectories(dir.resolve("painted"));
        Files.writeString(dir.resolve("painted/sand.png"), "not a picture");
        Files.writeString(dir.resolve("painted/sand.properties"), "look1 = 0 1 4\n");
        painter.show(tiles().of("sand"));
        boolean empty = !red(desk(Ground.Part.PICTURE));
        desk(Ground.Part.PICTURE).canvas().finish(Pixels.empty(SIDE, SIDE).rect(0, 0, 9, 9, true, Brush.of(RED)));
        answer = JOptionPane.NO_OPTION;
        check("a painting that cannot be read shows nothing, and is not replaced without asking", empty && !painter.save() && asked.size() == 1
                && Files.readString(dir.resolve("painted/sand.png")).startsWith("not"));
    }

    private void numbers() {
        JSpinner share = field(painter, "share");
        Painter desk = desk(Ground.Part.PICTURE);
        desk.open("look2", 0);
        share.setValue(40);
        desk.open("look3", 0);
        Map<String, Integer> shares = field(painter, "shares");
        check("the share shown is that of the look open", share.isEnabled() && share.getValue().equals(15) && shares.get("look2") == 40);
        List<JSpinner> zones = field(field(painter, "island"), "shares");
        JFormattedTextField typed = ((JSpinner.DefaultEditor) zones.get(1).getEditor()).getTextField();
        typed.setText("12");
        check("a number typed and not confirmed is saved too", painter.save() && tiles().share(2, tiles().of("grass")) == 12);
    }

    private void madeAndDropped() {
        painter.create("Clover", Tiles.Kind.GROUND);
        answer = JOptionPane.NO_OPTION;
        PictureList list = field(painter, "list");
        JList<PictureList.Item> shown = field(list, "list");
        shown.setSelectedIndex(1);
        List<PictureList.Item> items = field(list, "all");
        check("a new tile dropped is no longer in the list", asked.size() == 1 && items.size() == 3);
    }

    private void onlyWhatItWrites() throws IOException {
        Files.writeString(tiles().file, Files.readString(tiles().file) + "# a line from outside\n");
        stroke(desk(Ground.Part.PICTURE));
        answer = JOptionPane.NO_OPTION;
        check("a painting saved asks nothing about the tiles' file, which it does not change", painter.save() && asked.isEmpty()
                && Sheet.exists(dir.resolve("painted"), "grass"));
        painter.create("Clover", Tiles.Kind.GROUND);
        boolean saved = painter.save();
        JLabel status = field(painter, "status");
        check("a file kept as another program left it is said", !saved && asked.size() == 1 && status.getText().startsWith("Not saved"));
    }

    private void madeAndDeleted() throws IOException {
        painter.create("Clover", Tiles.Kind.GROUND);
        answer = JOptionPane.OK_OPTION;
        press("Delete the tile");
        check("a new tile deleted leaves nothing of it on the desks", asked.size() == 1 && !painter.frame().getTitle().startsWith("*")
                && tiles().of("clover") == null);
        painter.create("Clover", Tiles.Kind.GROUND);
        painter.save();
        Files.writeString(tiles().file, Files.readString(tiles().file) + "# a line from outside\n");
        asked.clear();
        answer = JOptionPane.OK_OPTION;
        Ask.answeredBy(q -> {
            asked.add(q);
            return q.contains("another program") ? JOptionPane.NO_OPTION : JOptionPane.OK_OPTION;
        });
        press("Delete the tile");
        check("a tile is not deleted over what another program wrote", asked.size() == 2 && Files.readString(tiles().file).contains("from outside")
                && tiles().of("clover") != null);
    }
}
