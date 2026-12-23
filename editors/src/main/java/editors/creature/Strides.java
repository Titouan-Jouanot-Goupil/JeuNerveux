package editors.creature;

import editors.pixel.Drawing;
import editors.pixel.Drawing.Spot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * What the marks on the feet say of an animation of steps. As the creature goes forward (to the right), a foot on the ground goes
 * back as much in the picture: it stays on its spot. So the way a round of the steps covers follows from the marks, and how far
 * each one strays from the spot where its foot landed.
 *
 * @param way   the way of a round, in shares of the creature's size
 * @param stray how far the mark that strays most is from its spot, in the same shares
 * @param foot  whose mark it is
 * @param frame on which frame
 */
record Strides(double way, double stray, int foot, int frame) {

    /** A foot on the ground, frame after frame from the one where it lands. */
    private record Stance(int foot, int landing, List<Spot> spots) {
    }

    /** Null when no foot is marked on two frames that follow each other. */
    static Strides of(Drawing.Strip strip) {
        int n = strip.frames().size();
        List<Stance> stances = stances(strip);
        double back = 0, time = 0;
        for (Stance s : stances) {
            double middle = (s.spots.size() - 1) / 2.0, x = s.spots.stream().mapToDouble(Spot::x).average().orElse(0);
            for (int k = 0; k < s.spots.size(); k++) {
                back += (k - middle) * (x - s.spots.get(k).x());
                time += (k - middle) * (k - middle);
            }
        }
        if (time == 0) {
            return null;
        }
        double step = back / time;
        Strides worst = new Strides(step * n, 0, 0, 0);
        for (Stance s : stances) {
            for (int k = 1; k < s.spots.size(); k++) {
                Spot at = s.spots.get(k), due = due(s, k, step);
                double stray = Math.max(Math.abs(at.x() - due.x()), Math.abs(at.y() - due.y()));
                if (stray > worst.stray) {
                    worst = new Strides(worst.way, stray, s.foot, (s.landing + k) % n);
                }
            }
        }
        return worst;
    }

    /** Where a foot that stays where it landed is k frames later. */
    private static Spot due(Stance s, int k, double step) {
        return new Spot(s.spots.getFirst().x() - k * step, s.spots.getFirst().y());
    }

    /** Where the feet on the ground on the frame before should be on this one, by number. */
    Map<Integer, Spot> due(Drawing.Strip strip, int frame) {
        int n = strip.frames().size();
        Map<Integer, Spot> all = new HashMap<>();
        for (Stance s : stances(strip)) {
            int k = Math.floorMod(frame - s.landing, n);
            if (k > 0 && k <= s.spots.size()) {
                all.put(s.foot, due(s, k, way / n));
            }
        }
        return all;
    }

    /** The animation goes round: a stance may begin on its last frames and end on its first ones. */
    private static List<Stance> stances(Drawing.Strip strip) {
        List<Map<Integer, Spot>> marks = strip.marks();
        int n = marks.size();
        TreeSet<Integer> feet = new TreeSet<>();
        marks.forEach(m -> feet.addAll(m.keySet()));
        List<Stance> all = new ArrayList<>();
        for (int foot : feet) {
            boolean always = marks.stream().allMatch(m -> m.containsKey(foot));
            for (int i = 0; i < n; i++) {
                boolean lands = marks.get(i).containsKey(foot) && (always ? i == 0 : !marks.get((i + n - 1) % n).containsKey(foot));
                List<Spot> spots = new ArrayList<>();
                for (int k = 0; lands && k < n && marks.get((i + k) % n).containsKey(foot); k++) {
                    spots.add(marks.get((i + k) % n).get(foot));
                }
                if (lands) {
                    all.add(new Stance(foot, i, spots));
                }
            }
        }
        return all;
    }
}
