package com.example.app.scenery;

import com.example.app.paint.Tones;

/** How each {@link Ground} is drawn, and what lies about on it. */
final class Grounds {

    private static final double TURN = 2 * Math.PI, ACROSS = TURN / Soil.TILE;
    /** Slabs side by side in a patch. */
    private static final int WIDE = 6;
    /** Stones side by side in a tile of gravel. */
    private static final int PEBBLES = 8;
    /** How far a patch reaches from its middle, in squares. */
    private static final double REACH = 26;

    private Grounds() {
    }

    // ---------------------------------------------------------------- green

    static void meadow(Soil s) {
        s.shade((x, y) -> 0.4 * (s.soft(x, y, 1) - 0.5));
        blades(s, 0.8);
    }

    /** Short blades everywhere, two squares high and lit at their tips. */
    private static void blades(Soil s, double strong) {
        s.shade((x, y) -> {
            double c = s.chance(x, y / 2 + x % 2, 5);
            return c < 0.10 ? -strong * 0.7 : c > 0.90 ? (y % 2 == 0 ? strong : strong * 0.4) : 0;
        });
    }

    static void tufts(Soil s) {
        hollow(s, 0.8);
        s.strew(9, REACH - 6, 5, (x, y, d) -> tuft(s, x, y, d, 1.3));
    }

    static void undergrowth(Soil s) {
        int[] leaf = Tones.of(0x7A7A34), brown = Tones.of(0x6A4A2A);
        hollow(s, 0.8);
        s.strew(12, REACH - 5, 4, (x, y, d) -> {
            if (d.next() < 0.65) {
                tuft(s, x, y, d, 1.2);
            } else {
                int[] c = d.next() < 0.5 ? leaf : brown;
                s.dot(x, y, c, 0);
                s.dot(x + 1, y, c, -1);
                s.touch(x + 1, y + 1, -0.8);
            }
        });
    }

    /** An uneven round a little darker than the ground, or a little lighter, with the ground's own grain. */
    private static void hollow(Soil s, double grain) {
        double by = tint(s);
        s.shade((x, y) -> {
            double in = s.inside(x, y, REACH), c = s.chance(x, y / 2 + x % 2, 5);
            // It frays at its edge
            return in <= 0 || in < 0.12 && c > 0.5 ? 0 : by + (c < 0.09 ? -grain * 0.7 : c > 0.91 ? grain : 0);
        });
    }

    private static double tint(Soil s) {
        return s.chance(0, 0, 40) < 0.5 ? -0.4 : 0.34;
    }

    private static void tuft(Soil s, double x, double y, Dice d, double light) {
        int[][] blades = {{0, 0, 3}, {-1, -1, 2}, {1, 1, 2}, {2, 1, 1}};
        int many = d.next() < 0.5 ? 4 : 3;
        for (int b = 0; b < many; b++) {
            for (int up = 0; up <= blades[b][2]; up++) {
                s.touch(x + blades[b][0] + (up > 1 ? blades[b][1] : 0), y - up, up == 0 ? -0.6 : light * (0.4 + 0.3 * up));
            }
        }
        for (int i = -1; i <= 2; i++) {
            s.touch(x + i, y + 1, -1.1);
        }
    }

    /** Mud still wet in the hollows, too shallow to be a pool: a little darker, with a gleam. */
    static void wet(Soil s) {
        s.shade((x, y) -> {
            double in = s.inside(x, y, REACH - 6);
            if (in <= 0) {
                return 0;
            }
            boolean lower = s.inside(x, y + 1.2, REACH - 6) <= 0;
            return lower ? 0.35 : -0.55 + (part((x + 2 * y) / 40.0 + s.soft(x, y, 2)) < 0.07 ? 0.9 : 0);
        });
        s.strew(9, REACH - 3, 6, (x, y, d) -> tuft(s, x, y, d, 1.1));
    }

    // ---------------------------------------------------------------- earth, sand and ash

    static void soil(Soil s) {
        s.shade((x, y) -> 0.4 * (s.soft(x, y, 1) - 0.5)).grain(0.06, 0.8);
    }

    static void clods(Soil s) {
        hollow(s, 0.8);
        s.strew(9, REACH - 5, 6, (x, y, d) -> clod(s, x, y, d.next() < 0.4 ? 2 : 1.4, 0.9));
    }

