package com.example.app.game.bots;

import com.example.app.game.AnimalType;
import com.example.app.game.Unit;
import com.example.app.game.World;

/**
 * What allied shamans share: while both are in the same zone, a kill of one is a kill of the other too. Each gets all of it, as if
 * its own side had made it: experience, essence, gold, hero kills, a try to tame the creature, the way a boss opens.
 * Not from one zone to another: the kills of an ally three zones ahead would carry a beginner past all there is between.
 */
public final class Allies {

    private final World w;

    public Allies(World w) {
        this.w = w;
    }

    /** A kill of side a counts for side b too. */
    private boolean share(int a, int b) {
        return w.diplomacy.allied(a, b) && zoneOf(a) >= 0 && zoneOf(a) == zoneOf(b);
    }

    /** The zone a side's shaman stands in (-1: it fell, or it is on no zone). */
    private int zoneOf(int team) {
        double[] at = w.diplomacy.position(team);
        return at == null ? -1 : w.bots.get(0).adv.zoneAt(at[0], at[1]);
    }

    /** The wild creature v fell to that side, which has its own share already. */
    public void onKill(int killer, Unit v) {
        if (share(killer, Unit.TEAM_PLAYER)) {
            w.reward(v);
        }
        for (BotShaman b : w.bots) {
            if (share(killer, b.team)) {
                b.onWildKilled(v);
            }
        }
    }

    /** The same for a creature a far rival killed on paper. */
    void onPaperKill(BotShaman killer, AnimalType t) {
        for (int team = 0; team < Diplomacy.TEAMS; team++) {
            if (share(killer.team, team)) {
                Unit v = new Unit(t, Unit.TEAM_WILD, w.ts);
                v.setPosition(killer.x, killer.y);
                onKill(killer.team, v);
                return;
            }
        }
    }

    /** That side beat the boss of a zone. */
    public void onBoss(int killer, int zone) {
        for (BotShaman b : w.bots) {
            if (share(killer, b.team)) {
                b.onBossDefeated(zone);
            }
        }
        if (share(killer, Unit.TEAM_PLAYER)) {
            w.bots.get(0).adv.onPlayerBeatBoss(zone, w.player.x, w.player.y - w.ts * 2);
        }
    }
}
