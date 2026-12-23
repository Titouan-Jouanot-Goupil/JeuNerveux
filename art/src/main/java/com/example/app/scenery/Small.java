package com.example.app.scenery;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;
import com.example.app.utils.Scatter;

import java.awt.image.BufferedImage;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** What keeps to its tile: small things that lie or grow there, gates, walls and paths. 32 squares a tile, a few looks of each, mixed by place. */
public enum Small {

    FLOWERS(Small::flowers), REEDS(Small::reeds), BONES(Small::bones), PEBBLES(Small::pebbles), GLOW_SHROOM(Small::shrooms), GATE(Small::gate),
    WALL(Small::wall), PATH_CROSS(look -> path(look, true, true)), PATH_HORIZONTAL(look -> path(look, true, false)), PATH_VERTICAL(look -> path(look, false, true));

    private interface Things {
        void draw(Plate p, Dice dice);
    }

    private interface Drawing {
        BufferedImage draw(int look);
    }

    public static final int LOOKS = 4;
    private static final int KIND = 700;
    private static final int[] PETALS = {0xF2DC4C, 0xF0F0F8, 0xE8608C, 0x8CB8F4, 0xC890E8};
    private static final int STEM = 0x3E7A34, LEAF = 0x5C9A44, TAIL = 0x7E5228, STONE = 0x8E8A84, SHROOM = 0x58DCD0, STAKE = 0x8C6038, ROPE = 0xD0B07C;

    private final Drawing drawing;

    Small(Things things) {
        drawing = look -> {
            Plate p = new Plate(Soil.TILE, null);
            things.draw(p, new Dice(KIND + ordinal(), look));
            return p.image();
        };
    }

    Small(Drawing drawing) {
        this.drawing = drawing;
    }

    /** The small thing of a tile by its name, or null. */
    public static Small of(String tile) {
        for (Small s : values()) {
            if (s.name().equalsIgnoreCase(tile)) {
                return s;
            }
        }
        return null;
    }

    public BufferedImage tile(int look) {
        return drawing.draw(look);
    }

    // ---------------------------------------------------------------- plants

    private static void flowers(Plate p, Dice d) {
        double[][] places = {{0.24, 0.40}, {0.70, 0.36}, {0.46, 0.66}, {0.80, 0.78}, {0.18, 0.86}};
        int many = 3 + (int) (d.next() * 3);
        for (int i = 0; i < many; i++) {
            double x = d.near(places[i][0], 0.06), y = d.near(places[i][1], 0.05), one = 1.0 / p.n;
            p.fresh();
            p.part(tube(x, y, 0.4 * one, x + d.near(0, 0.03), y + 0.13, 0.4 * one), Skin.of(STEM).round(0.02));
            p.part(oval(x + 0.055, y + 0.115, 0.045, 0.022), Skin.of(LEAF).round(0.02));
            p.part(oval(x - 0.045, y + 0.095, 0.040, 0.020), Skin.of(LEAF).round(0.02).lift(1));
            int petal = d.any(PETALS);
            p.fresh();
            for (int k = 0; k < 5; k++) {
                double turn = Math.PI * 2 * k / 5 - Math.PI / 2;
                p.part(oval(x + 0.050 * Math.cos(turn), y + 0.046 * Math.sin(turn), 0.036, 0.034), Skin.of(petal).round(0.02).soft());
            }
            p.square(x, y, petal == PETALS[0] ? 0xE08A24 : 0xF6C83C);
            p.square(x - one, y, petal == PETALS[0] ? 0xF0A83C : 0xFFE88C);
        }
    }

    private static void reeds(Plate p, Dice d) {
        double foot = 0.93, one = 1.0 / p.n;
        p.melt(STEM);
        int many = 3 + (int) (d.next() * 2);
        for (int i = 0; i < many; i++) {
            double x = 0.16 + 0.68 * (i + d.near(0.5, 0.3)) / many, high = d.near(0.60, 0.16), lean = d.near(0, 0.09), base = foot - d.next() * 0.10;
            p.fresh();
            // A long leaf from the same foot, on one side or the other
            double way = i % 2 == 0 ? 1 : -1;
            p.part(tube(x, base, one, x + way * 0.04, base - high * 0.42, 0.8 * one, x + way * 0.12, base - high * 0.64, 0.5 * one), Skin.of(LEAF).round(0.03));
            p.part(tube(x, base, 0.8 * one, x + lean, base - high, 0.7 * one), Skin.of(LEAF).round(0.02).lift(-1));
            if (d.next() < 0.75) {
                p.fresh();
                p.part(tube(x + lean * 0.80, base - high * 0.80, 0.028, x + lean, base - high - 0.02, 0.026), Skin.of(TAIL).round(0.03));
            }
        }
    }

