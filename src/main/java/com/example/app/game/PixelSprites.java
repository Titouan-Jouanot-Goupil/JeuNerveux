package com.example.app.game;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Pixel-art sprites drawn from parametric shapes.
 * Each sprite is drawn without anti-aliasing on a small canvas (1/3 of the final size), outlined
 * automatically, then scaled x3 with nearest neighbour: the same chunky pixels as the 16 px tiles,
 * and crisp at any size (elites and bosses are re-drawn bigger, not stretched).
 * Sprites face right; the caller mirrors them. Two frames make the walk cycle.
 */
public final class PixelSprites {

    public static final int PIXEL = 3;

    private PixelSprites() {
    }

    // ------------------------------------------------------------------ SPECS

    private enum Ears { ROUND, POINTY, LONG, FLOP }

    private enum Tail { THIN, BUSHY, SHORT, PUFF, UP }

    private static final class Spec {
        int main, light, dark;
        double bodyX = 0.44, bodyY = 0.62, bodyRX = 0.30, bodyRY = 0.15;
        double headX = 0.76, headY = 0.46, headR = 0.14;
        double snout = 0.06;
        int snoutColor = -1;
        Ears ears = Ears.POINTY;
        Tail tail = Tail.SHORT;
        int tailTip = -1;
        double legLen = 0.30, legW = 0.06;
        int legColor = -1;
        boolean neck = true, antlers, tusks, mane, spots, stripe, sitting;

        Spec colors(int main, int light, int dark) {
            this.main = main;
            this.light = light;
            this.dark = dark;
            return this;
        }
    }

    private static Spec spec(AnimalType t) {
        Spec s = new Spec();
        switch (t) {
            case MOUSE, RAT_KING, RAT -> {
                boolean rat = t != AnimalType.MOUSE;
                s.colors(rat ? 0x7D7468 : 0xC9B9A6, rat ? 0xB5AC9E : 0xF2E6D8, rat ? 0x5A5248 : 0x9C8C7A);
                s.bodyX = 0.40; s.bodyY = 0.74; s.bodyRX = rat ? 0.34 : 0.30; s.bodyRY = 0.20;
                s.headX = rat ? 0.74 : 0.70; s.headY = 0.68; s.headR = 0.17; s.snout = 0.10;
                s.snoutColor = 0xE8A0A0;
                s.ears = Ears.ROUND; s.tail = Tail.THIN; s.legLen = 0.08; s.legW = 0.06; s.neck = false;
            }
            case RABBIT -> {
                s.colors(0xD9C3A5, 0xFFF6E8, 0xA89070);
                s.bodyX = 0.42; s.bodyY = 0.72; s.bodyRX = 0.25; s.bodyRY = 0.21;
                s.headX = 0.64; s.headY = 0.50; s.headR = 0.14; s.snout = 0.03; s.snoutColor = 0xE8A0A0;
                s.ears = Ears.LONG; s.tail = Tail.PUFF; s.tailTip = 0xFFFFFF; s.legLen = 0.10; s.legW = 0.09;
                s.sitting = true;
            }
            case CAT -> {
                s.colors(0x9A9AA6, 0xE6E6EE, 0x5E5E6A);
                s.bodyY = 0.60; s.bodyRY = 0.13; s.headY = 0.44; s.headR = 0.14; s.snout = 0.03;
                s.snoutColor = 0xE8A0A0; s.tail = Tail.UP; s.legLen = 0.27; s.legW = 0.055; s.stripe = true;
            }
            case FOX, ALPHA_FOX -> {
                s.colors(0xE0742A, 0xFFF1E0, 0xA04A18);
                s.bodyY = 0.60; s.bodyRY = 0.13; s.headY = 0.46; s.headR = 0.13; s.snout = 0.11;
                s.tail = Tail.BUSHY; s.tailTip = 0xFFF1E0; s.legLen = 0.26; s.legColor = 0x3A2A20;
            }
            case BOAR -> {
                s.colors(0x5C3E2C, 0x8A6A52, 0x3A2618);
                s.bodyRX = 0.36; s.bodyRY = 0.20; s.bodyY = 0.60;
                s.headX = 0.77; s.headY = 0.60; s.headR = 0.16; s.snout = 0.09; s.snoutColor = 0xC8908A;
                s.tail = Tail.SHORT; s.legLen = 0.18; s.legW = 0.07; s.tusks = true; s.mane = true; s.neck = false;
            }
            case DOG -> {
                s.colors(0xB07A44, 0xF0D8B0, 0x7A5028);
                s.headY = 0.44; s.snout = 0.08; s.snoutColor = 0x2A2018;
                s.ears = Ears.FLOP; s.tail = Tail.UP; s.legLen = 0.26;
            }
            case DEER -> {
                s.colors(0xB07846, 0xF0DCC0, 0x7A4E28);
                s.bodyY = 0.52; s.bodyRY = 0.13; s.headX = 0.78; s.headY = 0.24; s.headR = 0.11; s.snout = 0.07;
                s.tail = Tail.PUFF; s.tailTip = 0xFFFFFF; s.legLen = 0.40; s.legW = 0.045;
                s.antlers = true; s.spots = true;
            }
            case WOLF, WOLF_ALPHA -> {
                s.colors(0x8C8C96, 0xDCDCE2, 0x55555E);
                s.bodyRX = 0.32; s.headY = 0.45; s.snout = 0.11; s.snoutColor = 0x2A2A30;
                s.tail = Tail.BUSHY; s.tailTip = 0xDCDCE2; s.legLen = 0.27; s.stripe = true;
            }
            case BEAR, GREAT_BEAR -> {
                s.colors(0x6B4A30, 0x9A7A58, 0x45301E);
                s.bodyRX = 0.37; s.bodyRY = 0.24; s.bodyY = 0.58;
                s.headX = 0.77; s.headY = 0.46; s.headR = 0.16; s.snout = 0.07; s.snoutColor = 0xB89A78;
                s.ears = Ears.ROUND; s.tail = Tail.SHORT; s.legLen = 0.20; s.legW = 0.10;
            }
            default -> s.colors(0xFF00FF, 0xFFFFFF, 0x800080);
        }
        return s;
    }