    static void den(Soil s) {
        clods(s);
        // Claws were here
        s.strew(2, REACH - 10, 9, (x, y, d) -> {
            for (int i = 0; i < 12; i++) {
                s.touch(x + i % 3 * 2 + i / 3, y + i / 3, -1.4);
                s.touch(x + i % 3 * 2 + i / 3 + 1, y + i / 3, 0.7);
            }
        });
    }

    static void gravel(Soil s) {
        int[] stone = Tones.of(0xA89880);
        hollow(s, 0.7);
        s.strew(9, REACH - 5, 5, (x, y, d) -> {
            if (d.next() < 0.5) {
                pebble(s, x, y, d.next() < 0.4 ? 1.6 : 1.1, stone);
            } else {
                clod(s, x, y, 1.6, 0.7);
            }
        });
    }

    /** Small stones side by side, each lit from above, sand between them. */
    static void stones(Soil s) {
        s.shade((x, y) -> {
            Soil.Slab b = s.slab(x, y, PEBBLES, Soil.Sway.NONE);
            double own = 1.3 * (b.own() - 0.5);
            return b.line() < 0.75 ? -1.3 : own + (b.dy() < -0.6 ? 0.55 : b.dy() > 0.9 ? -0.45 : 0);
        });
    }

    /** Larger stones that came up through the gravel, and hollows where feet went. */
    static void cobbles(Soil s) {
        int[] stone = Tones.of(0xB4ACA0), dark = Tones.of(0x6E6A66);
        s.strew(7, REACH - 5, 6, (x, y, d) -> pebble(s, x, y, d.next() < 0.5 ? 1.9 : 1.4, d.next() < 0.6 ? stone : dark));
    }

    static void shells(Soil s) {
        int[] shell = Tones.of(0xF0DCC0), stone = Tones.of(0xA8946C);
        s.strew(6, REACH - 6, 9, (x, y, d) -> {
            double c = d.next();
            if (c < 0.2) {
                pebble(s, x, y, 1.1, shell);
            } else if (c < 0.45) {
                pebble(s, x, y, 1.6, stone);
            } else {
                clod(s, x, y, 1.8, 0.7);
            }
        });
    }

    static void powder(Soil s) {
        s.shade((x, y) -> 0.35 * (s.soft(x, y, 1) - 0.5)).grain(0.035, 0.5);
    }

    /** Ripples of the wind, that part and join and die away. */
    static void ripples(Soil s) {
        s.shade((x, y) -> {
            double at = part(y / 8.0 + 1.1 * s.soft(x * 0.5, y, 2)), strong = Math.clamp(2.5 * s.inside(x, y, REACH + 2), 0, 1);
            return strong * (at < 0.13 ? -1.1 : at < 0.30 ? 0.9 : at > 0.80 ? -0.35 : 0);
        });
        if (s.chance(0, 0, 41) < 0.4) {
            shells(s);
        }
    }

    static void ash(Soil s) {
        soil(s);
        // Drifts blown one way
        s.shade((x, y) -> {
            double at = part((x + 2 * y) / 32.0 + 1.2 * s.soft(x, y, 2)), strong = Math.min(1, 1.6 * s.soft(x, y, 4));
            return at < 0.10 ? 0.7 * strong : at < 0.22 ? -0.5 * strong : 0;
        });
    }

    static void cinders(Soil s) {
        int[] coal = Tones.of(0x2C2A32), pale = Tones.of(0x8A8890);
        hollow(s, 0.8);
        s.strew(10, REACH - 5, 5, (x, y, d) -> pebble(s, x, y, d.next() < 0.3 ? 1.6 : 1.0, d.next() < 0.65 ? coal : pale));
    }

    // ---------------------------------------------------------------- stone

    static void layers(Soil s) {
        soil(s);
        // Thin layers, laid bare
        s.shade((x, y) -> {
            double at = part(y / 16.0 + 0.9 * s.soft(x, y, 7)), strong = Math.min(1, 1.6 * s.soft(x, y, 4));
            return at < 0.09 ? 0.7 * strong : at > 0.5 && at < 0.57 ? -0.8 * strong : 0;
        });
    }

    /** Slabs with a lit side and a dark one, cracks between them. */
    static void cracked(Soil s) {
        slabs(s);
        s.strew(3, REACH - 4, 9, (x, y, d) -> clod(s, x, y, 1.4, 1));
    }