    /** Small mushrooms that light the ground around them. */
    private static void shrooms(Plate p, Dice d) {
        double[][] places = {{0.30, 0.70}, {0.62, 0.50}, {0.74, 0.86}, {0.36, 0.36}};
        int many = 2 + (int) (d.next() * 3);
        for (int i = 0; i < many; i++) {
            double x = d.near(places[i][0], 0.06), foot = d.near(places[i][1], 0.04), r = d.near(0.085, 0.02), high = r * d.near(2.0, 0.4);
            p.glow(x, foot - high, 0.24, SHROOM);
            p.fresh();
            p.part(tube(x, foot, 0.024, x, foot - high, 0.018), Skin.of(0xDCE4D4).round(0.02));
            p.fresh();
            p.part(blob(x - r, foot - high + r * 0.20, x - r * 0.72, foot - high - r * 0.62, x, foot - high - r * 0.95, x + r * 0.72, foot - high - r * 0.62, x + r, foot - high + r * 0.20, x, foot - high + r * 0.42),
                    Skin.of(SHROOM).round(0.05));
            p.speck(x - r * 0.35, foot - high - r * 0.45, Tones.WHITE);
            p.speck(x + r * 0.45, foot - high - r * 0.15, 0xC8FFF8);
        }
    }

    // ---------------------------------------------------------------- stones and bones

    private static void pebbles(Plate p, Dice d) {
        double[][] places = {{0.28, 0.34}, {0.72, 0.30}, {0.46, 0.62}, {0.80, 0.74}, {0.20, 0.84}};
        int many = 3 + (int) (d.next() * 3);
        for (int i = 0; i < many; i++) {
            double x = d.near(places[i][0], 0.07), y = d.near(places[i][1], 0.06), r = 0.045 + 0.055 * d.next();
            p.fresh();
            p.part(blob(x - r, y + r * 0.30, x - r * 0.62, y - r * 0.55, x + r * 0.15, y - r * 0.72, x + r * 0.85, y - r * 0.25, x + r, y + r * 0.42, x, y + r * 0.62), Skin.of(Tones.times(STONE, d.near(1, 0.14))).grain(Grain.GRIT).round(0.05));
        }
    }

    private static void bones(Plate p, Dice d) {
        double way = d.next() < 0.5 ? 1 : -1;
        bone(p, 0.50 - way * 0.28, 0.34, 0.50 + way * 0.20, 0.62);
        if (d.next() < 0.7) {
            bone(p, 0.50 + way * 0.22, 0.28, 0.50 - way * 0.12, 0.66);
        }
        if (d.next() < 0.5) {
            ribs(p, 0.50 - way * 0.18, 0.80);
        }
        skull(p, 0.50 + way * d.near(0.20, 0.05), d.near(0.74, 0.04));
    }

    /** A long bone with a knob at each end. */
    private static void bone(Plate p, double x, double y, double ex, double ey) {
        Skin skin = Skin.of(Tones.BONE).round(0.04);
        p.fresh();
        p.part(tube(x, y, 0.026, ex, ey, 0.026), skin);
        for (int i = -1; i <= 1; i += 2) {
            p.part(oval(x + i * 0.020, y - i * 0.026, 0.036, 0.034), skin.soft());
            p.part(oval(ex + i * 0.020, ey - i * 0.026, 0.036, 0.034), skin.soft());
        }
    }

    private static void ribs(Plate p, double x, double y) {
        double one = 1.0 / p.n;
        for (int i = 0; i < 3; i++) {
            p.fresh();
            p.part(tube(x - 0.10 + i * 0.09, y + 0.07, 0.55 * one, x - 0.13 + i * 0.09, y - 0.04, 0.6 * one, x - 0.06 + i * 0.09, y - 0.12, 0.5 * one), Skin.of(Tones.BONE).round(0.02).lift(i - 2));
        }
    }

