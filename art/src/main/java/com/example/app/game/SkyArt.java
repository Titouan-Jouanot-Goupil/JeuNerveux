package com.example.app.game;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Procedural pixel art of the merchant birds (same style as {@link PixelSprites}: a small canvas, outlined, scaled
 * x3 with nearest neighbour). In flight, seen from the side: an 8-frame flap cycle and a glide pose. On the ground:
 * standing, pecking, hopping and flapping. Sprites face right; the left ones are mirrored. Frames are cached.
 */
public final class SkyArt {

    /** Flap frames in a cycle; frame GLIDE is the glide pose. */
    public static final int FLAP_FRAMES = com.example.app.core.Art.FLAP_FRAMES, GLIDE = com.example.app.core.Art.GLIDE;
    /** Ground poses (the rules' numbers, Merchants). */
    public static final int STAND = Merchants.STAND, PECK = Merchants.PECK, HOP = Merchants.HOP, FLAP = Merchants.FLAP;

    /** Hearth Finch, Saffron Crane, Storm Albatross. */
    private static final int[][] COLORS = {
            // body, belly, wing, accent (beak, crown), legs
            {0xB4532A, 0xF2C27A, 0x5A2E1A, 0xF2C230, 0x6A4A30},
            {0xEFEBE0, 0xFFFFFF, 0x2A2A2E, 0xF4A62A, 0x3A3A3A},
            {0xF0F2F4, 0xFFFFFF, 0x46505E, 0xF0C850, 0xC8A090},
            // 4.20.62: the Ash Ravens (armor and staves, zones 7-10), drawn with the finches' shape
            {0x2E2A30, 0x4A4250, 0x1A161C, 0xE8642A, 0x3A3036},
    };
    /** Canvas size (small pixels) in flight and on the ground. */
    private static final int[] FLY_CANVAS = {12, 22, 28, 18}, GROUND_CANVAS = {10, 20, 17, 15};

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private SkyArt() {
    }

    /** Flight frame (0-7 flap, 8 glide) of a flock's bird. */
    public static BufferedImage flying(int flock, int frame, boolean left) {
        return get("f", flock, frame, left);
    }

    /** Ground pose of a flock's bird. */
    public static BufferedImage ground(int flock, int pose, boolean left) {
        return get("g", flock, pose, left);
    }

    /** Shape of a flock's birds: finch, crane, albatross; the Ash Ravens (3) are drawn as big dark finches. */
    private static int shape(int flock) {
        return flock == 3 ? 0 : flock;
    }

    private static BufferedImage get(String what, int flock, int frame, boolean left) {
        String key = what + flock + "|" + frame + "|" + left;
        BufferedImage img = CACHE.get(key);
        if (img == null) {
            if (left) {
                img = Assets.flipped(get(what, flock, frame, false));
            } else {
                int c = what.equals("f") ? FLY_CANVAS[flock] : GROUND_CANVAS[flock];
                BufferedImage small = new BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = small.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g.scale(c, c);
                if (what.equals("f")) {
                    drawFlying(g, flock, frame);
                } else {
                    drawGround(g, flock, frame);
                }
                g.dispose();
                img = PixelSprites.finish(small);
            }
            CACHE.put(key, img);
        }
        return img;
    }

    // ------------------------------------------------------------------ ASHBORN PHOENIX

    /** Phoenix flap frames in a cycle; frame PHOENIX_GLIDE is its glide pose. */
    public static final int PHOENIX_FRAMES = com.example.app.core.Art.PHOENIX_FRAMES, PHOENIX_GLIDE = com.example.app.core.Art.PHOENIX_GLIDE;
    /** Main, light, dark, accent (feather tips, crest), flame yellow. */
    private static final int[] PHX = {0xE04818, 0xFFA030, 0x801808, 0xFFF0A0, 0xFFD040};
    private static final int PHOENIX_CANVAS = 40;

    /** Flight frame (0-11 flap, 12 glide) of the Ashborn Phoenix, about 120 px wide. */
    public static BufferedImage phoenix(int frame, boolean left) {
        String key = "p|" + frame + "|" + left;
        BufferedImage img = CACHE.get(key);
        if (img == null) {
            if (left) {
                img = Assets.flipped(phoenix(frame, false));
            } else {
                int c = PHOENIX_CANVAS;
                BufferedImage small = new BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = small.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g.scale(c, c);
                drawPhoenix(g, frame);
                g.dispose();
                img = PixelSprites.finish(small);
            }
            CACHE.put(key, img);
        }
        return img;
    }