    // ------------------------------------------------------------------ PUBLIC

    /** Final-size image (about px x px) of an animal facing right. frame 0 or 1. */
    public static BufferedImage animal(AnimalType type, int px, int frame) {
        int c = Math.max(8, Math.round(px / (float) PIXEL));
        BufferedImage small = new BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.scale(c, c);
        if (type == AnimalType.SNAKE) {
            drawSnake(g, c, frame);
        } else {
            drawQuadruped(g, spec(type), c, frame);
        }
        g.dispose();
        return finish(small);
    }

    /** The shaman: frame "walk0", "walk1" or "attack", facing right. */
    public static BufferedImage shaman(String frame, int px) {
        int c = Math.max(12, Math.round(px / (float) PIXEL));
        BufferedImage small = new BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.scale(c, c);
        drawShaman(g, c, frame);
        g.dispose();
        return finish(small);
    }

    // ------------------------------------------------------------------ HELPERS

    private static Color col(int rgb) {
        return new Color(rgb);
    }

    /** At least one canvas pixel wide (in normalized units). */
    private static double px1(double v, int c) {
        return Math.max(v, 1.0 / c);
    }

    private static void ellipse(Graphics2D g, double cx, double cy, double rx, double ry, int rgb, int c) {
        g.setColor(col(rgb));
        rx = px1(rx, c);
        ry = px1(ry, c);
        g.fill(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
    }

    private static void rect(Graphics2D g, double x, double y, double w, double h, int rgb, int c) {
        g.setColor(col(rgb));
        g.fill(new Rectangle2D.Double(x, y, px1(w, c), px1(h, c)));
    }

    private static void poly(Graphics2D g, int rgb, double... pts) {
        Path2D p = new Path2D.Double();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) {
            p.lineTo(pts[i], pts[i + 1]);
        }
        p.closePath();
        g.setColor(col(rgb));
        g.fill(p);
    }

