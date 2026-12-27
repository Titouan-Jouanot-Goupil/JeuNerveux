package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Little structures around the special spots of the Adventure world:
 * <ul>
 *   <li>an elite's enclosure (built with the island, see { world.Enclosures}): a skull on a pole on each side of a way in;</li>
 *   <li>a mini boss (lair or side gate): a ring of 6 taller stones with orange runes and 2 skull totems;</li>
 *   <li>a boss: a ring of 8 pillars with red runes and 4 burning braziers.</li>
 * </ul>
 * Decoration only, drawn under the creatures: nothing blocks, and a piece whose tile is solid (water, trees, a wall)
 * is left out. The pieces of a shrine are laid out the first time it comes near the screen (its tiles are loaded then).
 */
public final class SpotShrines {

    static final int ELITE = 0, MINI = 1, BOSS = 2;
    /** Where the barrier of an enclosure stands (tiles from its middle), and how many looks around it find its ways in. */
    private static final double BARRIER = 6.7;
    private static final int LOOKS = 72;
    /** Height of a ring against its width, as drawn. */
    static final double FLAT = 0.8;
    static final int STONE = 0, TOTEM = 1, BRAZIER = 2;

    /** A piece in world pixels: its foot at (x, y). */
    record Piece(double x, double y, int kind, double phase) {
    }

    static final class Shrine {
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

    final List<Shrine> shrines = new ArrayList<>();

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

    /** Ring radius in tiles (inside the ground the world builder clears, but an elite's barrier: 5-6 mini boss, 9 boss). */
    static double radius(int tier) {
        return tier == ELITE ? BARRIER : tier == MINI ? 4.0 : 6.5;
    }

    static void layOut(Shrine s, World w) {
        int ts = w.ts;
        List<Piece> list = new ArrayList<>();
        if (s.tier == ELITE) {
            markWaysIn(s, w, list);
            s.pieces = list;
            return;
        }
        int stones = s.tier == MINI ? 6 : 8;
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

    /** A pole where the barrier ends and where it begins again, going around it. */
    private static void markWaysIn(Shrine s, World w, List<Piece> list) {
        for (int i = 0; i < LOOKS; i++) {
            boolean before = isOpen(s, w, i - 1), here = isOpen(s, w, i), after = isOpen(s, w, i + 1);
            if (here && before != after) {
                double angle = i * 2 * Math.PI / LOOKS;
                add(list, w, s.x + Math.cos(angle) * BARRIER * w.ts, s.y + Math.sin(angle) * BARRIER * w.ts, TOTEM, i);
            }
        }
        list.sort((p, q) -> Double.compare(p.y(), q.y()));
    }

    private static boolean isOpen(Shrine s, World w, int look) {
        double angle = look * 2 * Math.PI / LOOKS;
        return !w.host.tileM.isSolidTile((int) (s.x / w.ts + Math.cos(angle) * BARRIER), (int) (s.y / w.ts + Math.sin(angle) * BARRIER));
    }

    private static void add(List<Piece> list, World w, double x, double y, int kind, double phase) {
        if (!w.host.tileM.isSolidTile((int) (x / w.ts), (int) (y / w.ts))) {
            list.add(new Piece(x, y, kind, phase));
        }
    }
}
