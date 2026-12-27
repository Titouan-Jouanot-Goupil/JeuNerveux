package com.example.app.game;

import com.example.app.game.bots.BotShaman;

import java.util.List;
import java.util.stream.Stream;

/** A shaman and his side at the village: whether he is in there, who walks in with him, and how the others find their way about. */
final class Visit {

    final int team;
    private final World w;
    /** Null: the player's side. */
    private final BotShaman bot;
    /** Its shaman is inside the fence; his whole side goes in, to attack. */
    private boolean inside, attacks;
    /** The one that goes in with him. */
    private Unit companion;
    /** How his side reaches its places at the camp, and a rival's also its shaman near the village. */
    final ArmyWay ways;

    Visit(World w, BotShaman bot) {
        this.w = w;
        this.bot = bot;
        team = bot == null ? Unit.TEAM_PLAYER : bot.team;
        ways = new ArmyWay(w);
    }

    /** Null while he is not in the world. */
    Unit shaman() {
        return bot == null ? w.player : bot.unit;
    }

    private Army army() {
        return bot == null ? w.army : bot.army;
    }

    /** The shaman goes in and out of that fence; attacks: his whole side goes in after him. True when he has just come in. */
    boolean update(Fence fence, boolean attacks) {
        this.attacks = attacks;
        boolean was = inside;
        Unit p = shaman();
        inside = p != null && !p.dead && w.host.tileM.hasFence() && fence.isIn(p.x, p.y, was ? 1 : 0);
        companion = strongest();
        return inside && !was;
    }

    /** Once a step: the paths of his side lead to him, or to the fire of the camp while it waits there. */
    void lead(Unit fire) {
        ways.update(inside && !attacks ? fire : shaman());
    }

    /** Its shaman is in the village. */
    boolean isInside() {
        return inside;
    }

    /** Its whole side goes in, to attack. */
    boolean attacks() {
        return attacks;
    }

    Unit companion() {
        return companion;
    }

    List<Unit> own() {
        return Stream.concat(army().heroes.stream(), army().minions.stream()).filter(u -> !u.dead).toList();
    }

    private Unit strongest() {
        Unit best = null;
        double most = -1;
        for (Unit u : own()) {
            double power = Army.power(u);
            if (power > most) {
                most = power;
                best = u;
            }
        }
        return best;
    }

    /** It stays outside while its shaman is in there. */
    boolean leavesOut(Unit u) {
        return inside && !attacks && u != companion && !u.lent && u.team == team && u != shaman();
    }
}
