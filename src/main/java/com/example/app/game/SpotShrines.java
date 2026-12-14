package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Little structures around the special spots of the Adventure world (4.20.16, the user, GitHub #27: "i want little
 * structures around the elites spots (same for mini bosses and bosses)", then "yes add structures"):
 * <ul>
 *   <li>an elite spot: a ring of 5 rune stones, their runes glowing gold;</li>
 *   <li>a mini boss (lair or side gate): a ring of 6 taller stones with orange runes and 2 skull totems;</li>
 *   <li>a boss: a ring of 8 pillars with red runes and 4 burning braziers.</li>
 * </ul>
 * Decoration only, drawn under the creatures: nothing blocks, and a piece whose tile is solid (water, trees, a wall)
 * is left out. The pieces of a shrine are laid out the first time it comes near the screen (its tiles are loaded then).
 */
public final class SpotShrines {

    static final int ELITE = 0, MINI = 1, BOSS = 2;
    /** Height of a ring against its width, as drawn. */
    static final double FLAT = 0.8;
    private static final int STONE = 0, TOTEM = 1, BRAZIER = 2;
    private static final Color[] RUNE = {new Color(255, 215, 90), new Color(255, 150, 60), new Color(255, 70, 50)};
    private static final Color STONE_BODY = new Color(128, 128, 136), STONE_LIGHT = new Color(165, 165, 172),
            STONE_DARK = new Color(78, 78, 88), SHADOW = new Color(0, 0, 0, 70);

    /** A piece in world pixels: its foot at (x, y). */
    private record Piece(double x, double y, int kind, double phase) {
    }

    private static final class Shrine {
        final double x, y;
        final int tier, col, row;
        List<Piece> pieces;

        Shrine(int col, int row, int tier, int ts) {
            this.col = col;
            this.row = row;
            this.x = (col + 0.5) * ts;
            this.y = (row + 0.5) * ts;
            this.tier = tier;
        }
    }

    private final List<Shrine> shrines = new ArrayList<>();

    /** The shrines of a built world: its elite spots, mini bosses (lairs and side gates) and bosses. */
    public SpotShrines(WorldInfo info, int ts) {
        for (int z = 0; z < info.zones; z++) {
            for (int[] e : info.eliteSpotsOf(z)) {
                shrines.add(new Shrine(e[0], e[1], ELITE, ts));
            }
            if (z < info.boss.length && info.boss[z] != null) {
                shrines.add(new Shrine(info.boss[z][0], info.boss[z][1], BOSS, ts));
            }
        }
        for (WorldInfo.Gate g : info.lairs) {
            if (g.guard != null) {
                shrines.add(new Shrine(g.guard[0], g.guard[1], MINI, ts));
            }
        }
        for (WorldInfo.Gate g : info.gates) {
            if (!g.route && g.guard != null) {
                shrines.add(new Shrine(g.guard[0], g.guard[1], MINI, ts));
            }
        }
    }

    public int count() {
        return shrines.size();
    }

    /** Ring radius in tiles (inside the ground the world builder clears: 5 elite, 5-6 mini boss, 9 boss). */
    static double radius(int tier) {
        return tier == ELITE ? 3.2 : tier == MINI ? 4.0 : 6.5;
    }

    private static void layOut(Shrine s, World w) {
        int ts = w.ts;
        List<Piece> list = new ArrayList<>();
        int stones = s.tier == ELITE ? 5 : s.tier == MINI ? 6 : 8;
        double r = radius(s.tier) * ts;
        // A fixed twist per spot, so that two shrines do not look the same
        double twist = ((s.col * 73856093L ^ s.row * 19349663L) & 1023) / 1023.0 * Math.PI * 2;
        for (int i = 0; i < stones; i++) {
            double a = twist + i * Math.PI * 2 / stones;
            add(list, w, s.x + Math.cos(a) * r, s.y + Math.sin(a) * r * FLAT, STONE, i * 1.7);
        }
        if (s.tier == MINI) {
            for (int i = 0; i < 2; i++) {
                double a = twist + Math.PI / stones + i * Math.PI;
                add(list, w, s.x + Math.cos(a) * r * 0.75, s.y + Math.sin(a) * r * 0.6, TOTEM, i * 2.3);
            }
        } else if (s.tier == BOSS) {
            for (int i = 0; i < 4; i++) {
                double a = twist + Math.PI / 8 + i * Math.PI / 2;
                add(list, w, s.x + Math.cos(a) * r * 0.72, s.y + Math.sin(a) * r * 0.6, BRAZIER, i * 1.3);
            }
        }
        list.sort((p, q) -> Double.compare(p.y(), q.y()));      // back to front
        s.pieces = list;
    }

    private static void add(List<Piece> list, World w, double x, double y, int kind, double phase) {
        if (!w.gc.tileM.isSolidTile((int) (x / w.ts), (int) (y / w.ts))) {
            list.add(new Piece(x, y, kind, phase));
        }
    }

    /** Draws the shrines near the screen (under the creatures). */
    public void draw(Graphics2D g2, World w, int camX, int camY) {
        for (Shrine s : shrines) {
            double margin = (radius(s.tier) + 3) * w.ts;
            if (!w.isOnScreen(s.x, s.y, margin)) {
                continue;
            }
            if (s.pieces == null) {
                layOut(s, w);
            }
            for (Piece p : s.pieces) {
                int x = (int) p.x() - camX, y = (int) p.y() - camY;
                switch (p.kind()) {
                    case TOTEM -> drawTotem(g2, x, y, w.ts, w.time + p.phase());
                    case BRAZIER -> drawBrazier(g2, x, y, w.ts, w.time + p.phase());
                    default -> drawStone(g2, x, y, w.ts, s.tier, w.time + p.phase());
                }
            }
        }
    }

    /** A standing stone (a pillar for a boss), foot at (x, y), with a rune that glows. */
    private static void drawStone(Graphics2D g2, int x, int y, int ts, int tier, double time) {
        int sw = (int) (ts * (tier == ELITE ? 0.42 : tier == MINI ? 0.5 : 0.56));
        int sh = (int) (ts * (tier == ELITE ? 0.75 : tier == MINI ? 1.05 : 1.45));
        g2.setColor(SHADOW);
        g2.fillOval(x - sw * 3 / 4, y - sw / 4, sw * 3 / 2, sw / 2);
        int left = x - sw / 2, top = y - sh;
        g2.setColor(STONE_DARK);
        g2.fillRoundRect(left - 1, top - 1, sw + 2, sh + 2, sw / 2 + 2, sw / 2 + 2);
        g2.setColor(STONE_BODY);
        g2.fillRoundRect(left, top, sw, sh, sw / 2, sw / 2);
        g2.setColor(STONE_LIGHT);
        g2.fillRoundRect(left + 2, top + 2, Math.max(2, sw / 3), sh - 6, sw / 4, sw / 4);
        if (tier == BOSS) {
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
