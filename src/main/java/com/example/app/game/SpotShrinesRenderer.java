package com.example.app.game;

import java.awt.*;

/** Desktop drawing of {@link SpotShrines} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class SpotShrinesRenderer {
    private SpotShrinesRenderer() {
    }

    private static final Color[] RUNE = {new Color(255, 215, 90), new Color(255, 150, 60), new Color(255, 70, 50)};

    private static final Color STONE_BODY = new Color(128, 128, 136), STONE_LIGHT = new Color(165, 165, 172),
            STONE_DARK = new Color(78, 78, 88), SHADOW = new Color(0, 0, 0, 70);

    /** Draws the shrines near the screen (under the creatures). */
    public static void draw(SpotShrines self, Graphics2D g2, World w, int camX, int camY) {
        for (SpotShrines.Shrine s : self.shrines) {
            double margin = (SpotShrines.radius(s.tier) + 3) * w.ts;
            if (!w.isOnScreen(s.x, s.y, margin)) {
                continue;
            }
            if (s.pieces == null) {
                SpotShrines.layOut(s, w);
            }
            for (SpotShrines.Piece p : s.pieces) {
                int x = (int) p.x() - camX, y = (int) p.y() - camY;
                switch (p.kind()) {
                    case SpotShrines.TOTEM -> drawTotem(g2, x, y, w.ts, w.time + p.phase());
                    case SpotShrines.BRAZIER -> drawBrazier(g2, x, y, w.ts, w.time + p.phase());
                    default -> drawStone(g2, x, y, w.ts, s.tier, w.time + p.phase());
                }
            }
        }
    }

    /** A standing stone (a pillar for a boss), foot at (x, y), with a rune that glows. */
    private static void drawStone(Graphics2D g2, int x, int y, int ts, int tier, double time) {
        int sw = (int) (ts * (tier == SpotShrines.ELITE ? 0.42 : tier == SpotShrines.MINI ? 0.5 : 0.56));
        int sh = (int) (ts * (tier == SpotShrines.ELITE ? 0.75 : tier == SpotShrines.MINI ? 1.05 : 1.45));
        g2.setColor(SHADOW);
        g2.fillOval(x - sw * 3 / 4, y - sw / 4, sw * 3 / 2, sw / 2);
        int left = x - sw / 2, top = y - sh;
        g2.setColor(STONE_DARK);
        g2.fillRoundRect(left - 1, top - 1, sw + 2, sh + 2, sw / 2 + 2, sw / 2 + 2);
        g2.setColor(STONE_BODY);
        g2.fillRoundRect(left, top, sw, sh, sw / 2, sw / 2);
        g2.setColor(STONE_LIGHT);
        g2.fillRoundRect(left + 2, top + 2, Math.max(2, sw / 3), sh - 6, sw / 4, sw / 4);
        if (tier == SpotShrines.BOSS) {
            // A capital on the pillar
            g2.setColor(STONE_DARK);
            g2.fillRect(left - 3, top - 2, sw + 6, Math.max(3, ts / 10));
            g2.fillRect(left - 3, y - Math.max(3, ts / 10), sw + 6, Math.max(3, ts / 10));
        }
        // The rune: a small zig-zag, its glow pulsing
        double pulse = 0.55 + 0.45 * Math.sin(time * 2.2);
        Color c = RUNE[tier];
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (60 * pulse)));
        g2.fillOval(x - sw / 2, y - sh / 2 - sw / 2, sw, sw);
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (130 + 120 * pulse)));
        g2.setStroke(new BasicStroke(Math.max(1.5f, ts / 24f)));
        int rx = x, ry = y - sh / 2, d = Math.max(3, sw / 4);
        g2.drawPolyline(new int[]{rx - d, rx + d / 2, rx - d / 2, rx + d}, new int[]{ry - d - 1, ry - d / 3, ry + d / 3, ry + d + 1}, 4);
        g2.setStroke(new BasicStroke(1f));
    }

    /** A wooden pole with a skull and an orange rag that waves. */
    private static void drawTotem(Graphics2D g2, int x, int y, int ts, double time) {
        int h = (int) (ts * 1.35), pw = Math.max(3, ts / 9);
        g2.setColor(SHADOW);
        g2.fillOval(x - ts / 4, y - ts / 12, ts / 2, ts / 6);
        g2.setColor(new Color(92, 62, 38));
        g2.fillRect(x - pw / 2, y - h, pw, h);
        // Rag
        int wave = (int) Math.round(Math.sin(time * 3.1) * ts / 10);
        g2.setColor(new Color(230, 120, 40));
        g2.fillPolygon(new int[]{x + pw / 2, x + pw / 2 + ts / 3 + wave, x + pw / 2},
                new int[]{y - h + ts / 3, y - h + ts / 2, y - h + ts * 2 / 3}, 3);
        // Skull
        int sr = Math.max(5, ts / 5);
        g2.setColor(new Color(236, 230, 214));
        g2.fillOval(x - sr, y - h - sr, sr * 2, sr * 2);
        g2.fillRect(x - sr * 2 / 3, y - h + sr / 2, sr * 4 / 3, sr / 2);
        g2.setColor(new Color(40, 30, 30));
        int e = Math.max(2, sr / 2);
        g2.fillOval(x - sr / 2 - e / 2, y - h - e / 2, e, e);
        g2.fillOval(x + sr / 2 - e / 2, y - h - e / 2, e, e);
    }

    /** An iron brazier on three legs with a flickering fire. */
    private static void drawBrazier(Graphics2D g2, int x, int y, int ts, double time) {
        int bw = (int) (ts * 0.5), legs = (int) (ts * 0.4);
        g2.setColor(SHADOW);
        g2.fillOval(x - bw / 2, y - ts / 12, bw, ts / 6);
        g2.setColor(new Color(58, 54, 60));
        g2.setStroke(new BasicStroke(Math.max(2f, ts / 20f)));
        g2.drawLine(x - bw / 3, y, x - bw / 6, y - legs);
        g2.drawLine(x + bw / 3, y, x + bw / 6, y - legs);
        g2.drawLine(x, y + 1, x, y - legs);
        g2.setStroke(new BasicStroke(1f));
        int top = y - legs - bw / 3;
        g2.setColor(new Color(72, 68, 76));
        g2.fillArc(x - bw / 2, top - bw / 3, bw, bw * 2 / 3, 180, 180);
        // Fire
        double f = 0.75 + 0.25 * Math.sin(time * 11) * Math.sin(time * 7.3 + 1);
        int fh = (int) (ts * 0.55 * f);
        g2.setColor(new Color(255, 120, 40, 70));
        g2.fillOval(x - bw / 2 - 4, top - fh - 4, bw + 8, fh + 8);
        g2.setColor(new Color(235, 80, 30));
        g2.fillPolygon(new int[]{x - bw / 3, x, x + bw / 3}, new int[]{top, top - fh, top}, 3);
        g2.setColor(new Color(255, 205, 80));
        g2.fillPolygon(new int[]{x - bw / 6, x + 1, x + bw / 6}, new int[]{top, top - fh * 2 / 3, top}, 3);
    }
}