    private static void line(Graphics2D g, double x0, double y0, double x1, double y1, double width, int rgb, int c) {
        g.setColor(col(rgb));
        g.setStroke(new BasicStroke((float) px1(width, c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x0, y0, x1, y1));
    }

    private static void dot(Graphics2D g, double x, double y, int rgb, int c) {
        g.setColor(col(rgb));
        int ix = (int) (x * c), iy = (int) (y * c);
        g.fill(new Rectangle2D.Double(ix / (double) c, iy / (double) c, 1.0 / c, 1.0 / c));
    }

    private static int darken(int rgb, double k) {
        int r = (int) (((rgb >> 16) & 255) * k), gg = (int) (((rgb >> 8) & 255) * k), b = (int) ((rgb & 255) * k);
        return (r << 16) | (gg << 8) | b;
    }

    /** Outline (darker shade of the neighbour) then scale x3. */
    private static BufferedImage finish(BufferedImage small) {
        int w = small.getWidth(), h = small.getHeight();
        BufferedImage outlined = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = small.getRGB(x, y);
                if ((argb >>> 24) > 0) {
                    outlined.setRGB(x, y, argb | 0xFF000000);
                    continue;
                }
                for (int[] d : dirs) {
                    int nx = x + d[0], ny = y + d[1];
                    if (nx >= 0 && ny >= 0 && nx < w && ny < h && (small.getRGB(nx, ny) >>> 24) > 0) {
                        outlined.setRGB(x, y, 0xFF000000 | darken(small.getRGB(nx, ny) & 0xFFFFFF, 0.35));
                        break;
                    }
                }
            }
        }
        BufferedImage big = Assets.createImage(w * PIXEL, h * PIXEL, true);
        Graphics2D g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(outlined, 0, 0, w * PIXEL, h * PIXEL, null);
        g.dispose();
        return big;
    }

    // ------------------------------------------------------------------ QUADRUPEDS

    private static void drawQuadruped(Graphics2D g, Spec s, int c, int frame) {
        double ground = 0.97;
        double step = frame == 1 ? 0.05 : 0;
        int legCol = s.legColor >= 0 ? s.legColor : s.main;
        int farLeg = darken(legCol, 0.75);
        double legTop = s.bodyY;
        double bx = s.bodyX;

        // Tail (behind)
        double tx = bx - s.bodyRX * 0.95, ty = s.bodyY - s.bodyRY * 0.3;
        switch (s.tail) {
            case THIN -> {
                line(g, tx, ty + 0.03, tx - 0.12, ty - 0.02 + step * 0.4, 0.035, darken(s.main, 0.9), c);
                line(g, tx - 0.12, ty - 0.02 + step * 0.4, tx - 0.22, ty + 0.06, 0.03, darken(s.main, 0.9), c);
            }
            case BUSHY -> {
                ellipse(g, tx - 0.09, ty - 0.03 + step * 0.3, 0.13, 0.07, s.main, c);
                if (s.tailTip >= 0) {
                    ellipse(g, tx - 0.18, ty - 0.05 + step * 0.3, 0.05, 0.05, s.tailTip, c);
                }
            }
            case UP -> {
                line(g, tx + 0.02, ty, tx - 0.06, ty - 0.12, 0.05, s.main, c);
                line(g, tx - 0.06, ty - 0.12, tx - 0.04, ty - 0.22 + step * 0.3, 0.05, s.main, c);
            }
            case PUFF -> ellipse(g, tx, ty, 0.06, 0.06, s.tailTip >= 0 ? s.tailTip : s.light, c);
            case SHORT -> line(g, tx + 0.02, ty, tx - 0.05, ty - 0.04, 0.04, s.dark, c);
        }

        // Far legs
        if (!s.sitting) {
            rect(g, bx - s.bodyRX * 0.45 + step - s.legW / 2, legTop, s.legW, ground - legTop - 0.01, farLeg, c);
            rect(g, bx + s.bodyRX * 0.45 - step - s.legW / 2, legTop, s.legW, ground - legTop - 0.01, farLeg, c);
        }

        // Body with lighter belly
        ellipse(g, bx, s.bodyY, s.bodyRX, s.bodyRY, s.main, c);
        ellipse(g, bx + 0.02, s.bodyY + s.bodyRY * 0.45, s.bodyRX * 0.7, s.bodyRY * 0.45, s.light, c);
        if (s.stripe) {
            ellipse(g, bx, s.bodyY - s.bodyRY * 0.6, s.bodyRX * 0.75, s.bodyRY * 0.3, s.dark, c);
        }
        if (s.spots) {
            for (int i = 0; i < 4; i++) {
                dot(g, bx - s.bodyRX * 0.5 + i * s.bodyRX * 0.35, s.bodyY - s.bodyRY * 0.35 + (i % 2) * 0.03, s.light, c);
            }
        }
        if (s.mane) {
            for (int i = 0; i < 6; i++) {
                double mx = bx - s.bodyRX * 0.6 + i * s.bodyRX * 0.28;
                poly(g, s.dark, mx - 0.03, s.bodyY - s.bodyRY * 0.7, mx, s.bodyY - s.bodyRY * 1.25, mx + 0.03, s.bodyY - s.bodyRY * 0.7);
            }
        }

        // Near legs (or big hind leg when sitting)
        if (s.sitting) {
            ellipse(g, bx - s.bodyRX * 0.35, s.bodyY + s.bodyRY * 0.35, s.bodyRX * 0.55, s.bodyRY * 0.65, darken(s.main, 0.92), c);
            rect(g, bx - s.bodyRX * 0.7, ground - 0.05, s.bodyRX * 0.9 + step, 0.05, s.light, c);
            rect(g, bx + s.bodyRX * 0.55 - step, s.bodyY, s.legW, ground - s.bodyY - 0.01, s.main, c);
        } else {
            rect(g, bx - s.bodyRX * 0.65 - step - s.legW / 2, legTop, s.legW, ground - legTop - (frame == 1 ? 0.03 : 0), legCol, c);
            rect(g, bx + s.bodyRX * 0.65 + step - s.legW / 2, legTop, s.legW, ground - legTop - (frame == 1 ? 0.0 : 0.03), legCol, c);
        }

        // Neck
        if (s.neck) {
            line(g, bx + s.bodyRX * 0.55, s.bodyY - s.bodyRY * 0.2, s.headX - 0.02, s.headY + 0.02, s.headR * 1.3, s.main, c);
        }

        // Ears (behind the head outline)
        double hx = s.headX, hy = s.headY, hr = s.headR;
        switch (s.ears) {
            case POINTY -> {
                poly(g, s.main, hx - hr * 0.7, hy - hr * 0.4, hx - hr * 0.5, hy - hr * 1.6, hx - hr * 0.05, hy - hr * 0.7);
                poly(g, s.dark, hx - hr * 0.55, hy - hr * 0.6, hx - hr * 0.48, hy - hr * 1.25, hx - hr * 0.25, hy - hr * 0.7);
            }
            case ROUND -> {
                ellipse(g, hx - hr * 0.45, hy - hr * 0.85, hr * 0.42, hr * 0.42, s.main, c);
                ellipse(g, hx - hr * 0.45, hy - hr * 0.85, hr * 0.2, hr * 0.2, s.snoutColor >= 0 && s.neck ? s.dark : 0xE8A0A0, c);
            }
            case LONG -> {
                double lift = frame == 1 ? 0.02 : 0;
                ellipse(g, hx - hr * 0.55, hy - hr * 1.9 - lift, hr * 0.28, hr * 1.1, s.main, c);
                ellipse(g, hx - hr * 0.55, hy - hr * 1.9 - lift, hr * 0.12, hr * 0.8, 0xE8B0B0, c);
                ellipse(g, hx - hr * 0.05, hy - hr * 1.8 - lift, hr * 0.26, hr * 1.0, darken(s.main, 0.9), c);
            }
            case FLOP -> ellipse(g, hx - hr * 0.55, hy + hr * 0.1, hr * 0.32, hr * 0.75, s.dark, c);
        }

        // Head, snout, eye
        ellipse(g, hx, hy, hr, hr * 0.92, s.main, c);
        if (s.snout > 0.04) {
            ellipse(g, hx + hr * 0.6 + s.snout * 0.5, hy + hr * 0.25, s.snout * 0.75, hr * 0.42, s.main, c);
            ellipse(g, hx + hr * 0.45 + s.snout * 0.5, hy + hr * 0.45, s.snout * 0.7, hr * 0.25, s.light, c);
        }
        if (s.snoutColor >= 0) {
            dot(g, hx + hr * 0.75 + s.snout, hy + hr * 0.1, s.snoutColor, c);
        }
        dot(g, hx + hr * 0.35, hy - hr * 0.25, 0x101010, c);
        if (c >= 24) {
            dot(g, hx + hr * 0.35 - 1.0 / c, hy - hr * 0.25 - 1.0 / c, 0xFFFFFF, c);
        }

        if (s.tusks) {
            poly(g, 0xF4EEDC, hx + hr * 0.7, hy + hr * 0.55, hx + hr * 0.95, hy + hr * 0.15, hx + hr * 1.0, hy + hr * 0.6);
        }
        if (s.antlers) {
            int a = 0x8A6440;
            line(g, hx - hr * 0.2, hy - hr * 0.7, hx - hr * 0.6, hy - hr * 2.4, 0.03, a, c);
            line(g, hx - hr * 0.45, hy - hr * 1.7, hx - hr * 1.3, hy - hr * 2.2, 0.03, a, c);
            line(g, hx + hr * 0.2, hy - hr * 0.7, hx + hr * 0.6, hy - hr * 2.4, 0.03, a, c);
            line(g, hx + hr * 0.45, hy - hr * 1.7, hx + hr * 1.2, hy - hr * 2.1, 0.03, a, c);
        }
    }

    // ------------------------------------------------------------------ SNAKE

    private static void drawSnake(Graphics2D g, int c, int frame) {
        int scale = 0x4C9A3C, belly = 0xC8D27A, dark = 0x2E6A24;
        double phase = frame == 1 ? Math.PI * 0.5 : 0;
        Path2D body = new Path2D.Double();
        for (int i = 0; i <= 20; i++) {
            double t = i / 20.0;
            double x = 0.08 + t * 0.68;
            double y = 0.86 + Math.sin(t * Math.PI * 2.2 + phase) * 0.06 * (1 - t * 0.5) - t * 0.08;
            if (i == 0) {
                body.moveTo(x, y);
            } else {
                body.lineTo(x, y);
            }
        }
        g.setStroke(new BasicStroke((float) px1(0.11, c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(col(scale));
        g.draw(body);
        g.setStroke(new BasicStroke((float) px1(0.035, c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(col(dark));
        g.draw(body);
        // Raised neck and head
        line(g, 0.74, 0.74, 0.80, 0.58, 0.10, scale, c);
        ellipse(g, 0.84, 0.54, 0.10, 0.07, scale, c);
        ellipse(g, 0.85, 0.58, 0.07, 0.03, belly, c);
        dot(g, 0.87, 0.51, 0xF0E040, c);
        line(g, 0.94, 0.56, 0.99, 0.56 + (frame == 1 ? 0.02 : 0), 0.02, 0xD03030, c);
    }

    // ------------------------------------------------------------------ SHAMAN

    private static void drawShaman(Graphics2D g, int c, String frame) {
        boolean attack = frame.equals("attack");
        boolean walk1 = frame.equals("walk1");
        int skin = 0xC98E62, robe = 0x2F6E6A, robeDark = 0x1F4C4A, sash = 0xD9732B, fur = 0xD8CBB0;
        int hood = 0x5A3A26, wood = 0x7A5230, orb = 0x7FE0FF, feather = 0xC8352E, bone = 0xEDE6D2;

        // Feet
        double fShift = walk1 ? 0.05 : 0;
        rect(g, 0.38 + fShift, 0.90, 0.09, 0.06, 0x3A2A1E, c);
        rect(g, 0.53 - fShift, 0.90, 0.09, 0.06, 0x3A2A1E, c);

        // Staff (behind the arm), tilted forward when attacking
        double sx0 = attack ? 0.62 : 0.74, sy0 = 0.95;
        double sx1 = attack ? 0.96 : 0.78, sy1 = attack ? 0.22 : 0.10;
        line(g, sx0, sy0, sx1, sy1, 0.045, wood, c);
        ellipse(g, sx1, sy1, attack ? 0.075 : 0.06, attack ? 0.075 : 0.06, orb, c);
        if (attack) {
            ellipse(g, sx1, sy1, 0.03, 0.03, 0xFFFFFF, c);
        }
        line(g, sx1 - 0.03, sy1 + 0.05, sx1 - 0.08, sy1 + 0.13, 0.03, feather, c);

        // Robe
        poly(g, robe, 0.36, 0.42, 0.64, 0.42, 0.70, 0.91, 0.30, 0.91);
        poly(g, robeDark, 0.30, 0.91, 0.36, 0.60, 0.42, 0.91);
        rect(g, 0.36, 0.60, 0.29, 0.05, sash, c);
        // Necklace of bones
        for (int i = 0; i < 4; i++) {
            dot(g, 0.42 + i * 0.05, 0.47 + (i == 1 || i == 2 ? 0.02 : 0), bone, c);
        }
        // Fur collar
        ellipse(g, 0.50, 0.42, 0.17, 0.05, fur, c);

        // Arm holding the staff
        double hx = attack ? 0.70 : 0.72, hy = attack ? 0.55 : 0.60;
        line(g, 0.58, 0.46, hx, hy, 0.08, robe, c);
        ellipse(g, hx + 0.02, hy, 0.04, 0.04, skin, c);

        // Head under a hood with a headdress
        ellipse(g, 0.50, 0.30, 0.14, 0.14, hood, c);
        ellipse(g, 0.54, 0.31, 0.09, 0.10, skin, c);
        rect(g, 0.53, 0.33, 0.08, 0.02, 0xB03A2A, c);     // war paint
        dot(g, 0.58, 0.29, 0x101010, c);
        // Antlers / feathers headdress
        line(g, 0.44, 0.20, 0.36, 0.06, 0.035, bone, c);
        line(g, 0.40, 0.12, 0.31, 0.10, 0.03, bone, c);
        line(g, 0.53, 0.18, 0.58, 0.04, 0.035, bone, c);
        line(g, 0.56, 0.10, 0.65, 0.07, 0.03, bone, c);
        line(g, 0.47, 0.18, 0.47, 0.06, 0.04, feather, c);
    }
}