    private static void skull(Plate p, double x, double y) {
        p.fresh();
        p.part(blob(x - 0.115, y - 0.02, x - 0.08, y - 0.12, x + 0.02, y - 0.145, x + 0.115, y - 0.08, x + 0.115, y + 0.02, x + 0.07, y + 0.06, x + 0.06, y + 0.115, x - 0.055, y + 0.115, x - 0.065, y + 0.055), Skin.of(Tones.BONE).round(0.09));
        p.flat(oval(x - 0.045, y - 0.005, 0.030, 0.034), 0x2A2028);
        p.flat(oval(x + 0.052, y - 0.005, 0.030, 0.034), 0x2A2028);
        p.square(x + 0.004, y + 0.050, 0x4A3A3C);
        for (int i = -1; i <= 1; i++) {
            p.square(x + i * 0.040, y + 0.100, 0x8A7C68);
        }
    }

    // ---------------------------------------------------------------- walls and paths

    /** Four rows of cut stones; those that go over the tile's side are the same in every look. */
    private static BufferedImage wall(int look) {
        int row = Soil.TILE / 4, wide = Soil.TILE / 2;
        return Soil.tile(KIND, look, 0x7E8086).grain(0.08, 0.6).shade((x, y) -> {
            int course = y / row, along = x + course % 2 * wide / 2, stone = along / wide % 2, in = along % wide, down = y % row;
            boolean over = course % 2 == 1 && stone == 0;
            if (down == row - 1 || in == wide - 1) {
                return -2.4;
            }
            double own = 1.4 * (Scatter.at(4 * course + stone, over ? 0 : look + 1, 31) - 0.5);
            return own + (down == 0 || in == 0 ? 1 : down == row - 2 || in == wide - 2 ? -0.7 : 0);
        }).image();
    }

    /** A trodden way across the tile, down it or both, see-through beside it: the road's own ground with an uneven edge. */
    private static BufferedImage path(int look, boolean across, boolean down) {
        BufferedImage road = Ground.ROAD.tile(look, 0);
        int n = Soil.TILE;
        for (int i = 0; i < n * n; i++) {
            double x = i % n, y = i / n, middle = (n - 1) / 2.0;
            double in = Math.max(across ? edge(x, Math.abs(y - middle)) : -9, down ? edge(y, Math.abs(x - middle)) : -9);
            if (in < 0) {
                road.setRGB(i % n, i / n, 0);
            } else if (in < 1) {
                road.setRGB(i % n, i / n, 0xFF000000 | Tones.times(road.getRGB(i % n, i / n) & 0xFFFFFF, 0.72));
            }
        }
        return road;
    }

    /** How far inside the way a square is: its edge waves, and meets itself on the next tile. */
    private static double edge(double along, double aside) {
        double turn = 2 * Math.PI * (along + 0.5) / Soil.TILE;
        return Soil.TILE * 0.37 + 0.9 * Math.sin(2 * turn) + 0.7 * Math.sin(5 * turn + 1) - aside;
    }

    // ---------------------------------------------------------------- the gates

    /** Sharpened stakes tied side by side: they go on from tile to tile, across and down. */
    private static void gate(Plate p, Dice d) {
        int stakes = 4;
        double wide = 1.0 / stakes;
        for (int i = 0; i < stakes; i++) {
            double x = (i + 0.5) * wide, tip = d.near(0.05, 0.03), half = wide * 0.46;
            p.fresh();
            p.part(poly(x - half, 1.02, x - half, tip + 0.13, x - half * 0.15, tip, x + half * 0.25, tip, x + half, tip + 0.13, x + half, 1.02), Skin.of(Tones.times(STAKE, d.near(1, 0.08))).grain(Grain.LOCKS).round(0.10));
            // The wood is fresh where it was cut to a point
            p.mark(poly(x - half * 1.2, tip + 0.13, x, tip - 0.04, x + half * 1.2, tip + 0.13), Tones.of(0xC89A62), 0.4);
        }
        for (double y : new double[]{0.40, 0.76}) {
            p.fresh();
            p.part(poly(-0.02, y - 0.035, 1.02, y - 0.035, 1.02, y + 0.035, -0.02, y + 0.035), Skin.of(ROPE).round(0.04));
            for (int i = 0; i < 2 * stakes; i++) {
                double x = (i + 0.25) * wide / 2;
                p.mark(tube(x, y + 0.03, 0.4 / p.n, x + 0.04, y - 0.03, 0.4 / p.n), Tones.of(0x9A7A4C), -0.5);
            }
        }
    }
}
