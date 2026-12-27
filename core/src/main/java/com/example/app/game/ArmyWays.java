package com.example.app.game;

import com.example.app.game.bots.BotShaman;

import java.util.HashMap;
import java.util.Map;

/** How the army of each shaman, the player's and the rivals', finds its way to its own: a path a side, never shared between two. */
final class ArmyWays {

    private final World w;
    private final ArmyWay player;
    private final Map<BotShaman, ArmyWay> rivals = new HashMap<>();

    ArmyWays(World w) {
        this.w = w;
        player = new ArmyWay(w);
    }

    /** That of a rival's side; null: the player's. */
    ArmyWay of(BotShaman bot) {
        return bot == null ? player : rivals.computeIfAbsent(bot, b -> new ArmyWay(w));
    }

    /** Once a step. */
    void update() {
        lead(player, w.player, w.army);
        for (BotShaman b : w.bots) {
            lead(of(b), b.unit, b.army);
        }
    }

    /** A rival far from everything is nowhere in the world, nor is its army. */
    private static void lead(ArmyWay way, Unit shaman, Army army) {
        way.update(shaman);
        if (shaman != null && shaman.active) {
            way.fetch(army.minions, shaman);
            way.fetch(army.heroes, shaman);
        }
    }
}
