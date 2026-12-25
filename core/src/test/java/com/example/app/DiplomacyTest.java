package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Alliances, contracts and wars between the shamans. */
final class DiplomacyTest {

    private static final int SLOT = 5, ME = Unit.TEAM_PLAYER;

    private static World world(String personalities) {
        return HeadlessApp.adventure(save(personalities)).world();
    }

    private static SaveData save(String personalities) {
        SaveData save = SaveData.create(SLOT);
        save.gold = 1_000_000;
        save.bots.setProperty("bots.personalities", personalities);
        save.bots.setProperty("bots.count", String.valueOf(personalities.split(",").length));
        save.bots.setProperty("bots.maxStartZone", "1");
        return save;
    }

    @Check("two allies at war with a third stop when nobody hits any more: they do not keep each other's war going")
    void alliesStop() {
        World w = world("HONORABLE,VENGEFUL");
        BotShaman a = w.bots.get(0), b = w.bots.get(1);
        a.x = 100 * w.ts;          // far from each other and from the player: nobody decides on a new fight
        b.x = 400 * w.ts;
        w.diplomacy.ally(a.team, b.team, 300);
        w.diplomacy.setHostile(a.team, ME, 25);
        w.diplomacy.update(1);
        isTrue("the ally joins", w.diplomacy.hostile(b.team, ME));
        for (int s = 0; s < 40; s++) {
            w.time++;
            w.diplomacy.update(1);
        }
        isTrue("over", !w.diplomacy.hostile(a.team, ME) && !w.diplomacy.hostile(b.team, ME));
    }

    @Check("the order to attack rivals makes no enemy by itself, whatever its personality: a rival answers the first hit")
    void orderAloneAngersNobody() {
        for (String personality : new String[]{"VENGEFUL", "KIND", "HONORABLE", "TRAITOR", "MERCENARY"}) {
            World w = rivalNear(personality);       // no creature of its own: it starts no fight
            BotShaman b = w.bots.get(0);
            w.attackRivals = true;
            for (int s = 0; s < 5; s++) {
                w.diplomacy.update(1);
                isTrue(personality + " is no enemy", !w.diplomacy.hostile(b.team, ME) && !w.diplomacy.grudge(b.team, ME));
                isTrue(personality + " does not flee", !w.diplomacy.avoids(b.team, ME));
                isTrue(personality + "'s creatures stay calm", (w.hostileMask(b.team) & 1 << ME) == 0);
            }
            isTrue("the army goes after " + personality, (w.hostileMask(ME) & 1 << b.team) != 0);
            w.diplomacy.onAttack(ME, b.team);
            isTrue(personality + " answers a hit", w.diplomacy.hostile(b.team, ME));
            same(personality + " swears revenge", personality.equals("VENGEFUL"), w.diplomacy.grudge(b.team, ME));
        }
    }

    @Check("an Honorable's challenge leaves the player 10 seconds, and is taken up at once by his first hit")
    void challengeWarning() {
        World w = rivalNear("HONORABLE", AnimalType.BEAR);
        BotShaman b = w.bots.get(0);
        for (boolean hit : new boolean[]{false, true}) {
            challenged(w, b);
            near("the warning", 10, w.diplomacy.challengeLeft(), 0.01);
            for (int s = 0; s < 9; s++) {
                w.time++;
                w.diplomacy.update(1);
                isTrue("no fight after " + (s + 1) + " s", !w.diplomacy.hostile(b.team, ME));
            }
            if (hit) {
                w.diplomacy.onAttack(ME, b.team);
                isTrue("taken up", w.diplomacy.hostile(b.team, ME));
            }
            w.time += 1.01;
            w.diplomacy.update(1);
            isTrue("the fight", w.diplomacy.hostile(b.team, ME));
            same("no warning any more", -1.0, w.diplomacy.challengeLeft());
            w.diplomacy.makePeace(b.team, ME);
            w.diplomacy.update(1);
            same("over", -1, w.diplomacy.challengeOf(b.team));
        }
    }

    @Check("an Honorable waits for the fight where it challenged; the player far away then has refused, and is told")
    void waitsForItsFight() {
        HeadlessApp app = appWithRivalNear("HONORABLE", AnimalType.BEAR);
        World w = app.world();
        BotShaman b = w.bots.get(0);
        w.packs.clear();
        challenged(w, b);
        double x = b.unit.x, y = b.unit.y;
        app.steps(8 * 60);
        near("tiles walked meanwhile", 0, Math.hypot(b.unit.x - x, b.unit.y - y) / w.ts, 1.5);
        b.unit.setPosition(w.player.x + 40 * w.ts, w.player.y);
        w.events.clear();
        w.time += 10;
        w.diplomacy.update(1);
        isTrue("refused", !w.diplomacy.hostile(b.team, ME));
        same("over", -1, w.diplomacy.challengeOf(b.team));
        isTrue("told", w.events.stream().anyMatch(e -> e.text().contains("challenge")));
    }

