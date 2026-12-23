package editors;

import editors.common.EditorConfig;
import editors.pixel.Drawing;
import editors.pixel.History;
import editors.pixel.Pixels;
import editors.pixel.Pixels.Brush;
import editors.pixel.PixelCanvas;
import editors.pixel.Sheet;

import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static editors.EditorChecks.check;

/** The painting tools, square by square: small pictures written as text, one letter a colour, a dot for see-through. */
final class PixelChecks {

    private static final int A = 0xFF112233, B = 0xFFAABBCC;

    private PixelChecks() {
    }

    static void run() throws IOException {
        tools();
        parts();
        colours();
        frames();
        sheets();
        config();
        zoom();
    }

    private static Pixels picture(String... rows) {
        Pixels p = Pixels.empty(rows[0].length(), rows.length);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char c = rows[y].charAt(x);
                if (c != '.') {
                    p = p.line(x, y, x, y, Brush.of(c == 'a' ? A : B));
                }
            }
        }
        return p;
    }

    private static void same(String what, Pixels found, String... rows) {
        check(what, found.equals(picture(rows)));
    }

    private static void tools() {
        Pixels empty = Pixels.empty(4, 3);
        same("a line goes through every square between its ends", empty.line(0, 0, 3, 2, Brush.of(A)), "a...", ".aa.", "...a");
        same("a rectangle's border", empty.rect(3, 2, 0, 0, false, Brush.of(A)), "aaaa", "a..a", "aaaa");
        same("a mirrored stroke", empty.line(0, 0, 0, 0, new Brush(A, 1, true, true, null)), "a..a", "....", "a..a");
        same("a stroke stays in the part selected", empty.rect(0, 0, 3, 2, true, new Brush(A, 1, false, false, new Rectangle(1, 1, 2, 1))),
                "....", ".aa.", "....");
        same("a tip of two squares", empty.line(1, 1, 1, 1, new Brush(A, 2, false, false, null)), "aa..", "aa..", "....");
        Pixels walls = picture("ab.b", "ab.b", "bb..");
        same("a fill stops at another colour, and does not pass corners", walls.fill(0, 0, Brush.of(B)), "bb.b", "bb.b", "bb..");
        same("a fill of the empty part", walls.fill(2, 0, Brush.of(A)), "abab", "abab", "bbaa");
        check("a tool leaves the picture it was given alone", empty.blank());
    }

    private static void parts() {
        Pixels p = picture("ab.", "a..", "...");
        same("flipped left to right", p.flipX(null), ".ba", "..a", "...");
        same("flipped top to bottom", p.flipY(null), "...", "a..", "ab.");
        same("a quarter turn clockwise", p.turn(null), ".aa", "..b", "...");
        Pixels even = picture("ab", "..");
        same("a quarter turn of an even picture", even.turn(null), ".a", ".b");
        check("four turns come back", even.turn(null).turn(null).turn(null).turn(null).equals(even)
                && p.turn(null).turn(null).turn(null).turn(null).equals(p));
        same("only the part selected is flipped", p.flipX(new Rectangle(0, 0, 2, 2)), "ba.", ".a.", "...");
        same("moved around the edge", p.shift(-1, 0, true, null), "b.a", "..a", "...");
        same("moved out, it is lost", p.shift(-1, 0, false, null), "b..", "...", "...");
        same("cut, then pasted", p.clear(new Rectangle(0, 0, 2, 1)).paste(p.cut(new Rectangle(0, 0, 2, 1)), 1, 2), "...", "a..", ".ab");
        same("an outline", picture("...", ".a.", "...").outline(B), ".b.", "bab", ".b.");
    }

    private static void colours() {
        Pixels p = picture("ab", "a.");
        same("every square of a colour", p.recolour(A, B, null), "bb", "b.");
        check("lighter stops at white and leaves see-through alone", p.shade(1, null).get(0, 0) == 0xFFFFFFFF && p.shade(1, null).get(1, 1) == 0);
        Pixels once = p.shadeLine(0, 0, 0, 1, -0.5, Brush.of(0), p, Pixels::shaded);
        check("one stroke darkens a square once, however often it passes", once.shadeLine(0, 0, 0, 1, -0.5, Brush.of(0), p, Pixels::shaded).equals(once));
        check("the most used colour first", p.colours().equals(List.of(A, B)));
        Pixels big = picture("aabb", "aabb", "....", "...a");
        same("shown smaller: a dot is see-through when less than half is painted", big.smooth(2, 2), "ab", "..");
        same("each square four times as big", picture("ab").resized(4, 2), "aabb", "aabb");
    }

    private static Drawing drawing() {
        return new Drawing(2, 2, List.of(new Drawing.Strip("rest", 4, List.of(picture("ab", ".."))),
                new Drawing.Strip("walk", 7.5, List.of(picture("a.", ".."), picture(".a", ".."))), new Drawing.Strip("die", 8, List.of())));
    }

    private static void frames() {
        History h = new History(drawing());
        h.set(h.now().inserted("walk", 2, picture("..", "aa")));
        h.set(h.now().swapped("walk", 0, 2));
        check("a frame added, then put first", h.now().strip("walk").frames().size() == 3 && h.now().frame("walk", 0).equals(picture("..", "aa")));
        h.undo();
        h.undo();
        check("undone, it is the drawing saved", !h.changed() && h.now().equals(drawing()));
        check("redone", h.redo() && h.now().strip("walk").frames().size() == 3);
        h.set(h.now().removed("walk", 0));
        check("a new step forgets what was undone", !h.redo());
    }

    private static void sheets() throws IOException {
        Path folder = Files.createTempDirectory("sheets").resolve("new");
        Map<String, Double> strips = new LinkedHashMap<>();
        strips.put("rest", 1.0);
        strips.put("walk", 1.0);
        strips.put("die", 8.0);
        Sheet.write(folder, "fox", drawing(), Map.of("hop", "false"), "A test");
        Sheet.Read back = Sheet.read(folder, "fox", strips);
        check("a drawing comes back from its files as it was", back.drawing().equals(drawing()) && back.options().equals(Map.of("hop", "false")));
        Sheet.delete(folder, "fox");
        check("deleted, both files are gone", !Sheet.exists(folder, "fox") && !Files.exists(Sheet.picture(folder, "fox")));
    }

    private static void config() throws IOException {
        Path f = Files.createTempDirectory("cp").resolve("c.properties");
        Files.writeString(f, "k = {cp:a|../b}\n");
        EditorConfig c = EditorConfig.load(f);
        String[] both = c.expand(c.require("k"), Map.of()).split(File.pathSeparator);
        check("a class path of two folders", both.length == 2 && Path.of(both[0]).equals(c.resolve("a")) && Path.of(both[1]).equals(c.resolve("../b")));
    }

    /** A tab not opened yet has no size: its picture must not be a speck when it opens. */
    private static void zoom() {
        PixelCanvas c = new PixelCanvas(p -> { }, i -> { }, s -> { });
        c.show(Pixels.empty(32, 32));
        c.setSize(640, 800);
        double first = c.scale();
        c.setSize(320, 400);
        check("a picture shown before its tab opens fills it then, and keeps its zoom after", Math.abs(first - 640 / 32.0 * 0.98) < 0.01 && c.scale() == first);
    }
}
