package editors.creature;

import editors.EditorChecks;
import editors.pixel.Drawing;
import editors.pixel.Drawing.Spot;
import editors.pixel.Pixels;
import editors.pixel.Sheet;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static editors.EditorChecks.check;

/** The marks on the feet: what they say of the steps, and how they follow the frames. */
public final class StridesChecks {

    private static final double NEAR = 1e-9;

    private StridesChecks() {
    }

    public static void run() throws IOException {
        // Two feet in turn over 8 frames, 0.1 of the size a frame: down on frames 0 to 3 and 4 to 7
        Drawing d = walk(8);
        for (int k = 0; k < 4; k++) {
            d = d.marked("walk", k, 1, new Spot(0.7 - 0.1 * k, 0.95)).marked("walk", 4 + k, 2, new Spot(0.7 - 0.1 * k, 0.95));
        }
        Strides s = Strides.of(d.strip("walk"));
        check("the way of a round follows from the marks", Math.abs(s.way() - 0.8) < NEAR && s.stray() < NEAR);
        Drawing off = d.marked("walk", 6, 2, new Spot(0.56, 0.95));
        Strides one = Strides.of(off.strip("walk"));
        check("the mark off its spot is named", one.foot() == 2 && one.frame() == 6 && one.stray() > 0.05 && Math.abs(one.way() - 0.8) < 0.05);
        check("a foot lifted while it should be down strays too", Strides.of(d.marked("walk", 2, 1, new Spot(0.5, 0.85)).strip("walk")).stray() > 0.09);
        around();
        check("feet marked on frames apart say nothing", Strides.of(walk(4).marked("walk", 0, 1, new Spot(0.5, 1)).marked("walk", 2, 1, new Spot(0.3, 1))
                .strip("walk")) == null);
        check("feet that go forward are told from those that go back", Strides.of(walk(2).marked("walk", 0, 1, new Spot(0.3, 1))
                .marked("walk", 1, 1, new Spot(0.5, 1)).strip("walk")).way() < 0);
        frames(d);
        files(d);
    }

    private static Drawing walk(int frames) {
        List<Pixels> all = new ArrayList<>();
        for (int i = 0; i < frames; i++) {
            all.add(Pixels.empty(20, 20));
        }
        return new Drawing(20, 20, List.of(new Drawing.Strip("walk", 8, all)));
    }

    /** A foot lands on the last frame and leaves on the second one. */
    private static void around() {
        Drawing d = walk(6).marked("walk", 5, 3, new Spot(0.8, 1)).marked("walk", 0, 3, new Spot(0.6, 1));
        Strides s = Strides.of(d.strip("walk"));
        Map<Integer, Spot> due = s.due(d.strip("walk"), 1);
        check("a foot stays down from the last frame to the first", Math.abs(s.way() - 1.2) < NEAR && s.stray() < NEAR);
        check("where it should be next is shown, and only there", due.size() == 1 && Math.abs(due.get(3).x() - 0.4) < NEAR
                && s.due(d.strip("walk"), 5).isEmpty() && s.due(d.strip("walk"), 2).isEmpty());
    }

    private static List<Integer> marked(Drawing d) {
        return d.strip("walk").marks().stream().map(m -> m.isEmpty() ? 0 : m.keySet().iterator().next()).toList();
    }

    private static void frames(Drawing d) {
        check("the marks follow their frames", marked(d.inserted("walk", 1, Pixels.empty(20, 20))).equals(List.of(1, 0, 1, 1, 1, 2, 2, 2, 2))
                && marked(d.removed("walk", 0)).equals(List.of(1, 1, 1, 2, 2, 2, 2)) && marked(d.swapped("walk", 3, 4)).equals(List.of(1, 1, 1, 2, 1, 2, 2, 2))
                && marked(d.painted("walk", 0, Pixels.empty(20, 20)).speed("walk", 3).resized(40, 40)).equals(marked(d))
                && marked(d.unmarked("walk")).equals(List.of(0, 0, 0, 0, 0, 0, 0, 0)));
    }

    private static void files(Drawing d) throws IOException {
        Path folder = EditorChecks.folder("marks");
        Drawing some = d.marked("walk", 1, 1, null).marked("walk", 5, 7, new Spot(0.1234, 0.5));
        Sheet.write(folder, "fox", some, Map.of("stride", "0.8"), "Test");
        Sheet.Read read = Sheet.read(folder, "fox", Map.of("walk", 7.0));
        List<Map<Integer, Spot>> back = read.drawing().strip("walk").marks();
        boolean same = back.size() == 8 && back.get(1).isEmpty() && back.get(5).keySet().equals(Set.of(2, 7)) && back.get(5).get(7).equals(new Spot(0.1234, 0.5));
        check("the marks are saved with the painting, and are no option of it", same && read.options().equals(Map.of("stride", "0.8")));
        Sheet.write(folder, "bare", walk(2), Map.of(), "Test");
        check("a painting without marks reads as before", Sheet.read(folder, "bare", Map.of("walk", 7.0)).drawing().strip("walk").marks().stream().allMatch(Map::isEmpty));
    }
}