    @Check("an Honorable that loses the fight of its challenge fights on to the end: it does not run")
    void neverRunsFromItsDuel() {
        HeadlessApp app = appWithRivalNear("HONORABLE", AnimalType.BEAR);
        World w = app.world();
        BotShaman b = w.bots.get(0);
        challenged(w, b);
        w.time += 10;
        w.diplomacy.update(1);
        isTrue("the fight", w.diplomacy.hostile(b.team, ME));
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        b.army.minions.clear();
        b.potions = 0;
        for (int i = 0; i < 10 * 60; i++) {
            b.unit.hp = b.unit.maxHp * 0.1;     // its creatures fallen, badly hurt
            app.steps(1);
            List.copyOf(w.packs).forEach(w::removePack);
            isTrue("it runs: " + b.goal, !b.goal.contains("flee") && !b.goal.contains("retreat"));
        }
        isTrue("still at war", !b.unit.dead && w.diplomacy.hostile(b.team, ME));
        near("tiles from its foe", 0, b.unit.distanceTo(w.player) / w.ts, 2.5);
    }

    @Check("a rival whose army fell to another keeps away from it for 4 minutes, but not an Honorable; neither starts again for 10")
    void beatenInTheField() {
        for (String personality : new String[]{"KIND", "HONORABLE"}) {
            World w = world(personality + ",VENGEFUL");
            BotShaman loser = w.bots.get(0), victor = w.bots.get(1);
            loser.x = 100 * w.ts;
            victor.x = 400 * w.ts;
            w.diplomacy.breakAlliance(loser.team, victor.team);      // they may have met as they came
            w.diplomacy.setHostile(loser.team, victor.team, 600);
            w.diplomacy.beaten(loser.team, victor.team);
            isTrue("the war is over", !w.diplomacy.hostile(loser.team, victor.team));
            for (int s = 0; s < 599; s++) {
                if (s != 240) {
                    same(personality + " keeps away after " + s + " s", personality.equals("KIND") && s < 240, w.diplomacy.avoids(loser.team, victor.team));
                }
                isTrue("the victor does not", !w.diplomacy.avoids(victor.team, loser.team));
                w.time++;
                w.diplomacy.update(1);
                isTrue("no new fight after " + s + " s", !w.diplomacy.hostile(loser.team, victor.team));
            }
        }
    }

    private static World rivalNear(String personality, AnimalType... creatures) {
        return appWithRivalNear(personality, creatures).world();
    }

    /** A world with one rival, a real shaman 8 tiles from the player, of his level and with these creatures. */
    private static HeadlessApp appWithRivalNear(String personality, AnimalType... creatures) {
        SaveData save = save(personality);
        save.bots.setProperty("bots.alwaysReal", "true");
        HeadlessApp app = HeadlessApp.adventure(save);
        World w = app.world();
        BotShaman b = w.bots.get(0);
        for (int i = 0; i < 600 && b.unit == null; i++) {
            app.steps(1);
        }
        b.unit.setPosition(w.player.x + 8 * w.ts, w.player.y);
        b.level = w.level;
        b.army.minions.clear();
        for (AnimalType t : creatures) {
            b.army.minions.add(new Unit(t, b.team, w.ts));
        }
        return app;
    }

    /** Waits until bot b challenges the player: it decides on it by chance, every 3 minutes. */
    private static void challenged(World w, BotShaman b) {
        for (int i = 0; i < 1000 && w.diplomacy.challengeOf(b.team) != ME; i++) {
            w.time += 200;
            w.diplomacy.update(1);
        }
        same("challenged", ME, w.diplomacy.challengeOf(b.team));
    }

    @Check("a run left and taken up again keeps its contract, its grudges, the bell, the incense and the abilities' waits")
    void keptByASave() {
        World w = world("MERCENARY,VENGEFUL");
        int merc = w.bots.get(0).team, enemy = w.bots.get(1).team;
        w.diplomacy.playerHires(w.bots.get(0));
        same("hired", ME, w.diplomacy.employer(merc));
        w.diplomacy.onAttack(ME, enemy);
        isTrue("a grudge", w.diplomacy.grudge(enemy, ME));
        w.time += 100;
        w.sureTames = 2;
        w.calmTimer = 20;
        w.abilities.cooldown[1] = 12;
        w.mode.saveRun();

        World next = HeadlessApp.adventure(SaveData.select(SLOT)).world();
        same("still hired", ME, next.diplomacy.employer(merc));
        near("seconds left", 200, next.diplomacy.allianceLeft(merc, ME), 1);
        isTrue("still a grudge", next.diplomacy.grudge(enemy, ME) && !next.diplomacy.grudge(ME, enemy));
        same("bell", 2, next.sureTames);
        near("incense", 20, next.calmTimer, 1);
        near("ability", 12, next.abilities.cooldown[1], 1);
    }
}