    private static void slabs(Soil s) {
        s.shade((x, y) -> {
            Soil.Slab b = s.slab(x, y, WIDE, Soil.Sway.NONE);
            // Whole slabs, or none of them: what decides is where their middle is
            double in = s.inside(x - b.dx(), y - b.dy(), REACH - 5);
            if (in <= 0) {
                return 0;
            }
            double own = 0.8 * (b.own() - 0.5) + (s.chance(x, y, 3) > 0.94 ? 0.6 : 0);
            return b.line() < 0.9 ? -1.5 : b.line() < 2.2 ? own + (b.dx() + b.dy() < 0 ? 0.6 : -0.4) : own;
        });
    }

    static void embers(Soil s) {
        int[] ember = Tones.of(0xE8641E), glow = Tones.of(0x7A2E18);
        boolean cold = s.chance(0, 0, 41) < 0.65;
        slabs(s);
        if (cold) {
            return;
        }
        for (int i = 0; i < s.n * s.n; i++) {
            int x = i % s.n, y = i / s.n;
            Soil.Slab b = s.slab(x, y, WIDE, Soil.Sway.NONE);
            double hot = s.inside(x, y, REACH - 11);
            if (hot > 0.05 && b.line() < 0.9) {
                s.dot(x, y, hot > 0.25 ? ember : glow, hot > 0.6 ? 1.3 : 0);
            }
        }
    }

    // ---------------------------------------------------------------- cold

    /** Drifts of snow: a long lit back, a short blue shade under it. */
    static void drifts(Soil s) {
        int[] white = Tones.of(Tones.WHITE), blade = Tones.of(0x8A9A78);
        s.shade((x, y) -> {
            double at = part(y / 20.0 + 1.1 * s.soft(x * 0.5, y, 2)), strong = Math.clamp(2.2 * s.inside(x, y, REACH + 2), 0, 1);
            return strong * (at < 0.09 ? -0.8 : at < 0.20 ? -0.4 : at > 0.80 ? 0.7 : 0);
        });
        s.strew(7, REACH - 4, 7, (x, y, d) -> {
            if (d.next() < 0.88) {
                s.dot(x, y, white, 2);
                return;
            }
            // Dry grass that reaches out of the snow
            for (int i = 0; i < 7; i++) {
                s.dot(x + (i < 3 ? 0 : i < 5 ? -1 : 1), y - i % 3 - (i > 2 ? 1 : 0), blade, i % 2 - 0.5);
            }
            s.touch(x + 1, y + 1, -0.8);
            s.touch(x, y + 1, -0.8);
        });
    }

    static void ice(Soil s) {
        s.shade((x, y) -> 0.5 * (s.soft(x, y, 1) - 0.5));
        // The sky shines in it, in slanting bands
        s.shade((x, y) -> {
            double at = part((x + y) / 32.0 + 0.6 * s.soft(x, y, 2)), strong = Math.min(1, 1.5 * s.soft(x, y, 4));
            return at < 0.16 ? strong : at > 0.24 && at < 0.29 ? 0.7 * strong : 0;
        });
    }

    /** Cracks that run out of one place and fork, white, dark under them. */
    static void fissures(Soil s) {
        int[] white = Tones.of(0xF4FCFF);
        int arms = 3 + (int) (3 * s.chance(0, 0, 42));
        for (int a = 0; a < arms; a++) {
            double turn = TURN * (a + 0.7 * s.chance(a, 1, 42)) / arms;
            fissure(s, white, new double[]{s.n / 2.0, s.n / 2.0, turn, REACH * (0.5 + 0.5 * s.chance(a, 2, 42))}, 10 * a + 3);
        }
    }

    /** @param from where it starts, which way it goes and how long it is */
    private static void fissure(Soil s, int[] white, double[] from, int salt) {
        double x = from[0], y = from[1], turn = from[2];
        for (int i = 0; i < from[3]; i++) {
            s.dot(x, y, white, i < from[3] * 0.6 ? 1 : 0);
            s.touch(x, y + 1, -0.7);
            if (i % 5 == 4) {
                turn = from[2] + 1.3 * (s.chance(i, salt, 43) - 0.5);
            }
            if (i == (int) (from[3] * 0.45) && from[3] > 9) {
                fissure(s, white, new double[]{x, y, turn + (s.chance(i, salt, 44) < 0.5 ? -0.9 : 0.9), from[3] * 0.4}, salt + 1);
            }
            x += Math.cos(turn);
            y += Math.sin(turn);
        }
    }

