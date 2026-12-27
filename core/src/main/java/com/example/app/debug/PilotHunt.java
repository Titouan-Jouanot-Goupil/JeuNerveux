package com.example.app.debug;

import com.example.app.core.Keys;
import com.example.app.game.AdventureMode;
import com.example.app.game.NearPath;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.world.WorldInfo;

/**
 * The hunting autopilot: fights the packs its army can beat, retreats when hurt, fights the zone's boss when strong, then
 * walks through the gate it opened. At the boss (mode "boss") it stays at the lair and fights the boss every time it comes back.
 */
final class PilotHunt {
    private static final double THINK_EVERY = 0.3, HURT = 0.35;
    private final Pilot pilot;
    private final boolean atBoss;
    private final NearPath path = new NearPath();
    private double thinkTimer;
    private int dx, dy;
    private double lastX, lastY, stuckTimer, escapeTimer;
    private double roamTimer, roamX, roamY;
    /** The creature it went for, and one it could not reach, left alone for a while. */
    private Unit prey, ignored;
    private double ignoreTimer;

    PilotHunt(Pilot pilot, boolean atBoss) {
        this.pilot = pilot;
        this.atBoss = atBoss;
    }

    void drive(World w, double dt) {
        thinkTimer -= dt;
        ignoreTimer -= dt;
        if (escapeTimer > 0) {
            escapeTimer -= dt;
        } else if (thinkTimer <= 0 && (dx != 0 || dy != 0)) {
            leaveObstacle(w);
        }
        if (escapeTimer <= 0 && thinkTimer <= 0) {
            thinkTimer = THINK_EVERY;
            think(w);
        }
        Unit p = w.player;
        boolean cast = p.combatTimer < 1 && thinkTimer > 0.15;
        pilot.press(Keys.VK_1, cast && p.hpRatio() < 0.6);
        pilot.press(Keys.VK_2, cast);
        pilot.press(Keys.VK_3, cast);
        if (thinkTimer < 0.25) {
            pilot.press(Keys.VK_SPACE, false);
        }
        pilot.walk(dx, dy);
    }

    /** Stuck for a moment: walk sideways for a while to get around the obstacle, and leave that prey alone. */
    private void leaveObstacle(World w) {
        Unit p = w.player;
        stuckTimer = Math.hypot(p.x - lastX, p.y - lastY) < w.ts * 0.2 ? stuckTimer + THINK_EVERY : 0;
        lastX = p.x;
        lastY = p.y;
        if (stuckTimer > 0.6) {
            stuckTimer = 0;
            escapeTimer = 1.2;
            ignored = prey;
            ignoreTimer = 10;
            int sideX = dy != 0 ? side() : 0, sideY = dx != 0 ? side() : 0;
            dx = sideX;
            dy = sideY;
        }
    }

    private static int side() {
        return Math.random() < 0.5 ? 1 : -1;
    }

    private void think(World w) {
        Unit p = w.player;
        int zone = Pilot.zoneOf(w, p.x, p.y);
        WorldInfo map = Pilot.map(w);
        boolean mapped = map != null && zone >= 0 && zone < map.zones;
        int[] gate = mapped ? map.gate[zone] : null, lair = mapped ? map.boss[zone] : null;
        boolean strong = atBoss || w.army.size() >= w.army.cap - 1 && w.level >= 5 + zone * 5;
        Unit boss = strong ? bossOf(w, zone) : null;
        prey = boss != null ? boss : weakPack(w, zone);
        if (atBoss && boss == null && lair != null && Math.hypot(lair[0] * w.ts - p.x, lair[1] * w.ts - p.y) > w.ts * 6) {
            prey = null;        // wait at the lair (the boss appears when its timer is over)
            roamX = lair[0] * w.ts + w.ts / 2.0;
            roamY = lair[1] * w.ts + w.ts / 2.0;
            roamTimer = 1;
        }
        boolean hurt = p.hpRatio() < HURT;
        int[] key = mapped && w.mode instanceof AdventureMode adv ? beforeGate(adv, zone) : null;
        double[] to;
        if (strong && !atBoss && !hurt && gate != null && !w.host.tileM.isSolidTile(gate[0], gate[1])) {
            to = throughGate(w, gate, lair);
        } else if (key != null && !hurt) {
            to = new double[]{(key[0] + 0.5) * w.ts, (key[1] + 0.5) * w.ts};
        } else if (hurt && prey != null) {
            to = new double[]{p.x - (prey.x - p.x), p.y - (prey.y - p.y)};
            pilot.press(Keys.VK_SPACE, true);
        } else if (prey != null) {
            to = new double[]{prey.x, prey.y};
        } else {
            to = roam(w);
        }
        if (!hurt && Math.hypot(to[0] - p.x, to[1] - p.y) > w.ts * 2.5) {
            to = path.next(w, p, to[0], to[1], w.host.tileM::isSolidTile);
        }
        dx = Pilot.direction(to[0] - p.x, w.ts * 0.5);
        dy = Pilot.direction(to[1] - p.y, w.ts * 0.5);
        if (Math.random() < 0.1) {
            dx = (int) (Math.random() * 3) - 1;
        }
    }