    private static void drawPhoenix(Graphics2D g, int frame) {
        boolean glide = frame == PHOENIX_GLIDE;
        double phase = frame * 2 * Math.PI / PHOENIX_FRAMES;
        double a = glide ? 0.08 : Math.cos(phase);
        // the downstroke spreads the wing, the upstroke folds it a little
        boolean down = !glide && Math.sin(phase) > 0;
        double len = glide ? 0.46 : 0.44 * (down ? 1.0 : 0.80);
        double cy = 0.50, wave = glide ? 0 : Math.sin(phase) * 0.03;
        // far wing, darker
        featherWing(g, 0.52, cy - 0.02, len * 0.85, a * 0.9, col(PHX[2]), col(0xB03010), col(PHX[0]));
        // three long tail plumes, rippling
        int[] plume = {PHX[2], PHX[0], PHX[1]};
        for (int i = 0; i < 3; i++) {
            g.setColor(col(plume[i]));
            g.setStroke(new BasicStroke(0.045f - i * 0.006f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double ey = cy - 0.08 + i * 0.08 + wave * (i - 1);
            Path2D p = new Path2D.Double();
            p.moveTo(0.34, cy + 0.01);
            p.quadTo(0.18, cy + (i - 1) * 0.03 - wave, 0.03, ey);
            g.draw(p);
            g.setColor(col(i == 1 ? PHX[4] : PHX[3]));
            g.fill(new Ellipse2D.Double(0.015, ey - 0.025, 0.05, 0.05));
        }
        // body and breast
        g.setColor(col(PHX[0]));
        g.fill(new Ellipse2D.Double(0.30, cy - 0.075, 0.38, 0.16));
        g.setColor(col(PHX[1]));
        g.fill(new Ellipse2D.Double(0.38, cy - 0.005, 0.28, 0.075));
        // head, crest and beak
        double hx = 0.72, hy = cy - 0.06, hr = 0.065;
        g.setColor(col(PHX[0]));
        g.fill(new Ellipse2D.Double(hx - hr, hy - hr, hr * 2, hr * 2));
        g.setColor(col(PHX[4]));
        Path2D crest = new Path2D.Double();
        crest.moveTo(hx - 0.02, hy - hr * 0.6);
        crest.lineTo(hx - 0.16, hy - 0.10 - wave);
        crest.lineTo(hx - 0.06, hy - 0.02);
        crest.lineTo(hx - 0.18, hy - 0.02 + wave);
        crest.lineTo(hx - 0.04, hy + 0.02);
        crest.closePath();
        g.fill(crest);
        g.setColor(col(0xF2C230));
        Path2D beak = new Path2D.Double();
        beak.moveTo(hx + hr * 0.6, hy - 0.025);
        beak.lineTo(hx + hr + 0.08, hy + 0.0);
        beak.lineTo(hx + hr + 0.05, hy + 0.035);
        beak.lineTo(hx + hr * 0.6, hy + 0.025);
        beak.closePath();
        g.fill(beak);
        g.setColor(Color.WHITE);
        dot(g, hx + hr * 0.25, hy - hr * 0.35);
        // near wing
        featherWing(g, 0.50, cy, len, a, col(PHX[0]), col(PHX[1]), col(PHX[3]));
    }

    /** A long phoenix wing: the base, lighter coverts and a fringe of pale feather tips along the trailing edge. */
    private static void featherWing(Graphics2D g, double sx, double sy, double len, double a, Color base, Color mid, Color tips) {
        wing(g, sx, sy, len, 0.17, a, base);
        wing(g, sx, sy, len * 0.62, 0.11, a, mid);
        double tipX = sx - len * 0.30, tipY = sy - a * len * 0.95;
        g.setColor(tips);
        g.setStroke(new BasicStroke(0.025f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i <= 4; i++) {
            double k = i / 5.0;
            double ex = sx - 0.12 + (tipX - sx + 0.12) * k, ey = sy + 0.03 + (tipY - sy - 0.03) * k;
            double fl = 0.06 + 0.02 * i;
            g.draw(new Line2D.Double(ex, ey, ex - fl * 0.8, ey + Math.signum(-a + 1e-9) * fl * 0.3 + fl * 0.2));
        }
    }

    private static Color col(int rgb) {
        return new Color(rgb);
    }

    // ------------------------------------------------------------------ FLIGHT

    /** Wing lift of a frame: +1 wings up, -1 wings down (the glide pose: slightly raised, flat). */
    private static double lift(int frame) {
        return frame == GLIDE ? 0.12 : Math.cos(frame * 2 * Math.PI / FLAP_FRAMES);
    }

    private static void drawFlying(Graphics2D g, int flock, int frame) {
        int[] k = COLORS[flock];
        flock = shape(flock);
        double a = lift(frame);
        // proportions per species: wing length, body length, neck
        double wing = flock == 0 ? 0.36 : flock == 1 ? 0.40 : 0.46;
        double chord = flock == 0 ? 0.16 : flock == 1 ? 0.14 : 0.09;
        double cy = 0.52;
        // far wing (behind the body), darker
        wing(g, 0.52, cy - 0.02, wing * 0.85, chord, a * 0.9, col(k[2]).darker());
        // crane: legs trailing behind
        if (flock == 1) {
            g.setColor(col(k[4]));
            g.setStroke(new BasicStroke(0.04f));
            g.draw(new Line2D.Double(0.30, cy + 0.02, 0.04, cy + 0.06));
        }
        // tail
        g.setColor(col(flock == 2 ? k[2] : k[0]));
        Path2D tail = new Path2D.Double();
        tail.moveTo(0.36, cy - 0.03);
        tail.lineTo(flock == 0 ? 0.14 : 0.18, cy - (flock == 0 ? 0.08 : 0.03));
        tail.lineTo(flock == 0 ? 0.16 : 0.20, cy + 0.06);
        tail.lineTo(0.36, cy + 0.04);
        tail.closePath();
        g.fill(tail);
        // body
        double bl = flock == 0 ? 0.40 : flock == 1 ? 0.34 : 0.40;
        g.setColor(col(k[0]));
        g.fill(new Ellipse2D.Double(0.30, cy - 0.08, bl, 0.17));
        g.setColor(col(k[1]));
        g.fill(new Ellipse2D.Double(0.36, cy, bl * 0.8, 0.08));
        // neck and head
        double hx, hy;
        if (flock == 1) {
            g.setColor(col(k[0]));
            g.setStroke(new BasicStroke(0.06f));
            g.draw(new Line2D.Double(0.62, cy - 0.02, 0.86, cy - 0.05));
            hx = 0.86;
            hy = cy - 0.06;
        } else {
            hx = 0.30 + bl + 0.02;
            hy = cy - 0.05;
        }
        double hr = flock == 0 ? 0.10 : 0.07;
        g.setColor(col(flock == 1 ? k[3] : k[0]));
        g.fill(new Ellipse2D.Double(hx - hr, hy - hr, hr * 2, hr * 2));
        // beak
        g.setColor(col(flock == 1 ? 0xE0B030 : k[3]));
        Path2D beak = new Path2D.Double();
        double bk = flock == 0 ? 0.08 : flock == 1 ? 0.12 : 0.10;
        beak.moveTo(hx + hr * 0.6, hy - 0.02);
        beak.lineTo(hx + hr + bk, hy + 0.01);
        beak.lineTo(hx + hr * 0.6, hy + 0.04);
        beak.closePath();
        g.fill(beak);
        // eye
        g.setColor(Color.BLACK);
        dot(g, hx + hr * 0.2, hy - hr * 0.4);
        // near wing (in front of the body)
        wing(g, 0.50, cy, wing, chord, a, col(k[2]));
        if (flock == 0) {
            // finch: a light wing bar
            g.setColor(col(k[1]));
            g.setStroke(new BasicStroke(0.03f));
            double tipY = cy - a * wing * 0.9;
            g.draw(new Line2D.Double(0.50, cy, 0.46, cy + (tipY - cy) * 0.55));
        }
        if (flock == 1) {
            // crane: white wing with black flight feathers
            g.setColor(col(0xEFEBE0));
            double tipY = cy - a * wing * 0.9;
            g.setStroke(new BasicStroke(0.07f));
            g.draw(new Line2D.Double(0.50, cy, 0.47, cy + (tipY - cy) * 0.5));
        }
    }

    /** A wing from the shoulder, raised by a (+1 up, -1 down), swept back. */
    private static void wing(Graphics2D g, double sx, double sy, double len, double chord, double a, Color c) {
        double tipX = sx - len * 0.30, tipY = sy - a * len * 0.95;
        double midX = sx - len * 0.05, midY = sy - a * len * 0.5;
        Path2D p = new Path2D.Double();
        p.moveTo(sx + chord * 0.6, sy);
        p.lineTo(midX + chord * 0.4, midY);
        p.lineTo(tipX, tipY);
        p.lineTo(midX - chord * 0.6, midY + chord * 0.2);
        p.lineTo(sx - chord * 0.8, sy + 0.02);
        p.closePath();
        g.setColor(c);
        g.fill(p);
    }

    /** A one-pixel dot (canvas units are normalized: one pixel = 1/c). */
    private static void dot(Graphics2D g, double x, double y) {
        double p = 1 / g.getTransform().getScaleX();
        g.fill(new java.awt.geom.Rectangle2D.Double(Math.floor(x / p) * p, Math.floor(y / p) * p, p, p));
    }

    // ------------------------------------------------------------------ GROUND

    private static void drawGround(Graphics2D g, int flock, int pose) {
        int[] k = COLORS[flock];
        flock = shape(flock);
        double up = pose == HOP ? 0.10 : 0;
        boolean peck = pose == PECK;
        double ground = 0.97;
        // proportions: leg length, body size, head
        double leg = flock == 0 ? 0.16 : flock == 1 ? 0.36 : 0.16;
        double bw = flock == 0 ? 0.62 : flock == 1 ? 0.46 : 0.66;
        double bh = flock == 0 ? 0.40 : flock == 1 ? 0.24 : 0.36;
        double by = ground - leg - bh * 0.75 - up;
        double bx = flock == 1 ? 0.22 : 0.12;
        // legs
        g.setColor(col(k[4]));
        g.setStroke(new BasicStroke(flock == 1 ? 0.05f : 0.08f));
        double l1 = bx + bw * 0.45, l2 = bx + bw * 0.6;
        g.draw(new Line2D.Double(l1, by + bh * 0.8, l1 - 0.02, ground - up));
        g.draw(new Line2D.Double(l2, by + bh * 0.8, l2 + 0.02, ground - up));
        // tail
        g.setColor(col(flock == 2 ? k[2] : k[0]));
        Path2D tail = new Path2D.Double();
        tail.moveTo(bx + 0.06, by + bh * 0.3);
        tail.lineTo(bx - 0.12, by + bh * (flock == 0 ? -0.1 : 0.5));
        tail.lineTo(bx - 0.06, by + bh * 0.8);
        tail.lineTo(bx + 0.10, by + bh * 0.7);
        tail.closePath();
        g.fill(tail);
        // body and belly
        g.setColor(col(k[0]));
        g.fill(new Ellipse2D.Double(bx, by, bw, bh));
        g.setColor(col(k[1]));
        g.fill(new Ellipse2D.Double(bx + bw * 0.35, by + bh * 0.45, bw * 0.6, bh * 0.5));
        // folded wing, or raised wings when flapping
        g.setColor(col(k[2]));
        if (pose == FLAP) {
            wing(g, bx + bw * 0.5, by + bh * 0.3, flock == 2 ? 0.5 : 0.4, 0.14, 1, col(k[2]));
        } else {
            g.fill(new Ellipse2D.Double(bx + bw * 0.08, by + bh * 0.15, bw * 0.62, bh * 0.55));
        }
        // neck and head
        double hx, hy, hr = flock == 0 ? 0.17 : flock == 1 ? 0.09 : 0.13;
        double nx = bx + bw * 0.88, ny = by + bh * 0.25;
        if (peck) {
            hx = nx + (flock == 1 ? 0.12 : 0.08);
            hy = ground - up - hr - (flock == 1 ? 0.02 : 0.04);
        } else {
            hx = nx + (flock == 1 ? 0.06 : 0.02);
            hy = flock == 1 ? by - 0.30 : by - hr * 0.3;
        }
        if (flock == 1 || peck) {
            g.setColor(col(k[0]));
            g.setStroke(new BasicStroke(flock == 1 ? 0.07f : 0.12f));
            g.draw(new Line2D.Double(nx, ny, hx, hy));
        }
        g.setColor(col(flock == 1 ? 0xEFEBE0 : k[0]));
        g.fill(new Ellipse2D.Double(hx - hr, hy - hr, hr * 2, hr * 2));
        if (flock == 1) {
            // crane: saffron crown
            g.setColor(col(k[3]));
            g.fill(new Ellipse2D.Double(hx - hr * 0.8, hy - hr * 1.1, hr * 1.4, hr));
        }
        // beak
        g.setColor(col(flock == 1 ? 0xE0B030 : k[3]));
        double bk = flock == 0 ? 0.14 : flock == 1 ? 0.18 : 0.16;
        Path2D beak = new Path2D.Double();
        if (peck) {
            beak.moveTo(hx, hy + hr * 0.4);
            beak.lineTo(hx + 0.06, hy + hr + bk * 0.6);
            beak.lineTo(hx + hr * 0.8, hy + hr * 0.2);
        } else {
            beak.moveTo(hx + hr * 0.6, hy - 0.03);
            beak.lineTo(hx + hr + bk, hy + 0.01);
            beak.lineTo(hx + hr * 0.6, hy + 0.06);
        }
        beak.closePath();
        g.fill(beak);
        // eye
        g.setColor(Color.BLACK);
        dot(g, hx + hr * 0.25, hy - hr * 0.3);
    }
}