    /** Small cushions, each lit at its top. */
    static void moss(Soil s) {
        s.shade((x, y) -> 0.5 * (s.soft(x, y, 1) - 0.5) + cushion(s, x, y, WIDE, 0.4)).grain(0.09, 0.7);
    }

    private static double cushion(Soil s, int x, int y, int across, double strong) {
        Soil.Slab b = s.slab(x, y, across, Soil.Sway.NONE);
        return b.line() < 0.8 ? -strong : b.dy() < -0.8 ? strong * 0.7 : 0;
    }

    static void cushions(Soil s) {
        int[] spore = Tones.of(0x6AD8D0), violet = Tones.of(0x9A72C4);
        double by = tint(s);
        s.shade((x, y) -> s.inside(x, y, REACH) > 0 ? by + cushion(s, x, y, 2 * WIDE - 3, 0.6) + (s.chance(x, y, 3) < 0.10 ? -0.6 : s.chance(x, y, 3) > 0.90 ? 0.6 : 0) : 0);
        s.strew(8, REACH - 5, 6, (x, y, d) -> {
            int[] c = d.next() < 0.4 ? spore : violet;
            s.dot(x, y, c, 0.5);
            s.dot(x, y + 1, c, -1.5);
        });
    }

    // ---------------------------------------------------------------- liquids

    /** Waves that go on over the sides and come back after a round: whole numbers of them across, down and in time. */
    private static double waves(double x, double y, double turn, int[][] all) {
        double sum = 0;
        for (int i = 0; i < all.length; i++) {
            sum += Math.sin(ACROSS * (all[i][0] * x + all[i][1] * y) + TURN * all[i][2] * turn + 1.7 * i);
        }
        return sum / all.length;
    }

    static void water(Soil s, double turn) {
        int[][] swell = {{1, 2, 1}, {-1, 3, 1}, {2, 1, -1}}, small = {{2, 5, 1}, {-3, 4, -1}, {1, -6, 1}};
        s.shade((x, y) -> {
            double drift = 7 * (s.soft(x, y, 2) - 0.5), h = waves(x + drift, y + drift, turn, swell), r = waves(x - drift, y + drift, turn, small);
            double line = Math.abs(h + 0.35 * r), strong = Math.clamp(2.6 * s.soft(x, y, 4) - 0.8, 0, 1);
            return 0.45 * h + strong * (line < 0.07 ? 1.4 : line < 0.13 ? 0.5 : 0) + (r > 0.7 ? strong : 0);
        });
    }

    static void bog(Soil s, double turn) {
        int[] bubble = Tones.of(0x93A866);
        int[][] swell = {{1, 1, 1}, {-1, 2, -1}, {2, -1, 1}};
        s.shade((x, y) -> {
            double drift = 8 * (s.soft(x, y, 2) - 0.5), h = waves(x + drift, y - drift, turn, swell);
            return 0.35 * h + 0.6 * (s.soft(x, y, 1) - 0.5) + (Math.abs(h) < 0.05 ? 0.4 : 0);
        });
        // Each bubble at its own time
        s.strew(1, 11, 7, (x, y, d) -> bubble(s, bubble, x, y, part(turn + d.next())));
    }

    /** Leaves that float: small ones in heaps, and a few round ones with a notch. */
    static void lilies(Soil s) {
        int[] weed = Tones.of(0x64803A), leaf = Tones.of(0x4E7C3C), bloom = Tones.of(0xE8D8E8);
        s.strew(34, REACH - 6, 2.5, (x, y, d) -> {
            s.dot(x, y, weed, d.near(0, 0.6));
            s.dot(x + 1, y, weed, -0.8);
            s.touch(x, y + 1, -0.7);
        });
        s.strew(3, REACH - 8, 3, (x, y, d) -> {
            for (int i = 0; i < 49; i++) {
                int dx = i % 7 - 3, dy = i / 7 - 3;
                double far = Math.hypot(dx / 3.4, dy / 2.4);
                if (far < 1 && !(dx > 0 && Math.abs(dy) < 0.5 * dx)) {
                    s.dot(x + dx, y + dy, leaf, dy < -1 ? 0.8 : dy > 1 ? -0.8 : dx % 2 == 0 ? 0.3 : 0);
                } else if (far < 1.35 && dy > 0) {
                    s.touch(x + dx, y + dy, -0.7);
                }
            }
            if (d.next() < 0.4) {
                s.dot(x - 1, y - 1, bloom, 1);
                s.dot(x, y - 1, bloom, 0);
                s.dot(x - 1, y, bloom, -1);
            }
        });
    }

