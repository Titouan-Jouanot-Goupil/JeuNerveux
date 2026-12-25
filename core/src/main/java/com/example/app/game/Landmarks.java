package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * The interest points of the island, those that never move: where the elites, mini bosses and bosses stand, and the gates. How
 * well the player knows each one is a rule a kind in ui.properties (`map.<kind>`, {@link Shown}).
 */
public final class Landmarks {

    public enum Kind {
        GATE("gates"), MINI_BOSS("mini_bosses"), ELITE("elites"), BOSS("bosses");

        /** Its rules: whether the maps mark it, and on what ground. */
        final String shown, ground;

        Kind(String name) {
            shown = "show.map_" + name;
            ground = "map." + name;
        }
    }

    /** Unknown, known to be there but not what it is, or known. */
    public enum Known {
        NO, HINTED, SEEN
    }

    /** One of them, in tiles. `beaten`: its guard fell once, or the gate is open. `route`: a gate on the road. */
    public record Spot(Kind kind, int zone, int col, int row, boolean beaten, boolean route) {
    }

    private Landmarks() {
    }

    /** Every one of them, the least dangerous first (the last drawn is over the others). */
    static List<Spot> of(World w) {
        var tm = w.host.tileM;
        WorldInfo info = tm.regions.info;
        SaveData save = SaveData.get();
        List<Spot> gates = new ArrayList<>(), minis = new ArrayList<>(), all = new ArrayList<>();
        for (List<WorldInfo.Gate> list : List.of(info.gates, info.lairs)) {
            for (WorldInfo.Gate g : list) {
                boolean open = tm.isGateOpen(g.id);
                if (g.center != null) {
                    gates.add(new Spot(Kind.GATE, seen(save, g.b) ? g.b : g.a, g.center[0], g.center[1], open, g.route));
                }
                if (!g.route && g.guard != null) {
                    minis.add(new Spot(Kind.MINI_BOSS, g.a, g.guard[0], g.guard[1], open || save.keys[g.id] > 0, false));
                }
            }
        }
        all.addAll(gates);
        all.addAll(minis);
        for (int z = 0; z < info.zones; z++) {
            for (int[] e : info.eliteSpotsOf(z)) {
                all.add(new Spot(Kind.ELITE, z, e[0], e[1], false, false));
            }
        }
        for (int z = 0; z < info.zones; z++) {
            int[] b = info.boss[z];
            if (b != null) {
                all.add(new Spot(Kind.BOSS, z, b[0], b[1], z < save.bossDefeated.length && save.bossDefeated[z], false));
            }
        }
        return all;
    }

    /** What the player knows of a spot: on ground seen it shows as it is, in the dark as something, by the kind's rule. */
    static Known known(World w, Spot s) {
        String rule = s.kind.ground;
        if (w.fog == null || w.fog.isExploredTile(s.col, s.row)) {
            return Shown.has(rule, "explored") ? Known.SEEN : Known.NO;
        }
        if (w.fog.isGlimpsedTile(s.col, s.row)) {
            return Shown.has(rule, "glimpsed") ? Known.SEEN : Known.NO;
        }
        return Shown.has(rule, "anywhere") || Shown.has(rule, "entered") && seen(SaveData.get(), s.zone) ? Known.HINTED : Known.NO;
    }

    /** The player has been to its zone, or has seen that place, whatever the maps mark there. */
    static boolean found(World w, Spot s) {
        return s.beaten || seen(SaveData.get(), s.zone) || known(w, s) != Known.NO || w.fog == null || w.fog.isGlimpsedTile(s.col, s.row);
    }

    private static boolean seen(SaveData save, int zone) {
        return zone >= 0 && zone < save.zoneSeen.length && save.zoneSeen[zone];
    }
}