    /** Before the shut gate of that zone it has the key of, null without one. */
    private static int[] beforeGate(AdventureMode adv, int zone) {
        WorldInfo.Gate gate = adv.keys().toOpen(SaveData.get().keys, zone);
        return gate == null ? null : adv.beforeGate(gate);
    }

    private static boolean wildIn(World w, Unit u, int zone) {
        return u.team == Unit.TEAM_WILD && !u.dead && Pilot.zoneOf(w, u.x, u.y) == zone;
    }

    private static Unit bossOf(World w, int zone) {
        Unit boss = null;
        for (Unit u : w.units) {
            if (u.boss && wildIn(w, u, zone)) {
                boss = u;
            }
        }
        return boss;
    }

    /** The nearest creature, packs much weaker than the army first (a pack of the next species is a coin flip). */
    private Unit weakPack(World w, int zone) {
        double power = armyPower(w);
        Unit best = null;
        double bestScore = Double.MAX_VALUE;
        for (Unit u : w.units) {
            if (u.boss || u == ignored && ignoreTimer > 0 || !wildIn(w, u, zone)) {
                continue;
            }
            int n = u.pack != null ? Math.max(1, u.pack.members.size()) : 1;
            double packPower = u.maxToughness() * u.force() * n * n;
            double danger = 4 * packPower / Math.max(1, power);
            double score = w.player.distanceTo(u) * (1 + danger);
            if (score < bestScore) {
                bestScore = score;
                best = u;
            }
        }
        return best;
    }

    /** Strength of the army (total health x total damage), to stay away from packs that would wipe it. */
    private static double armyPower(World w) {
        double hp = w.player.maxToughness() * 0.25, dmg = w.player.force();      // the shaman stays behind his army
        for (Unit m : w.army.minions) {
            hp += m.maxToughness();
            dmg += m.force();
        }
        for (Unit h : w.army.heroes) {
            hp += h.maxToughness();
            dmg += h.force();
        }
        return hp * dmg;
    }

    /** Five tiles past the gate, away from the boss's lair. */
    private static double[] throughGate(World w, int[] gate, int[] lair) {
        double ox = gate[0] - (lair != null ? lair[0] : gate[0]), oy = gate[1] - (lair != null ? lair[1] : gate[1]);
        double len = Math.max(0.01, Math.hypot(ox, oy));
        return new double[]{(gate[0] + ox / len * 5) * w.ts, (gate[1] + oy / len * 5) * w.ts};
    }

    /** Nothing to fight around: to a random spot, another one every 8 s. */
    private double[] roam(World w) {
        roamTimer -= THINK_EVERY;
        if (roamTimer <= 0) {
            roamTimer = 8;
            double a = Math.random() * Math.PI * 2;
            roamX = w.player.x + Math.cos(a) * w.ts * 25;
            roamY = w.player.y + Math.sin(a) * w.ts * 25;
        }
        return new double[]{roamX, roamY};
    }
}