    /** It rises, swells and bursts. */
    private static void bubble(Soil s, int[] colour, double x, double y, double age) {
        if (age < 0.35) {
            s.dot(x, y, colour, 0);
        } else if (age < 0.8) {
            s.dot(x, y, colour, 1.8);
            s.dot(x + 1, y, colour, 0);
            s.dot(x, y + 1, colour, -1);
            s.dot(x + 1, y + 1, colour, -2);
        } else {
            for (int i = 0; i < 4; i++) {
                s.dot(x + (i % 2 == 0 ? -1 : 2), y + (i < 2 ? -1 : 2), colour, -0.5);
            }
        }
    }

    /** Melt that rolls slowly, brighter along its veins. */
    static void lava(Soil s, double turn) {
        int[] melt = Tones.of(0xFFB43C);
        int[][] roll = {{1, 1, 1}, {-1, 2, 1}, {2, -1, -1}};
        for (int i = 0; i < s.n * s.n; i++) {
            int x = i % s.n, y = i / s.n;
            double drift = 10 * (s.soft(x, y, 2) - 0.5), h = waves(x + drift, y - drift, turn, roll), line = Math.abs(h), wide = 0.16 * Math.clamp(2 * s.soft(x, y, 4) - 0.7, 0, 1);
            if (line < wide) {
                s.dot(x, y, melt, line < wide * 0.4 ? 0.8 : -0.4);
            } else {
                s.touch(x, y, line < wide + 0.10 ? 0.6 : -0.9 * Math.min(1, line) + (s.chance(x, y, 3) < 0.05 ? -0.5 : 0));
            }
        }
    }

    /** Rafts of crust that cooled on the melt, light between them. */
    static void crust(Soil s) {
        int[] crust = Tones.of(0x9A3416), melt = Tones.of(0xFFA834);
        for (int i = 0; i < s.n * s.n; i++) {
            int x = i % s.n, y = i / s.n;
            Soil.Slab b = s.slab(x, y, WIDE - 1, Soil.Sway.NONE);
            double in = s.inside(x - b.dx(), y - b.dy(), REACH - 9);
            if (in <= 0) {
                continue;
            }
            if (b.line() < 1.4) {
                s.dot(x, y, melt, b.line() < 0.5 ? 0.6 : -0.6);
            } else {
                // Thin and still glowing at its edge: nothing one could stand on
                s.dot(x, y, crust, b.line() < 3 ? 0.8 : -0.5 + 0.8 * (b.own() - 0.5) + (s.chance(x, y, 3) > 0.93 ? 0.7 : 0));
            }
        }
    }

    // ---------------------------------------------------------------- small things

    /** What is left after the whole numbers. */
    private static double part(double d) {
        return d - Math.floor(d);
    }

    /** A bump of the same ground: lit above, dark under it. */
    private static void clod(Soil s, double x, double y, double r, double strong) {
        for (int j = -2; j <= 3; j++) {
            for (int i = -3; i <= 3; i++) {
                if (Math.hypot(i / 1.4, j) < r) {
                    s.touch(x + i, y + j, j < 0 ? strong : j == 0 ? strong * 0.4 : -strong);
                }
            }
        }
        s.touch(x, y + r + 0.5, -strong * 0.8);
    }

    private static void pebble(Soil s, double x, double y, double r, int[] stone) {
        for (int j = -2; j <= 2; j++) {
            for (int i = -2; i <= 2; i++) {
                if (Math.hypot(i / 1.3, j) <= r) {
                    s.dot(x + i, y + j, stone, j < 0 ? 1.4 : j == 0 ? 0.4 - 0.4 * i : -1.2);
                }
            }
        }
        for (int i = -1; i <= 1; i++) {
            s.touch(x + i, y + Math.floor(r) + 1, -1);
        }
    }
}
