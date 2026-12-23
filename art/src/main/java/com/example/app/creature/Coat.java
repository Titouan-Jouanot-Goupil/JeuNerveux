package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.along;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** The skins of a creature and what any body may carry: eyes, patterns, spikes, a mane, flames, horns, a crown. */
final class Coat {

    final Plate p;
    final Look k;
    final Skin main, light, dark, accent;

    Coat(Plate p, Look k, Grain grain) {
        this.p = p;
        this.k = k;
        main = Skin.of(k.main()).grain(grain);
        light = Skin.of(k.light()).grain(grain);
        dark = Skin.of(k.dark()).grain(grain);
        accent = Skin.of(k.accent());
    }

    // ---------------------------------------------------------------- eyes

    /** An eye: from one square on a small creature to a round iris, a pupil and a glint on a big one. */
    void eye(double x, double y, double r, int iris) {
        p.pinned(x, y, () -> pinnedEye(x, y, r, iris));
    }

    private void pinnedEye(double x, double y, double r, int iris) {
        boolean glowing = k.has("glow_eyes");
        int colour = glowing ? k.accent() : iris;
        int across = (int) Math.round(2 * r * p.n);
        double one = 1.0 / p.n;
        if (glowing) {
            p.glow(x, y, Math.max(r * 2.2, 2.5 * one), k.accent());
        }
        if (across <= 1) {
            p.square(x, y, glowing ? colour : Tones.BLACK);
        } else if (across == 2) {
            p.square(x - one, y - one, glowing ? Tones.mix(colour, Tones.WHITE, 0.6) : Tones.WHITE);
            p.square(x, y - one, glowing ? colour : Tones.BLACK);
            p.square(x - one, y, glowing ? colour : Tones.BLACK);
            p.square(x, y, glowing ? colour : Tones.BLACK);
        } else {
            double ring = p.n < 40 ? 0 : 0.7 * one;
            p.flat(oval(x, y, r + ring, r + ring), Tones.BLACK);
            p.flat(oval(x, y, r, r), colour);
            if (glowing) {
                p.flat(oval(x, y, r * 0.55, r * 0.55), Tones.mix(colour, Tones.WHITE, 0.6));
            } else {
                p.flat(oval(x + r * 0.15, y, Math.max(0.6 * one, r * 0.45), Math.max(one, r * 0.7)), Tones.BLACK);
                p.square(x - r * 0.4, y - r * 0.5, Tones.WHITE);
            }
        }
    }

    /**
     * The lower jaw of a mouth that opens to bite, from its hinge to its end, and the red inside: drawn before the head, which hides
     * it when it is shut.
     */
    void jaw(double x, double y, double endX, double endY, double r, Skin skin) {
        double open = k.bite();
        if (open > 0) {
            double drop = (endX - x) * 0.62 * open;
            p.part(tube(x, y, r, endX, endY + drop, r * 0.62), skin);
            p.part(tube(x + r * 0.4, y - r * 0.2, r * 0.75, x + (endX - x) * 0.8, y + (endY - y) * 0.8 + drop * 0.45, r * 0.45), Skin.of(0xB83848).round(0.02));
            if (p.n >= 26) {
                p.square(endX, endY + drop - r * 0.62 - 0.6 / p.n, Tones.WHITE);
            }
        }
    }

    /** Three pale hairs a side, on a creature big enough to show them. */
    void whiskers(double x, double y, double apart) {
        for (int i = 0; i < 6 && p.n >= 20; i++) {
            int out = i / 2 + 1;
            p.square(x - out / (double) p.n, y + i % 2 * apart + out * 0.4 / p.n, Tones.mix(k.light(), Tones.WHITE, 0.7));
        }
    }

    // ---------------------------------------------------------------- the back

    /** Spikes, a mane, flames along a line from the tail to the neck (x, y, half width, ...), each pointing up and back. */
    void spine(double... line) {
        if (k.has("mane")) {
            locks(line, 0.35, 1, 0.075, dark);
        }
        if (k.has("spikes")) {
            thorns(line, 0.02, 0.98, 0.10, dark);
        }
        if (k.has("fire")) {
            double[] mid = along(line, 0.5);
            flames(mid[0], mid[1] + 0.03, 0.12, 0.18);
        }
    }

