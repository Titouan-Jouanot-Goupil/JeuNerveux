package com.example.app.game;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Pixel-art sprites drawn from parametric shapes, driven by creatures.csv (body plan, colors, features).
 * Each sprite is drawn without anti-aliasing on a small canvas (1/3 of the final size), outlined
 * automatically, then scaled x3 with nearest neighbour: the same chunky pixels as the 16 px tiles,
 * and crisp at any size (elites and bosses are re-drawn bigger, not stretched).
 * Sprites face right; the caller mirrors them. Two frames make the walk / flap / wobble cycle.
 * Body plans: quadruped, bird, insect, spider, scorpion, serpent, slime, biped, hopper, wisp, drake, dragon.
 */
public final class PixelSprites {

    public static final int PIXEL = 3;
    private static final double GROUND = 0.97;
    private static final int GOLD = 0xF2C230, BLACK = 0x101010, WHITE = 0xFFFFFF;

    private PixelSprites() {
    }

    // ------------------------------------------------------------------ PUBLIC

    /** Final-size image (about px x px) of a creature facing right. frame 0 or 1. */
    public static BufferedImage animal(AnimalType type, int px, int frame) {
        int c = Math.max(8, Math.round(px / (float) PIXEL));
        BufferedImage small = new BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.scale(c, c);
        Look k = new Look(type, c, frame);
        switch (type.body) {
            case "bird" -> drawBird(g, k);
            case "insect" -> drawInsect(g, k);
            case "spider" -> drawSpider(g, k);
            case "scorpion" -> drawScorpion(g, k);
            case "serpent" -> drawSerpent(g, k);
            case "slime" -> drawSlime(g, k);
            case "biped" -> drawBiped(g, k);
            case "hopper" -> drawHopper(g, k);
            case "wisp" -> drawWisp(g, k);
            case "drake" -> drawDrake(g, k, false);
            case "dragon" -> drawDrake(g, k, true);
            case "phoenix" -> drawPhoenix(g, k);
            default -> drawQuadruped(g, k);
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

    /** Everything a drawing needs about the creature. */
    private static final class Look {
        final AnimalType t;
        final int c, frame;
        final int main, light, dark, accent;

        Look(AnimalType t, int c, int frame) {
            this.t = t;
            this.c = c;
            this.frame = frame;
            main = t.main;
            light = t.light;
            dark = t.dark;
            accent = t.accent;
        }

        boolean has(String f) {
            return t.has(f);
        }

        boolean f1() {
            return frame == 1;
        }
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

    private static void curve(Graphics2D g, double width, int rgb, int c, double... pts) {
        Path2D p = new Path2D.Double();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 3 < pts.length + 2 && i + 1 < pts.length; i += 4) {
            if (i + 3 < pts.length) {
                p.quadTo(pts[i], pts[i + 1], pts[i + 2], pts[i + 3]);
            }
        }
        g.setColor(col(rgb));
        g.setStroke(new BasicStroke((float) px1(width, c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
    }

    private static void dot(Graphics2D g, double x, double y, int rgb, int c) {
        g.setColor(col(rgb));
        int ix = (int) (x * c), iy = (int) (y * c);
        g.fill(new Rectangle2D.Double(ix / (double) c, iy / (double) c, 1.0 / c, 1.0 / c));
    }

    private static void eye(Graphics2D g, double x, double y, Look k, boolean big) {
        int eyeColor = k.has("glow_eyes") ? k.accent : BLACK;
        if (big || k.has("big_eyes")) {
            ellipse(g, x, y, 0.035, 0.035, k.has("glow_eyes") ? k.accent : 0xF0E060, k.c);
            dot(g, x, y, BLACK, k.c);
        } else {
            dot(g, x, y, eyeColor, k.c);
            if (k.c >= 24 && !k.has("glow_eyes")) {
                dot(g, x - 1.0 / k.c, y - 1.0 / k.c, WHITE, k.c);
            }
        }
    }

    private static void crown(Graphics2D g, double cx, double top, double w, Look k) {
        poly(g, GOLD, cx - w, top, cx - w, top - w * 0.9, cx - w * 0.5, top - w * 0.45, cx, top - w,
                cx + w * 0.5, top - w * 0.45, cx + w, top - w * 0.9, cx + w, top);
    }

    private static void flames(Graphics2D g, double cx, double y, double w, Look k) {
        for (int i = 0; i < 3; i++) {
            double x = cx - w + i * w;
            double h = w * (1.4 + ((i + k.frame) % 2) * 0.6);
            poly(g, i == 1 ? 0xFFD060 : 0xF06020, x - w * 0.45, y, x, y - h, x + w * 0.45, y);
        }
    }

    private static int darken(int rgb, double k) {
        int r = (int) (((rgb >> 16) & 255) * k), gg = (int) (((rgb >> 8) & 255) * k), b = (int) ((rgb & 255) * k);
        return (r << 16) | (gg << 8) | b;
    }

    /** Outline (darker shade of the neighbour) then scale x3. */
    static BufferedImage finish(BufferedImage small) {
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

    /** A quadruped's measures (shares of the picture): body centre and radii, head centre and radius, snout, legs, the step of its walk. */
    private record Beast(double bx, double by, double brx, double bry, double hx, double hy, double hr, double snout,
            double legW, double step,
                         boolean shortLegs, boolean sitting) {
        static Beast of(Look k) {
            boolean shortLegs = k.has("short_legs"), sitting = k.has("sitting"), furry = k.has("hump") || k.has("fur");
            double bx = 0.44, by = shortLegs ? 0.74 : (k.has("long_legs") ? 0.52 : 0.62);
            double brx = shortLegs ? 0.31 : 0.30, bry = shortLegs ? 0.18 : 0.15;
            if (furry) {
                brx = 0.34;
                bry = 0.19;
                by -= 0.02;
            }
            if (sitting) {
                bx = 0.42;
                by = 0.72;
                brx = 0.25;
                bry = 0.21;
            }
            double hx = shortLegs ? 0.73 : 0.76, hy = shortLegs ? 0.66 : by - 0.16, hr = shortLegs ? 0.16 : 0.14;
            if (sitting) {
                hx = 0.64;
                hy = 0.50;
            }
            if (k.has("neck_long")) {
                hx = 0.79;
                hy = by - 0.30;
                hr = 0.11;
            }
            double snout = k.has("snout_long") ? 0.11 : (shortLegs ? 0.08 : 0.05);
            return new Beast(bx, by, brx, bry, hx, hy, hr, snout, brx > 0.33 ? 0.08 : 0.06, k.f1() ? 0.05 : 0, shortLegs, sitting);
        }

        double legLen() {
            return GROUND - by;
        }
    }

    private static void drawQuadruped(Graphics2D g, Look k) {
        Beast b = Beast.of(k);
        int legCol = k.has("socks") ? 0x3A2A20 : k.main;
        beastTail(g, k, b);
        if (!b.sitting) {
            rect(g, b.bx - b.brx * 0.45 + b.step - b.legW / 2, b.by, b.legW, b.legLen() - 0.01, darken(legCol, 0.75), k.c);
            rect(g, b.bx + b.brx * 0.45 - b.step - b.legW / 2, b.by, b.legW, b.legLen() - 0.01, darken(legCol, 0.75), k.c);
        }
        beastBody(g, k, b);
        beastBack(g, k, b);
        nearLegs(g, k, b, legCol);
        if (!b.shortLegs) {
            line(g, b.bx + b.brx * 0.55, b.by - b.bry * 0.2, b.hx - 0.02, b.hy + 0.02, b.hr * 1.3, k.main, k.c);
        }
        beastEars(g, k, b.hx, b.hy, b.hr);
        beastFace(g, k, b.hx, b.hy, b.hr, b.snout);
        beastHeadgear(g, k, b.hx, b.hy, b.hr);
    }

    private static void beastTail(Graphics2D g, Look k, Beast b) {
        int c = k.c;
        double tx = b.bx - b.brx * 0.95, ty = b.by - b.bry * 0.3, step = b.step;
        if (k.has("tail_thin")) {
            line(g, tx, ty + 0.03, tx - 0.12, ty - 0.02 + step * 0.4, 0.035, darken(k.main, 0.9), c);
            line(g, tx - 0.12, ty - 0.02 + step * 0.4, tx - 0.22, ty + 0.06, 0.03, darken(k.main, 0.9), c);
        } else if (k.has("tail_bushy")) {
            ellipse(g, tx - 0.09, ty - 0.03 + step * 0.3, 0.13, 0.07, k.main, c);
            ellipse(g, tx - 0.18, ty - 0.05 + step * 0.3, 0.05, 0.05, k.light, c);
        } else if (k.has("tail_up")) {
            line(g, tx + 0.02, ty, tx - 0.06, ty - 0.12, 0.05, k.main, c);
            line(g, tx - 0.06, ty - 0.12, tx - 0.04, ty - 0.22 + step * 0.3, 0.05, k.main, c);
        } else if (k.has("tail_puff")) {
            ellipse(g, tx, ty, 0.06, 0.06, WHITE, c);
        } else if (k.has("tail_long")) {
            poly(g, k.main, tx + 0.04, ty - 0.04, tx + 0.04, ty + 0.06, tx - 0.26, ty + 0.12 + step * 0.4);
        } else {
            line(g, tx + 0.02, ty, tx - 0.05, ty - 0.04, 0.04, k.dark, c);
        }
    }

    /** The body and the belly, with a hump or fur. */
    private static void beastBody(Graphics2D g, Look k, Beast b) {
        ellipse(g, b.bx, b.by, b.brx, b.bry, k.main, k.c);
        ellipse(g, b.bx + 0.02, b.by + b.bry * 0.45, b.brx * 0.7, b.bry * 0.45, k.light, k.c);
        if (k.has("hump")) {
            ellipse(g, b.bx - 0.02, b.by - b.bry * 0.8, b.brx * 0.45, b.bry * 0.55, k.main, k.c);
        }
        if (k.has("fur")) {
            for (int i = 0; i < 7; i++) {
                double fx = b.bx - b.brx * 0.8 + i * b.brx * 0.27;
                poly(g, k.main, fx - 0.03, b.by - b.bry * 0.8, fx, b.by - b.bry * 1.15, fx + 0.03, b.by - b.bry * 0.8);
            }
        }
    }

    /** What its back carries: a stripe, spots, scales, a mane, spikes, flames. */
    private static void beastBack(Graphics2D g, Look k, Beast b) {
        int c = k.c;
        double bx = b.bx, by = b.by, brx = b.brx, bry = b.bry;
        if (k.has("stripe")) {
            ellipse(g, bx, by - bry * 0.6, brx * 0.75, bry * 0.3, k.dark, c);
        }
        for (int i = 0; k.has("spots") && i < 4; i++) {
            dot(g, bx - brx * 0.5 + i * brx * 0.35, by - bry * 0.35 + (i % 2) * 0.03, k.dark, c);
        }
        for (int i = 0; k.has("scales") && i < 5; i++) {
            dot(g, bx - brx * 0.6 + i * brx * 0.3, by - bry * 0.2 + (i % 2) * 0.04, k.dark, c);
        }
        for (int i = 0; k.has("mane") && i < 6; i++) {
            double mx = bx - brx * 0.6 + i * brx * 0.28;
            poly(g, k.dark, mx - 0.03, by - bry * 0.7, mx, by - bry * 1.25, mx + 0.03, by - bry * 0.7);
        }
        for (int i = 0; k.has("spikes") && i < 9; i++) {
            double sx = bx - brx * 0.85 + i * brx * 0.21, top = by - bry * (0.9 + 0.35 * Math.sin(i * 0.8 + 1));
            line(g, sx, by - bry * 0.4, sx - 0.02, top - 0.06, 0.035, k.dark, c);
        }
        if (k.has("fire")) {
            flames(g, bx, by - bry * 0.8, 0.06, k);
        }
    }

    /** The near legs, or the big hind leg when it sits. */
    private static void nearLegs(Graphics2D g, Look k, Beast b, int legCol) {
        int c = k.c;
        double bx = b.bx, by = b.by, brx = b.brx, step = b.step, legW = b.legW, legLen = b.legLen();
        if (b.sitting) {
            ellipse(g, bx - brx * 0.35, by + b.bry * 0.35, brx * 0.55, b.bry * 0.65, darken(k.main, 0.92), c);
            rect(g, bx - brx * 0.7, GROUND - 0.05, brx * 0.9 + step, 0.05, k.light, c);
            rect(g, bx + brx * 0.55 - step, by, legW, legLen - 0.01, k.main, c);
            return;
        }
        rect(g, bx - brx * 0.65 - step - legW / 2, by, legW, legLen - (k.f1() ? 0.03 : 0), legCol, c);
        rect(g, bx + brx * 0.65 + step - legW / 2, by, legW, legLen - (k.f1() ? 0.0 : 0.03), legCol, c);
        if (k.has("claws")) {
            dot(g, bx - brx * 0.65 - step + legW / 2, GROUND - 0.02, k.light, c);
            dot(g, bx + brx * 0.65 + step + legW / 2, GROUND - 0.02, k.light, c);
        }
    }

    private static void beastEars(Graphics2D g, Look k, double hx, double hy, double hr) {
        int c = k.c;
        if (k.has("ears_pointy") || k.has("ears_big")) {
            double big = k.has("ears_big") ? 1.5 : 1.0;
            poly(g, k.main, hx - hr * 0.7, hy - hr * 0.4, hx - hr * 0.5, hy - hr * 1.6 * big, hx - hr * 0.05, hy - hr * 0.7);
            poly(g, k.dark, hx - hr * 0.55, hy - hr * 0.6, hx - hr * 0.48, hy - hr * 1.25 * big, hx - hr * 0.25, hy - hr * 0.7);
        } else if (k.has("ears_round")) {
            ellipse(g, hx - hr * 0.45, hy - hr * 0.85, hr * 0.42, hr * 0.42, k.main, c);
            ellipse(g, hx - hr * 0.45, hy - hr * 0.85, hr * 0.2, hr * 0.2, k.accent, c);
        } else if (k.has("ears_long")) {
            double lift = k.f1() ? 0.02 : 0;
            ellipse(g, hx - hr * 0.55, hy - hr * 1.9 - lift, hr * 0.28, hr * 1.1, k.main, c);
            ellipse(g, hx - hr * 0.55, hy - hr * 1.9 - lift, hr * 0.12, hr * 0.8, k.accent, c);
            ellipse(g, hx - hr * 0.05, hy - hr * 1.8 - lift, hr * 0.26, hr * 1.0, darken(k.main, 0.9), c);
        } else if (k.has("ears_flop")) {
            ellipse(g, hx - hr * 0.55, hy + hr * 0.1, hr * 0.32, hr * 0.75, k.dark, c);
        }
    }

    /** Head, snout, eye, and what hangs from its mouth. */
    private static void beastFace(Graphics2D g, Look k, double hx, double hy, double hr, double snout) {
        int c = k.c;
        ellipse(g, hx, hy, hr, hr * 0.92, k.main, c);
        if (k.has("stripe_head")) {
            line(g, hx - hr * 0.6, hy - hr * 0.5, hx + hr * 0.8, hy - hr * 0.1, 0.03, WHITE, c);
        }
        ellipse(g, hx + hr * 0.6 + snout * 0.5, hy + hr * 0.25, snout * 0.75, hr * 0.42, k.main, c);
        ellipse(g, hx + hr * 0.45 + snout * 0.5, hy + hr * 0.45, snout * 0.7, hr * 0.25, k.light, c);
        dot(g, hx + hr * 0.75 + snout, hy + hr * 0.1, k.accent == k.light ? k.dark : k.accent, c);
        eye(g, hx + hr * 0.35, hy - hr * 0.25, k, false);
        if (k.has("beard")) {
            poly(g, k.light, hx + hr * 0.3, hy + hr * 0.6, hx + hr * 0.6, hy + hr * 0.6, hx + hr * 0.45, hy + hr * 1.4);
        }
        if (k.has("tusks")) {
            poly(g, 0xF4EEDC, hx + hr * 0.7, hy + hr * 0.55, hx + hr * 1.05, hy + hr * 0.15, hx + hr * 1.0, hy + hr * 0.7);
        }
        if (k.has("trunk")) {
            curve(g, 0.06, k.main, c, hx + hr * 0.8, hy + hr * 0.2, hx + hr * 1.6, hy + hr * 0.9, hx + hr * 1.1,
                    hy + hr * 2.2 + (k.f1() ? 0.02 : 0));
        }
    }

    private static void beastHeadgear(Graphics2D g, Look k, double hx, double hy, double hr) {
        int c = k.c;
        if (k.has("antlers")) {
            int a = 0x8A6440;
            line(g, hx - hr * 0.2, hy - hr * 0.7, hx - hr * 0.6, hy - hr * 2.4, 0.03, a, c);
            line(g, hx - hr * 0.45, hy - hr * 1.7, hx - hr * 1.3, hy - hr * 2.2, 0.03, a, c);
            line(g, hx + hr * 0.2, hy - hr * 0.7, hx + hr * 0.6, hy - hr * 2.4, 0.03, a, c);
            line(g, hx + hr * 0.45, hy - hr * 1.7, hx + hr * 1.2, hy - hr * 2.1, 0.03, a, c);
        }
        if (k.has("horns")) {
            curve(g, 0.045, 0xE8DCC0, c, hx - hr * 0.2, hy - hr * 0.6, hx - hr * 1.2, hy - hr * 1.6, hx - hr * 0.6, hy + hr * 0.2);
        }
        if (k.has("crown")) {
            crown(g, hx, hy - hr * 0.9, hr * 0.6, k);
        }
    }

    // ------------------------------------------------------------------ BIRDS (and bats, penguins)

    private static void drawBird(Graphics2D g, Look k) {
        int c = k.c;
        if (k.has("penguin")) {
            double sway = k.f1() ? 0.02 : 0;
            ellipse(g, 0.5 + sway, 0.62, 0.2, 0.3, k.main, c);
            ellipse(g, 0.55 + sway, 0.66, 0.13, 0.24, k.light, c);
            ellipse(g, 0.55 + sway, 0.34, 0.13, 0.12, k.main, c);
            poly(g, k.accent, 0.66 + sway, 0.33, 0.78 + sway, 0.36, 0.66 + sway, 0.39);
            eye(g, 0.6 + sway, 0.31, k, false);
            ellipse(g, 0.36 + sway, 0.6, 0.05, 0.14, k.dark, c);
            rect(g, 0.42, GROUND - 0.04, 0.08, 0.04, k.accent, c);
            rect(g, 0.56, GROUND - 0.04, 0.08, 0.04, k.accent, c);
            return;
        }
        boolean up = !k.f1();
        if (k.has("bat")) {
            double wy = up ? 0.25 : 0.55;
            poly(g, k.dark, 0.5, 0.5, 0.08, wy, 0.2, wy + 0.1, 0.3, wy + 0.04, 0.42, wy + 0.12);
            poly(g, k.dark, 0.5, 0.5, 0.92, wy, 0.8, wy + 0.1, 0.7, wy + 0.04, 0.58, wy + 0.12);
            ellipse(g, 0.5, 0.52, 0.1, 0.12, k.main, c);
            poly(g, k.main, 0.43, 0.42, 0.45, 0.3, 0.49, 0.42);
            poly(g, k.main, 0.51, 0.42, 0.55, 0.3, 0.57, 0.42);
            dot(g, 0.47, 0.48, k.accent, c);
            dot(g, 0.53, 0.48, k.accent, c);
            return;
        }
        double by = 0.55;
        // tail feathers
        poly(g, k.dark, 0.26, by - 0.02, 0.06, by - 0.08 + (up ? 0 : 0.03), 0.08, by + 0.06, 0.26, by + 0.06);
        if (k.has("fire")) {
            flames(g, 0.14, by + 0.04, 0.05, k);
        }
        // legs
        double legLen = k.has("long_legs") ? 0.32 : 0.14;
        line(g, 0.42, by + 0.12, 0.40, Math.min(GROUND, by + 0.12 + legLen), 0.025, k.accent, c);
        line(g, 0.5, by + 0.12, 0.52, Math.min(GROUND, by + 0.12 + legLen), 0.025, k.accent, c);
        // body
        ellipse(g, 0.45, by, 0.22, 0.15, k.main, c);
        ellipse(g, 0.48, by + 0.05, 0.15, 0.09, k.light, c);
        // head
        double hx = 0.68, hy = by - 0.13, hr = 0.11;
        int headColor = k.has("white_head") ? WHITE : (k.has("bald") ? 0xE8A0A0 : k.main);
        ellipse(g, hx, hy, hr, hr, headColor, c);
        if (k.has("crest")) {
            poly(g, k.accent, hx - 0.06, hy - hr * 0.7, hx - 0.02, hy - hr * 2.0, hx + 0.03, hy - hr * 0.8);
        }
        if (k.has("long_beak")) {
            poly(g, k.accent, hx + hr * 0.8, hy - 0.02, hx + hr * 3.0, hy + 0.01, hx + hr * 0.8, hy + 0.04);
        } else if (k.has("hooked_beak")) {
            poly(g, k.accent, hx + hr * 0.8, hy - 0.03, hx + hr * 1.7, hy, hx + hr * 1.5, hy + 0.05, hx + hr * 0.8, hy + 0.03);
        } else {
            poly(g, k.accent, hx + hr * 0.8, hy - 0.02, hx + hr * 1.6, hy + 0.01, hx + hr * 0.8, hy + 0.03);
        }
        eye(g, hx + hr * 0.3, hy - hr * 0.2, k, k.has("big_eyes"));
        // wing (flaps)
        if (up) {
            poly(g, k.dark, 0.36, by - 0.04, 0.5, by - 0.04, 0.3, by - 0.38);
        } else {
            poly(g, k.dark, 0.34, by - 0.02, 0.56, by - 0.02, 0.36, by + 0.16);
        }
    }

    // ------------------------------------------------------------------ INSECTS, SPIDERS, SCORPIONS

    private static void drawInsect(Graphics2D g, Look k) {
        int c = k.c;
        boolean flying = k.has("wings_bug");
        double lift = flying ? (k.f1() ? 0.1 : 0.14) : 0;
        double by = 0.74 - lift;
        // legs
        for (int i = 0; i < 3; i++) {
            double lx = 0.42 + i * 0.1, off = ((i + k.frame) % 2 == 0) ? 0.03 : -0.03;
            line(g, lx, by + 0.04, lx + off, Math.min(GROUND, by + 0.18), 0.025, k.dark, c);
        }
        if (flying) {
            double wy = k.f1() ? by - 0.2 : by - 0.12;
            ellipse(g, 0.42, wy, 0.12, 0.08, 0xE8F4FF, c);
            ellipse(g, 0.54, wy - 0.02, 0.1, 0.07, 0xD0E8FF, c);
        }
        // abdomen, thorax, head
        ellipse(g, 0.36, by, 0.2, 0.13, k.main, c);
        if (k.has("stripes")) {
            for (int i = 0; i < 3; i++) {
                rect(g, 0.24 + i * 0.08, by - 0.12, 0.03, 0.24, k.dark, c);
            }
        }
        if (k.has("shell")) {
            ellipse(g, 0.34, by - 0.05, 0.12, 0.04, k.light, c);
        }
        if (k.has("stinger")) {
            poly(g, k.dark, 0.17, by - 0.02, 0.07, by + 0.01, 0.17, by + 0.04);
        }
        ellipse(g, 0.56, by - 0.02, 0.09, 0.08, k.dark, c);
        ellipse(g, 0.67, by - 0.04, 0.07, 0.07, k.dark, c);
        dot(g, 0.70, by - 0.06, k.accent == k.dark ? WHITE : k.accent, c);
        if (k.has("horn")) {
            curve(g, 0.035, k.accent, c, 0.70, by - 0.08, 0.80, by - 0.16, 0.76, by - 0.26);
        }
        if (k.has("crystals")) {
            poly(g, k.light, 0.28, by - 0.1, 0.32, by - 0.3, 0.36, by - 0.1);
            poly(g, k.accent, 0.38, by - 0.1, 0.42, by - 0.26, 0.46, by - 0.1);
        }
        if (k.has("fire")) {
            flames(g, 0.36, by - 0.1, 0.05, k);
        }
    }

    private static void drawSpider(Graphics2D g, Look k) {
        int c = k.c;
        double by = 0.66;
        // legs: 4 visible pairs, bent knees
        for (int i = 0; i < 4; i++) {
            double ax = 0.5 + i * 0.04, off = ((i + k.frame) % 2 == 0) ? 0.03 : -0.02;
            double kneeX = 0.3 + i * 0.16 + off, kneeY = by - 0.2;
            line(g, ax, by, kneeX, kneeY, 0.035, k.dark, c);
            line(g, kneeX, kneeY, kneeX + (i < 2 ? -0.06 : 0.06), GROUND - 0.01, 0.03, k.dark, c);
        }
        ellipse(g, 0.36, by - 0.04, 0.22, 0.18, k.main, c);
        if (k.has("venom")) {
            poly(g, k.accent, 0.34, by - 0.12, 0.40, by - 0.04, 0.34, by + 0.04, 0.28, by - 0.04);
        }
        if (k.has("crystals")) {
            poly(g, k.light, 0.26, by - 0.16, 0.30, by - 0.38, 0.34, by - 0.18);
            poly(g, k.light, 0.38, by - 0.18, 0.44, by - 0.36, 0.46, by - 0.14);
        }
        if (k.has("glow")) {
            dot(g, 0.3, by, k.accent, c);
            dot(g, 0.42, by - 0.08, k.accent, c);
        }
        ellipse(g, 0.62, by + 0.02, 0.11, 0.09, k.dark, c);
        dot(g, 0.68, by - 0.01, k.accent, c);
        dot(g, 0.71, by + 0.01, k.accent, c);
        line(g, 0.72, by + 0.06, 0.76, by + 0.1, 0.025, k.light, c);
        if (k.has("crown")) {
            crown(g, 0.62, by - 0.06, 0.07, k);
        }
    }

    private static void drawScorpion(Graphics2D g, Look k) {
        int c = k.c;
        double by = 0.8;
        for (int i = 0; i < 4; i++) {
            double lx = 0.36 + i * 0.09, off = ((i + k.frame) % 2 == 0) ? 0.03 : -0.03;
            line(g, lx, by, lx + off - 0.04, GROUND - 0.01, 0.025, k.dark, c);
        }
        // tail segments arcing over the back
        double[][] seg = {{0.30, 0.74}, {0.20, 0.62}, {0.18, 0.48}, {0.26, 0.36}, {0.38, 0.32}};
        for (int i = 0; i < seg.length; i++) {
            ellipse(g, seg[i][0], seg[i][1] + (k.f1() ? 0.02 : 0), 0.065 - i * 0.006, 0.06 - i * 0.006, k.main, c);
        }
        poly(g, k.accent, 0.42, 0.30, 0.5, 0.34 + (k.f1() ? 0.02 : 0), 0.42, 0.38);
        ellipse(g, 0.5, by, 0.22, 0.09, k.main, c);
        ellipse(g, 0.5, by - 0.03, 0.18, 0.04, k.light, c);
        // pincers
        line(g, 0.68, by - 0.02, 0.8, by - 0.08, 0.04, k.main, c);
        ellipse(g, 0.84, by - 0.1, 0.06, 0.05, k.main, c);
        poly(g, k.dark, 0.86, by - 0.12, 0.95, by - 0.14, 0.88, by - 0.08);
        eye(g, 0.7, by - 0.05, k, false);
    }

    // ------------------------------------------------------------------ SERPENTS (snakes, worms, hydra)

    private static void drawSerpent(Graphics2D g, Look k) {
        int c = k.c;
        double phase = k.f1() ? Math.PI * 0.5 : 0;
        if (k.has("worm")) {
            // thick segmented worm, front raised, round toothed mouth
            for (int i = 0; i < 7; i++) {
                double t = i / 6.0;
                double x = 0.12 + t * 0.6, y = 0.84 - Math.max(0, t - 0.6) * 0.6 + Math.sin(t * Math.PI * 2 + phase) * 0.03;
                double r = 0.1 + t * 0.03;
                ellipse(g, x, y, r, r * 0.9, i % 2 == 0 ? k.main : darken(k.main, 0.85), c);
            }
            ellipse(g, 0.80, 0.56, 0.12, 0.12, k.main, c);
            ellipse(g, 0.86, 0.56, 0.06, 0.07, k.dark, c);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + phase;
                dot(g, 0.86 + Math.cos(a) * 0.05, 0.56 + Math.sin(a) * 0.05, WHITE, c);
            }
            if (k.has("horns")) {
                line(g, 0.74, 0.46, 0.66, 0.32, 0.04, 0xE8DCC0, c);
                line(g, 0.82, 0.45, 0.86, 0.30, 0.04, 0xE8DCC0, c);
            }
            return;
        }
        if (k.has("multi")) {
            // hydra: body and three necks
            ellipse(g, 0.42, 0.78, 0.26, 0.15, k.main, c);
            ellipse(g, 0.44, 0.82, 0.18, 0.07, k.light, c);
            double[][] heads = {{0.58, 0.36}, {0.76, 0.46}, {0.40, 0.30}};
            for (int i = 0; i < heads.length; i++) {
                double hx = heads[i][0] + (((i + k.frame) % 2 == 0) ? 0.02 : -0.02), hy = heads[i][1];
                curve(g, 0.07, k.main, c, 0.48 + i * 0.04, 0.7, hx - 0.05, (hy + 0.7) / 2, hx, hy + 0.04);
                ellipse(g, hx + 0.03, hy, 0.08, 0.06, k.main, c);
                dot(g, hx + 0.06, hy - 0.02, k.accent, c);
            }
            return;
        }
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
        g.setColor(col(k.main));
        g.draw(body);
        g.setStroke(new BasicStroke((float) px1(0.035, c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(col(k.dark));
        g.draw(body);
        if (k.has("rattle")) {
            ellipse(g, 0.06, 0.86, 0.035, 0.03, k.light, c);
            ellipse(g, 0.02, 0.86, 0.03, 0.025, k.light, c);
        }
        line(g, 0.74, 0.74, 0.80, 0.58, 0.10, k.main, c);
        ellipse(g, 0.84, 0.54, 0.10, 0.07, k.main, c);
        ellipse(g, 0.85, 0.58, 0.07, 0.03, k.light, c);
        dot(g, 0.87, 0.51, k.accent, c);
        line(g, 0.94, 0.56, 0.99, 0.56 + (k.f1() ? 0.02 : 0), 0.02, 0xD03030, c);
        if (k.has("horns")) {
            line(g, 0.80, 0.49, 0.76, 0.40, 0.03, 0xE8DCC0, c);
        }
    }

    // ------------------------------------------------------------------ SLIMES

    private static void drawSlime(Graphics2D g, Look k) {
        int c = k.c;
        double rx = k.f1() ? 0.37 : 0.32, ry = k.f1() ? 0.2 : 0.25;
        double cy = GROUND - ry;
        ellipse(g, 0.5, cy, rx, ry, k.main, c);
        ellipse(g, 0.5, GROUND - 0.03, rx * 0.9, 0.04, k.dark, c);
        ellipse(g, 0.4, cy - ry * 0.4, rx * 0.25, ry * 0.2, k.light, c);
        if (k.has("eyes")) {
            ellipse(g, 0.58, cy - ry * 0.1, 0.04, 0.05, WHITE, c);
            ellipse(g, 0.70, cy - ry * 0.1, 0.04, 0.05, WHITE, c);
            dot(g, 0.59, cy - ry * 0.05, BLACK, c);
            dot(g, 0.71, cy - ry * 0.05, BLACK, c);
        }
        if (k.has("crystals")) {
            poly(g, k.accent, 0.42, cy - ry * 0.8, 0.46, cy - ry * 1.7, 0.5, cy - ry * 0.8);
            poly(g, k.light, 0.52, cy - ry * 0.8, 0.58, cy - ry * 1.4, 0.62, cy - ry * 0.7);
        }
        if (k.has("fire")) {
            flames(g, 0.5, cy - ry * 0.7, 0.07, k);
        }
        if (k.has("mushroom_cap")) {
            ellipse(g, 0.5, cy - ry * 0.9, rx * 0.8, ry * 0.5, k.accent, c);
            dot(g, 0.42, cy - ry * 1.0, WHITE, c);
            dot(g, 0.56, cy - ry * 1.1, WHITE, c);
        }
        if (k.has("glow")) {
            dot(g, 0.36, cy + ry * 0.2, k.accent, c);
            dot(g, 0.64, cy + ry * 0.3, k.accent, c);
        }
    }

    // ------------------------------------------------------------------ BIPEDS

    private static void drawBiped(Graphics2D g, Look k) {
        if (k.has("golem")) {
            drawGolem(g, k);
            return;
        }
        int c = k.c;
        double step = k.f1() ? 0.04 : 0;
        boolean big = k.has("fur");
        double bodyTop = big ? 0.36 : 0.44, bodyW = big ? 0.24 : 0.16;
        // legs
        rect(g, 0.42 + step, 0.76, 0.07, GROUND - 0.76, k.dark, c);
        rect(g, 0.52 - step, 0.76, 0.07, GROUND - 0.76, k.dark, c);
        if (k.has("tail")) {
            curve(g, 0.04, k.main, c, 0.38, 0.72, 0.2, 0.78, 0.16 + step, 0.66);
        }
        // body
        if (big) {
            ellipse(g, 0.5, 0.58, bodyW, 0.24, k.main, c);
            ellipse(g, 0.54, 0.62, bodyW * 0.6, 0.15, k.light, c);
        } else {
            poly(g, k.dark, 0.5 - bodyW, 0.78, 0.5 - bodyW * 0.7, bodyTop, 0.5 + bodyW * 0.7, bodyTop, 0.5 + bodyW, 0.78);
            rect(g, 0.5 - bodyW * 0.8, 0.64, bodyW * 1.6, 0.04, darken(k.dark, 0.7), c);
        }
        if (k.has("scales") || k.has("spikes")) {
            for (int i = 0; i < 4; i++) {
                dot(g, 0.44 + (i % 2) * 0.08, 0.5 + i * 0.06, k.light, c);
            }
        }
        // arms + weapon
        double handX = 0.68, handY = big ? 0.68 : 0.62;
        line(g, 0.56, bodyTop + 0.06, handX, handY - step, big ? 0.08 : 0.05, k.main, c);
        ellipse(g, handX, handY - step, 0.035, 0.035, k.main, c);
        weapon(g, k, handX, handY, step);
        if (k.has("shield")) {
            rect(g, 0.58, 0.48, 0.1, 0.22, k.accent, c);
            rect(g, 0.6, 0.5, 0.06, 0.18, darken(k.accent, 0.7), c);
        }
        bipedHead(g, k, 0.52, bodyTop - (big ? 0.06 : 0.1), big ? 0.1 : 0.11);
    }

    /** A blocky stone body. */
    private static void drawGolem(Graphics2D g, Look k) {
        int c = k.c, eyes = k.has("glow_eyes") ? k.accent : BLACK, cracks = k.has("fire") ? k.accent : k.dark;
        double step = k.f1() ? 0.04 : 0;
        rect(g, 0.34 + step, 0.78, 0.12, GROUND - 0.78, k.dark, c);
        rect(g, 0.54 - step, 0.78, 0.12, GROUND - 0.78, k.dark, c);
        rect(g, 0.28, 0.40, 0.44, 0.40, k.main, c);
        rect(g, 0.32, 0.44, 0.16, 0.12, k.light, c);
        rect(g, 0.16, 0.44 + step, 0.12, 0.34, k.main, c);
        rect(g, 0.72, 0.44 - step, 0.12, 0.34, k.main, c);
        rect(g, 0.38, 0.24, 0.24, 0.17, k.main, c);
        dot(g, 0.46, 0.31, eyes, c);
        dot(g, 0.56, 0.31, eyes, c);
        line(g, 0.40, 0.52, 0.52, 0.66, 0.02, cracks, c);
        line(g, 0.60, 0.46, 0.54, 0.74, 0.02, cracks, c);
        if (k.has("crystals")) {
            poly(g, k.light, 0.30, 0.42, 0.34, 0.18, 0.40, 0.42);
            poly(g, k.accent, 0.62, 0.42, 0.68, 0.22, 0.72, 0.42);
        }
        if (k.has("fire")) {
            flames(g, 0.5, 0.25, 0.06, k);
        }
    }

    private static void weapon(Graphics2D g, Look k, double handX, double handY, double step) {
        int c = k.c;
        if (k.has("club")) {
            line(g, handX, handY - step, handX + 0.12, handY - 0.22 - step, 0.05, 0x7A5230, c);
            ellipse(g, handX + 0.13, handY - 0.24 - step, 0.06, 0.06, 0x7A5230, c);
        } else if (k.has("spear")) {
            line(g, handX - 0.1, handY + 0.1, handX + 0.16, handY - 0.36, 0.03, 0x7A5230, c);
            poly(g, k.accent, handX + 0.13, handY - 0.34, handX + 0.2, handY - 0.46, handX + 0.19, handY - 0.32);
        } else if (k.has("bow")) {
            curve(g, 0.03, k.accent, c, handX + 0.04, handY - 0.2, handX + 0.16, handY, handX + 0.04, handY + 0.2);
            line(g, handX + 0.04, handY - 0.2, handX + 0.04, handY + 0.2, 0.012, 0xE8E8E8, c);
        } else if (k.has("staff")) {
            line(g, handX + 0.02, GROUND - 0.02, handX + 0.06, 0.22, 0.03, 0x7A5230, c);
            ellipse(g, handX + 0.06, 0.2, 0.045, 0.045, k.accent, c);
        } else if (k.has("bomb")) {
            ellipse(g, handX + 0.04, handY - 0.02, 0.06, 0.06, k.accent, c);
            line(g, handX + 0.06, handY - 0.08, handX + 0.1, handY - 0.14, 0.02, 0xF0A030, c);
        }
    }

    private static void bipedHead(Graphics2D g, Look k, double hx, double hy, double hr) {
        int c = k.c;
        if (k.has("mushroom_cap")) {
            ellipse(g, hx, hy + 0.04, hr * 0.7, hr * 0.8, k.light, c);
            ellipse(g, hx, hy - hr * 0.5, hr * 1.7, hr * 0.9, k.accent, c);
            dot(g, hx - hr * 0.6, hy - hr * 0.8, WHITE, c);
            dot(g, hx + hr * 0.5, hy - hr * 0.6, WHITE, c);
            dot(g, hx + hr * 0.3, hy + 0.04, BLACK, c);
            return;
        }
        ellipse(g, hx, hy, hr, hr, k.main, c);
        if (k.has("ears_pointy")) {
            poly(g, k.main, hx - hr * 0.8, hy - hr * 0.1, hx - hr * 1.8, hy - hr * 0.7, hx - hr * 0.6, hy + hr * 0.3);
        }
        if (k.has("hood")) {
            poly(g, k.dark, hx - hr * 1.3, hy + hr * 0.9, hx - hr * 1.1, hy - hr * 1.0, hx + hr * 0.3, hy - hr * 1.5,
                    hx + hr * 0.6, hy - hr * 0.6, hx - hr * 0.3, hy + hr * 0.9);
        }
        if (k.has("hat")) {
            poly(g, k.dark, hx - hr * 1.6, hy - hr * 0.5, hx + hr * 1.6, hy - hr * 0.5, hx - hr * 0.2, hy - hr * 3.0);
        }
        if (k.has("horns")) {
            poly(g, 0xE8DCC0, hx - hr * 0.6, hy - hr * 0.6, hx - hr * 0.9, hy - hr * 1.7, hx - hr * 0.2, hy - hr * 0.9);
            poly(g, 0xE8DCC0, hx + hr * 0.2, hy - hr * 0.8, hx + hr * 0.4, hy - hr * 1.8, hx + hr * 0.7, hy - hr * 0.6);
        }
        if (k.has("flower")) {
            ellipse(g, hx, hy - hr * 1.1, hr * 0.5, hr * 0.4, k.accent, c);
            dot(g, hx, hy - hr * 1.1, 0xF0A030, c);
        }
        eye(g, hx + hr * 0.45, hy - hr * 0.1, k, false);
        if (k.has("fire")) {
            flames(g, hx, hy - hr, 0.04, k);
        }
    }

    // ------------------------------------------------------------------ HOPPERS (frogs, toads)

    private static void drawHopper(Graphics2D g, Look k) {
        int c = k.c;
        boolean jump = k.f1();
        double by = jump ? 0.66 : 0.76;
        // back leg
        if (jump) {
            line(g, 0.34, by + 0.04, 0.16, GROUND - 0.02, 0.06, k.dark, c);
        } else {
            ellipse(g, 0.32, by + 0.08, 0.12, 0.08, k.dark, c);
        }
        ellipse(g, 0.5, by, 0.24, 0.15, k.main, c);
        ellipse(g, 0.54, by + 0.06, 0.16, 0.07, k.light, c);
        if (k.has("spots")) {
            dot(g, 0.42, by - 0.06, k.dark, c);
            dot(g, 0.5, by - 0.09, k.dark, c);
            dot(g, 0.36, by - 0.02, k.dark, c);
        }
        if (k.has("venom")) {
            dot(g, 0.46, by - 0.04, k.accent, c);
        }
        line(g, 0.62, by + 0.08, 0.66, GROUND - 0.01, 0.04, k.main, c);
        // bulging eyes
        ellipse(g, 0.64, by - 0.12, 0.06, 0.06, k.main, c);
        ellipse(g, 0.65, by - 0.12, 0.03, 0.03, k.accent, c);
        dot(g, 0.66, by - 0.12, BLACK, c);
        line(g, 0.66, by + 0.0, 0.74, by + 0.02, 0.02, k.dark, c);
    }

    // ------------------------------------------------------------------ WISPS (elementals, spirits)

    private static void drawWisp(Graphics2D g, Look k) {
        int c = k.c;
        double cy = 0.56 + (k.f1() ? -0.03 : 0.03);
        // tail
        poly(g, k.main, 0.36, cy, 0.64, cy, 0.5 + (k.f1() ? 0.06 : -0.06), cy + 0.36);
        ellipse(g, 0.5, cy, 0.24, 0.24, k.main, c);
        ellipse(g, 0.5, cy, 0.15, 0.15, k.light, c);
        if (k.has("fire")) {
            flames(g, 0.5, cy - 0.16, 0.08, k);
        }
        if (k.has("ice")) {
            poly(g, WHITE, 0.46, cy - 0.2, 0.5, cy - 0.42, 0.54, cy - 0.2);
            poly(g, k.light, 0.28, cy - 0.06, 0.12, cy - 0.12, 0.28, cy + 0.04);
            poly(g, k.light, 0.72, cy - 0.06, 0.88, cy - 0.12, 0.72, cy + 0.04);
        }
        if (k.has("dust")) {
            curve(g, 0.03, k.dark, c, 0.3, cy + 0.1, 0.5, cy + 0.3, 0.72, cy + 0.12);
            curve(g, 0.03, k.dark, c, 0.34, cy - 0.12, 0.5, cy - 0.3, 0.68, cy - 0.1);
        }
        if (k.has("glow")) {
            dot(g, 0.22, cy - 0.2, k.light, c);
            dot(g, 0.8, cy + 0.1, k.light, c);
        }
        dot(g, 0.46, cy - 0.03, BLACK, c);
        dot(g, 0.56, cy - 0.03, BLACK, c);
    }

    // ------------------------------------------------------------------ DRAKES AND DRAGONS

    private static void drawDrake(Graphics2D g, Look k, boolean dragon) {
        int c = k.c;
        boolean up = !k.f1();
        double by = dragon ? 0.64 : 0.6, brx = dragon ? 0.27 : 0.24, bry = dragon ? 0.15 : 0.13;
        // tail
        poly(g, k.main, 0.26, by - 0.04, 0.26, by + 0.06, 0.02, by + 0.12 + (up ? 0 : 0.03));
        if (k.has("spikes")) {
            for (int i = 0; i < 4; i++) {
                double sx = 0.08 + i * 0.06;
                poly(g, k.dark, sx, by + 0.09 - i * 0.015, sx + 0.025, by + 0.03 - i * 0.015, sx + 0.05, by + 0.08 - i * 0.015);
            }
        }
        // far wing
        double wy = up ? 0.08 : 0.5;
        if (dragon) {
            dragonWing(g, k, 0.58, by - 0.13, up, k.dark, darken(k.accent, 0.6));
        } else {
            poly(g, k.dark, 0.36, by - 0.06, 0.62, by - 0.06, 0.2, wy);
        }
        // legs
        rect(g, 0.32, by + 0.06, 0.06, GROUND - by - 0.06, k.dark, c);
        rect(g, 0.52, by + 0.06, 0.06, GROUND - by - 0.06, k.dark, c);
        // body and belly plates
        ellipse(g, 0.44, by, brx, bry, k.main, c);
        ellipse(g, 0.46, by + bry * 0.45, brx * 0.7, bry * 0.4, k.light, c);
        if (dragon) {
            for (int i = 0; i < 4; i++) {
                rect(g, 0.34 + i * 0.06, by + bry * 0.25, 0.01, bry * 0.5, darken(k.light, 0.8), c);
            }
        }
        // neck and head
        double hx = dragon ? 0.8 : 0.78, hy = dragon ? 0.3 : 0.34;
        line(g, 0.58, by - 0.04, hx - 0.04, hy + 0.04, dragon ? 0.12 : 0.1, k.main, c);
        ellipse(g, hx, hy, 0.09, 0.07, k.main, c);
        ellipse(g, hx + 0.08, hy + 0.02, 0.07, 0.04, k.main, c);
        eye(g, hx + 0.02, hy - 0.02, k, false);
        if (k.has("horns")) {
            line(g, hx - 0.04, hy - 0.05, hx - 0.12, hy - 0.16, 0.035, 0xE8DCC0, c);
            line(g, hx + 0.01, hy - 0.06, hx - 0.03, hy - 0.18, 0.035, 0xE8DCC0, c);
        }
        if (k.has("fire") || dragon) {
            ellipse(g, hx + 0.16, hy + 0.03, 0.04, 0.025, up ? k.accent : 0xFFE080, c);
        }
        // near wing (membrane with the accent)
        if (dragon) {
            dragonWing(g, k, 0.5, by - 0.08, up, k.main, k.accent);
        } else {
            wy = up ? 0.04 : 0.46;
            poly(g, k.main, 0.4, by - 0.08, 0.66, by - 0.08, 0.3, wy);
            poly(g, k.accent, 0.44, by - 0.09, 0.6, by - 0.09, 0.36, (wy + by - 0.08) / 2);
        }
        if (k.has("spikes")) {
            for (int i = 0; i < 4; i++) {
                double sx = 0.32 + i * 0.07;
                poly(g, k.dark, sx, by - bry * 0.8, sx + 0.03, by - bry * 1.4, sx + 0.06, by - bry * 0.8);
            }
        }
    }

    /** The Ashborn Phoenix standing: a great fire bird, wings half open (raised or lowered), three tail plumes, a flame crest. */
    private static void drawPhoenix(Graphics2D g, Look k) {
        int c = k.c;
        boolean up = !k.f1();
        double by = 0.56;
        // tail plumes sweeping down to the left, each ending in an eye of light
        double wave = up ? 0.0 : 0.03;
        curve(g, 0.07, k.dark, c, 0.30, by + 0.02, 0.14, by + 0.10, 0.04, by + 0.30 + wave);
        curve(g, 0.06, k.main, c, 0.30, by, 0.16, by + 0.04, 0.03, by + 0.18 - wave);
        curve(g, 0.05, k.light, c, 0.31, by - 0.02, 0.18, by - 0.04, 0.06, by + 0.06 + wave);
        ellipse(g, 0.04, by + 0.30 + wave, 0.035, 0.03, k.accent, c);
        ellipse(g, 0.03, by + 0.18 - wave, 0.03, 0.025, k.light, c);
        ellipse(g, 0.06, by + 0.06 + wave, 0.03, 0.025, k.accent, c);
        // far wing
        double wy = up ? 0.05 : 0.30;
        poly(g, k.dark, 0.40, by - 0.06, 0.62, by - 0.08, 0.26, wy, 0.20, wy + 0.08);
        // legs
        line(g, 0.44, by + 0.12, 0.42, GROUND, 0.03, 0xF2C230, c);
        line(g, 0.52, by + 0.12, 0.54, GROUND, 0.03, 0xF2C230, c);
        // body and breast
        ellipse(g, 0.47, by, 0.20, 0.15, k.main, c);
        ellipse(g, 0.52, by + 0.04, 0.13, 0.10, k.light, c);
        // neck and head
        double hx = 0.70, hy = by - 0.22;
        line(g, 0.58, by - 0.06, hx - 0.02, hy + 0.05, 0.10, k.main, c);
        ellipse(g, hx, hy, 0.085, 0.08, k.main, c);
        // flame crest
        poly(g, k.accent, hx - 0.07, hy - 0.04, hx - 0.14, hy - 0.20 - wave, hx - 0.02, hy - 0.07);
        poly(g, k.light, hx - 0.03, hy - 0.06, hx - 0.06, hy - 0.24 + wave, hx + 0.03, hy - 0.07);
        poly(g, 0xFFE080, hx + 0.01, hy - 0.07, hx + 0.03, hy - 0.18 - wave, hx + 0.06, hy - 0.06);
        // hooked beak and a bright eye
        poly(g, 0xF2C230, hx + 0.07, hy - 0.03, hx + 0.16, hy + 0.0, hx + 0.13, hy + 0.05, hx + 0.07, hy + 0.03);
        eye(g, hx + 0.02, hy - 0.02, k, false);
        // near wing: a fan of flame feathers
        wy = up ? 0.02 : 0.34;
        poly(g, k.main, 0.40, by - 0.04, 0.66, by - 0.06, 0.30, wy, 0.22, wy + 0.10);
        poly(g, k.light, 0.44, by - 0.05, 0.62, by - 0.06, 0.34, (wy + by) / 2 - 0.02);
        for (int i = 0; i < 3; i++) {
            double fx = 0.22 + i * 0.05, fy = wy + 0.10 - i * 0.03;
            poly(g, k.accent, fx, fy, fx - 0.05, fy + (up ? -0.06 : 0.07), fx + 0.03, fy + 0.01);
        }
        flames(g, 0.47, by - 0.12, 0.04, k);
    }

    /** Big bat-like dragon wing with finger bones and a scalloped edge, raised or lowered. */
    private static void dragonWing(Graphics2D g, Look k, double sx, double sy, boolean up, int skin, int membrane) {
        int c = k.c;
        if (up) {
            poly(g, skin, sx, sy, sx - 0.08, sy - 0.36, sx - 0.44, sy - 0.48, sx - 0.36, sy - 0.27,
                    sx - 0.28, sy - 0.22, sx - 0.22, sy - 0.09, sx - 0.12, sy - 0.05);
            poly(g, membrane, sx - 0.05, sy - 0.05, sx - 0.1, sy - 0.3, sx - 0.34, sy - 0.38, sx - 0.2, sy - 0.12);
            line(g, sx - 0.08, sy - 0.36, sx - 0.36, sy - 0.27, 0.02, k.dark, c);
            line(g, sx - 0.08, sy - 0.36, sx - 0.22, sy - 0.09, 0.02, k.dark, c);
            line(g, sx, sy, sx - 0.08, sy - 0.36, 0.035, k.dark, c);
        } else {
            poly(g, skin, sx, sy, sx - 0.1, sy - 0.12, sx - 0.46, sy + 0.08, sx - 0.34, sy + 0.16,
                    sx - 0.26, sy + 0.12, sx - 0.18, sy + 0.16, sx - 0.06, sy + 0.07);
            poly(g, membrane, sx - 0.06, sy - 0.02, sx - 0.12, sy - 0.08, sx - 0.36, sy + 0.08, sx - 0.16, sy + 0.1);
            line(g, sx - 0.1, sy - 0.12, sx - 0.34, sy + 0.16, 0.02, k.dark, c);
            line(g, sx - 0.1, sy - 0.12, sx - 0.18, sy + 0.16, 0.02, k.dark, c);
            line(g, sx, sy, sx - 0.1, sy - 0.12, 0.035, k.dark, c);
        }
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
