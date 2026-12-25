package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The Ember Dragon beaten: the next cycle. */
final class CycleTest {

    private static SaveData save() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.personalities", "TRAITOR,KIND");
        save.bots.setProperty("bots.count", "2");
        save.bots.setProperty("bots.maxStartZone", "1");
        return save;
    }

    /** Both rivals far on, a run ended. */
    private static World played(SaveData save, boolean dragonBeaten) {
        HeadlessApp app = HeadlessApp.adventure(save);
        World w = app.world();
        app.steps(8 * 60);            // the rivals' save of every 10 seconds falls in the end's animation
        for (BotShaman b : w.bots) {
            b.level = 60;
            b.gold = 5000;
            b.bossBeaten[0] = b.bossBeaten[1] = b.bossBeaten[2] = true;
            b.keys[3] = 0.5;
        }
        save.gateOpen[2] = true;
        save.keys[3] = 0.5;
        w.bots.get(0).beatenByYou = true;
        w.level = 70;
        save.cycleWon = dragonBeaten;
        w.endRun(dragonBeaten, "The end");
        AdventureMode adventure = (AdventureMode) w.mode;
        adventure.keys().open(adventure.info().gates.get(0), w.bots.get(1));     // a rival at a gate while the end shows
        app.steps(4 * 60);
        return HeadlessApp.adventure(save).world();
    }

    @Check("in a new cycle the rivals start again: same names and characters, level 1, no boss beaten, gates shut")
    void rivalsStartAgain() {
        SaveData save = save();
        World w = HeadlessApp.adventure(save).world();
        String names = w.bots.get(0).name + w.bots.get(1).name;
        World next = played(save, true);
        same("cycle", 1, save.cycle);
        same("the player's level", 1, next.level);
        same("rivals", 2, next.bots.size());
        same("names", names, next.bots.get(0).name + next.bots.get(1).name);
        same("characters", "TRAITOR KIND", next.bots.get(0).personality + " " + next.bots.get(1).personality);
        for (BotShaman b : next.bots) {
            same(b.name + " level", 1, b.level);
            same(b.name + " zone", 0, b.zone);
            isTrue(b.name + " bosses", !b.bossBeaten[0] && !b.bossBeaten[2]);
            isTrue(b.name + " gold", b.gold < 100);
            same(b.name + " keys", 0.0, b.keys[3]);
        }
        isTrue("the player's win over a rival still counts", next.bots.get(0).beatenByYou && !next.bots.get(1).beatenByYou);
        for (int z = 0; z < 3; z++) {
            isTrue("gate of zone " + (z + 1), !next.host.tileM.isGateOpen(z));
        }
        same("the player's keys", 0.0, save.keys[3]);
    }

    @Check("in a harder cycle a rival earns what the player earns and knows its foes are stronger")
    void rivalsInTheSecondCycle() {
        SaveData save = save();
        save.cycle = 1;
        World w = HeadlessApp.adventure(save).world();
        BotShaman b = w.bots.get(0);
        AnimalType t = AnimalType.BEAR;
        b.level = 60;       // no level gained, which brings essence too
        double gold = b.gold, essence = b.essence;
        b.onWildKilled(new Unit(t, Unit.TEAM_WILD, w.ts), 1, true);
        near("gold", t.gold * 1.25, b.gold - gold, 1e-9);
        near("essence", t.essence * 1.25, b.essence - essence, 1e-9);
        AnimalType boss = AnimalType.bossOfZone(0);
        b.stored.clear();        // the bear may have joined it
        w.enemyMul = 1;
        for (b.level = 1; b.oddsAgainst(boss) < 0.4; b.level++) {
            isTrue("a level good enough", b.level < 100);
        }
        double odds = b.oddsAgainst(boss);
        w.enemyMul = 1.5;
        isTrue("a boss is harder than in the first cycle", b.oddsAgainst(boss) < odds - 0.1);
    }

    @Check("a boss a rival beats far from the player brings it what any other kill does")
    void bossOnPaper() throws ReflectiveOperationException {
        World w = HeadlessApp.adventure(save()).world();
        w.enemyMul = 1e-6;       // as easy as can be
        BotShaman b = w.bots.get(0);
        AnimalType boss = AnimalType.bossOfZone(0);
        b.ranks[Upgrade.FORTUNE.ordinal()] = 5;
        b.level = 90;       // far above the boss: hardly any experience
        double essence, xp;
        var fight = BotShaman.class.getDeclaredMethod("farBossFight", int.class);
        fight.setAccessible(true);
        do {        // never quite sure: 95% at most
            b.dead = false;
            essence = b.essence;
            xp = b.xp;
            fight.invoke(b, 0);
        } while (b.bossKills == 0);
        same("beaten", 1, b.bossKills);
        near("essence, half more with Fortune 5", boss.essence * 1.5, b.essence - essence, 1e-9);
        isTrue("less experience than at the boss's level, not " + (b.xp - xp), b.xp - xp < boss.xp * 0.5);
    }

    @Check("without the dragon beaten the player keeps their level and the rivals go on as they were")
    void rivalsGoOn() {
        SaveData save = save();
        World next = played(save, false);
        same("the player's level, after a death too", 70, next.level);
        same("cycle", 0, save.cycle);
        same("level", 60, next.bots.get(0).level);
        isTrue("bosses", next.bots.get(0).bossBeaten[2]);
        isTrue("gate of zone 3 open", next.host.tileM.isGateOpen(2));
        isTrue("gate of zone 1, opened once the run was over, shut", !next.host.tileM.isGateOpen(0));
        same("the player's half key", 0.5, save.keys[3]);
        same("the rival's half key", 0.5, next.bots.get(0).keys[3]);
    }
}
