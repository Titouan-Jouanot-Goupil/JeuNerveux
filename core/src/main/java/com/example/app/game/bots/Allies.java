package com.example.app.game.bots;

import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.List;

/**
 * What allied shamans share: while they are in the same zone, all a kill of one brings is divided by their number, itself counted.
 * With one ally each gets half of its experience, essence and gold and half a kill for its hero; the creature itself can only join
 * one of them, drawn by lot. Not from one zone to another: the kills of an ally three zones ahead would carry a beginner past all
 * there is between.
 * <p>
 * And each keeps only a share of its power while they are together ({@link #powerKept}): their total is always under the sum, and little
 * over the strongest alone when the others are far weaker.
 */
public final class Allies {

    private final World w;

    public Allies(World w) {
        this.w = w;
    }

    /** Sides a and b are allied, their shamans in the same zone. */
    private boolean together(int a, int b) {
        return w.diplomacy.allied(a, b) && zoneOf(a) >= 0 && zoneOf(a) == zoneOf(b);
    }

    /** The zone a side's shaman stands in (-1: it fell, or it is on no zone). Far from the player, where its place is a rough one, the zone it plays. */
    private int zoneOf(int team) {
        double[] at = w.diplomacy.position(team);
        if (at == null) {
            return -1;
        }
        int zone = w.bots.get(0).adv.zoneAt(at[0], at[1]);
        BotShaman b = w.botOfTeam(team);
        return zone < 0 && b != null && b.unit == null ? b.zone : zone;
    }

    /** That side, then its allies in its zone. */
    public List<Integer> group(int team) {
        List<Integer> group = new ArrayList<>(List.of(team));
        for (int o = 0; o < Diplomacy.TEAMS; o++) {
            if (together(team, o)) {
                group.add(o);
            }
        }
        return group;
    }

    /** Seconds the shares of power hold before they are worked out again. */
    private static final double POWER_EVERY = 0.5;
    private final double[] kept = new double[Diplomacy.TEAMS], strength = new double[Diplomacy.TEAMS];
    private double workedOutAt = Double.NEGATIVE_INFINITY;

    /**
     * The share of its power each shaman of a group keeps, the same for all so that the strongest stays the strongest: 80% among equals, less
     * the more they differ (60% beside an ally of no weight, who is then not worth having).
     */
    private double share(List<Integer> group) {
        double sum = 0, greatest = 0;
        for (int team : group) {
            double power = w.diplomacy.fullPower(team);
            sum += power;
            greatest = Math.max(greatest, power);
        }
        return group.size() < 2 || greatest <= 0 ? 1 : 0.4 * (1 + sum / group.size() / greatest);
    }

    private void workOutPowers() {
        if (w.time >= workedOutAt && w.time - workedOutAt < POWER_EVERY) {
            return;
        }
        workedOutAt = w.time;
        for (int team = 0; team < Diplomacy.TEAMS; team++) {
            kept[team] = share(group(team));
            strength[team] = Progression.statMulOfPower(kept[team]);
        }
    }

    /** The share of its power that side keeps now: 1 without an ally in its zone. */
    public double powerKept(int team) {
        workOutPowers();
        return kept[team];
    }

    /** That share as a factor of what its side deals, and of the health it opposes to what it takes. */
    public double strength(int team) {
        workOutPowers();
        return strength[team];
    }

    /** The share of its power that side would keep beside this other one too. */
    public double powerKeptWith(int team, int other) {
        List<Integer> group = group(team);
        if (!group.contains(other)) {
            group.add(other);
        }
        return share(group);
    }

    /** One of them by lot: the creature that fell is its to tame. */
    private static int tamerOf(List<Integer> group) {
        return group.get(group.size() == 1 ? 0 : (int) (Math.random() * group.size()));
    }

    /** The wild creature v fell to that side: each of its group gets its share. */
    public void onKill(int killer, Unit v) {
        List<Integer> group = group(killer);
        int tamer = tamerOf(group);
        for (int team : group) {
            give(team, v, 1.0 / group.size(), team == tamer);
        }
    }

    private void give(int team, Unit v, double share, boolean tames) {
        if (team == Unit.TEAM_PLAYER) {
            w.reward(v, share, tames);
        } else {
            w.botOfTeam(team).onWildKilled(v, share, tames);
        }
    }

    /** The same for a creature a far rival killed on paper. */
    void onPaperKill(BotShaman killer, AnimalType t) {
        List<Integer> group = group(killer.team);
        double share = 1.0 / group.size();
        int tamer = tamerOf(group);
        killer.onPaperKill(t, share, killer.team == tamer);
        for (int team : group.subList(1, group.size())) {
            Unit v = new Unit(t, Unit.TEAM_WILD, w.ts);
            v.setPosition(killer.x, killer.y);
            give(team, v, share, team == tamer);
        }
    }

    /** That side beat the boss of a zone: so did each of its group, and the key of its gate is divided like the rest. */
    public void onBoss(int killer, int zone) {
        for (BotShaman b : w.bots) {
            if (together(killer, b.team)) {
                b.onBossDefeated(zone);
            }
        }
        if (together(killer, Unit.TEAM_PLAYER)) {
            w.bots.get(0).adv.onPlayerBeatBoss(zone, w.player.x, w.player.y - w.ts * 2);
        }
        ((AdventureMode) w.mode).keys().onBossFell(killer, zone);
    }
}