    /** A row of pointed plates or thorns. */
    void thorns(double[] line, double from, double to, double tall, Skin skin) {
        int many = Math.max(4, Math.min(9, p.n / 7));
        for (int i = 0; i < many; i++) {
            double t = from + (to - from) * (i + 0.5) / many;
            double[] at = along(line, t);
            double h = tall * (0.65 + 0.45 * Math.sin(Math.PI * t)), w = p.least(0.024, 0.9);
            p.part(poly(at[0] - w, at[1] + 0.03, at[0] - w * 0.9 - h * 0.35, at[1] - h, at[0] + w, at[1] + 0.03), skin);
        }
    }

    /** Hair standing along a line. */
    void locks(double[] line, double from, double to, double tall, Skin skin) {
        int many = Math.max(5, p.n / 5);
        for (int i = 0; i < many; i++) {
            double t = from + (to - from) * i / (many - 1);
            double[] at = along(line, t);
            double h = tall * (0.8 + 0.5 * Grain.chance(i, 1, k.seed()));
            p.part(poly(at[0] - 0.035, at[1] + 0.05, at[0] - 0.05 - h * 0.3, at[1] - h, at[0] + 0.035, at[1] + 0.05), skin.grain(Grain.LOCKS).soft());
        }
    }

    /** A fire: tongues of flame in three colours, leaning and changing from one picture to the next. */
    void flames(double cx, double foot, double wide, double tall) {
        p.glow(cx, foot - tall * 0.45, tall * 0.95 + 0.03, Tones.FLAME);
        int[] colours = {0xC8381A, Tones.FLAME, Tones.SPARK};
        double sway = k.pose(-0.18, 0.18);
        for (int c = 0; c < 3; c++) {
            double s = 1 - c * 0.30;
            for (int i = -1; i <= 1; i++) {
                double h = tall * s * (i == 0 ? 1 : i < 0 ? k.pose(0.5, 0.72) : k.pose(0.72, 0.5)), x = cx + i * wide * 0.55 * s, w = wide * 0.42 * s;
                p.flat(poly(x - w, foot, x - w * 0.9, foot - h * 0.35, x + (sway + i * 0.12) * h, foot - h, x + w * 0.9, foot - h * 0.4, x + w, foot), colours[c]);
            }
        }
    }

    // ---------------------------------------------------------------- patterns, on the layer just painted

    /** Spots, stripes and a dark back inside an oval of the body. */
    void pattern(double cx, double cy, double rx, double ry) {
        if (k.has("stripe")) {
            p.mark(oval(cx, cy - ry * 0.95, rx * 1.05, ry * 0.75), dark.tones(), 0.2);
            for (int i = 0; i < 5; i++) {
                double x = cx - rx * 0.75 + i * rx * 0.36;
                p.mark(poly(x - 0.014, cy - ry * 0.5, x + 0.022, cy - ry * 0.5, x - 0.02, cy + ry * 0.35), dark.tones(), -0.2);
            }
        }
        if (k.has("spots")) {
            int rows = p.n < 40 ? 2 : 3, cols = p.n < 40 ? 4 : 6;
            for (int i = 0; i < rows * cols; i++) {
                double x = cx + rx * (-0.85 + 1.75 * (i % cols + 0.5 * (i / cols % 2)) / cols), y = cy + ry * (-0.68 + 0.95 * (i / cols) / rows + 0.12 * Grain.chance(i, 2, k.seed()));
                double r = p.least(0.017, 0.75) * (0.8 + 0.5 * Grain.chance(i, 3, k.seed()));
                p.mark(oval(x, y, r * 1.25, r), dark.tones(), Tones.light(k.main()) > 0.7 ? -1.6 : -0.3);
                if (p.n >= 56) {
                    p.mark(oval(x, y, r * 0.5, r * 0.4), main.tones(), -0.6);
                }
            }
        }
    }

    // ---------------------------------------------------------------- the head's ornaments

    /** Horns, antlers, a crown on a head of a centre and a radius. */
    void headgear(double hx, double hy, double hr) {
        if (k.has("antlers")) {
            antlers(hx - hr * 0.05, hy - hr * 0.85, hr, 0.55);
            antlers(hx - hr * 0.35, hy - hr * 0.8, hr, -1);
        }
        if (k.has("horns")) {
            ramHorn(hx - hr * 0.25, hy - hr * 0.45, hr);
        }
        if (k.has("crown")) {
            crown(hx - hr * 0.1, hy - hr * 0.85, hr * 0.75);
        }
    }

    private void antlers(double x, double y, double hr, double way) {
        Skin horn = Skin.of(k.accent() == k.light() ? 0x8A6440 : k.accent()).round(0.02);
        double r = p.least(0.012, 0.5), s = Math.max(hr, 0.07);
        double[] beam = {x, y + s * 0.3, r * 1.3, x + way * s * 0.9, y - s * 0.7, r * 1.2, x + way * s * 1.7, y - s * 1.5, r, x + way * s * 1.5, y - s * 2.5, r * 0.8};
        Skin skin = way > 0 ? horn.far() : horn;
        p.part(tube(beam), skin);
        // The points stand on the outer side of the beam, the lowest one towards the brow
        double[][] points = {{0.22, 0.75, -0.35}, {0.50, -0.10, -0.95}, {0.72, 0.85, -0.55}};
        for (double[] at : points) {
            double[] from = along(beam, at[0]);
            p.part(tube(from[0], from[1], r, from[0] + (way > 0 ? 1 : -1) * s * at[1], from[1] + s * at[2], r * 0.7), skin.soft());
        }
    }

    /** A horn that curls back, down and forward again, ringed. */
    void ramHorn(double x, double y, double hr) {
        double r = p.least(hr * 0.24, 1);
        double[] curl = {x, y - hr * 0.35, r, x - hr * 0.85, y - hr * 0.75, r, x - hr * 1.25, y + hr * 0.25, r * 0.9, x - hr * 0.6, y + hr * 0.85, r * 0.65,
                x + hr * 0.05, y + hr * 0.45, r * 0.35};
        p.fresh();
        p.part(tube(curl), Skin.of(Tones.BONE).round(0.04));
        rings(curl, 7, Tones.of(Tones.times(Tones.BONE, 0.72)));
    }

    /** Dark rings across a horn, a tail or a worm just painted. */
    void rings(double[] line, int many, int[] tones) {
        double one = 0.55 / p.n;
        for (int i = 1; i < many; i++) {
            double[] at = along(line, i / (double) many), next = along(line, Math.min(1, i / (double) many + 0.02));
            double dx = next[0] - at[0], dy = next[1] - at[1], d = Math.max(1e-6, Math.hypot(dx, dy)), r = at[2] + 1.0 / p.n;
            double ax = -dy / d * r, ay = dx / d * r, bx = dx / d * one, by = dy / d * one;
            p.mark(poly(at[0] - ax - bx, at[1] - ay - by, at[0] + ax - bx, at[1] + ay - by, at[0] + ax + bx, at[1] + ay + by, at[0] - ax + bx, at[1] - ay + by), tones, -0.7);
        }
    }

    void crown(double cx, double foot, double wide) {
        double w = Math.max(wide, 3.0 / p.n), h = w * 1.15;
        p.fresh();
        p.part(poly(cx - w, foot, cx - w * 1.1, foot - h, cx - w * 0.5, foot - h * 0.5, cx, foot - h * 1.15, cx + w * 0.5, foot - h * 0.5, cx + w * 1.1, foot - h, cx + w, foot),
                Skin.of(Tones.GOLD).round(0.03));
        p.mark(poly(cx - w, foot - h * 0.12, cx + w, foot - h * 0.12, cx + w, foot, cx - w, foot), Tones.of(0xC88A1C));
        p.speck(cx, foot - h * 0.38, 0xE03A4A);
        p.speck(cx - w * 0.6, foot - h * 0.3, 0x3AA0E0);
        p.speck(cx + w * 0.6, foot - h * 0.3, 0x3AA0E0);
    }
}
