package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Action;
import com.example.app.core.Keys;
import com.example.app.debug.AutoPilot;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Pickup;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.PlayerBot;
import com.example.app.handler.Keybinds;

import java.util.Arrays;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The player's shaman played by a rival's brain ("play" in the debug panel), by the player's own rules. */
final class AutoPlayTest {

    private static HeadlessApp game() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.personalities", "KIND");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.maxStartZone", "1");
        return HeadlessApp.adventure(save);
    }

    /** The species of zone 1 it farms, as its shaman is now. */
    private static AnimalType hunts(PlayerBot bot) throws ReflectiveOperationException {
        var farm = BotShaman.class.getDeclaredMethod("farmSpecies", int.class);
        farm.setAccessible(true);
        bot.play(1 / 60.0);
        return (AnimalType) farm.invoke(bot, 0);
    }

    private static PlayerBot bot(World w) {

        return new PlayerBot(w, (AdventureMode) w.mode);
    }

    @Check("played by the autopilot, the player hunts, tames an army and grows")
    void plays() {
        int games = 0;
        // His luck in the first fights is not the question: alone, he may meet a beast that he only beats much later
        while (games < 3 && !growsSoon()) {
            games++;
        }
        isTrue("level 2 and creatures of his own within 5 minutes, in one game of three", games < 3);
    }

    private static boolean growsSoon() {
        HeadlessApp app = game();
        app.setAutoPilot(AutoPilot.live(app, "play", null));
        World w = app.world();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        for (int s = 0; s < 300 && (w.level < 2 || w.stats.captures == 0); s++) {
            app.steps(60);
        }
        return w.level >= 2 && w.stats.captures > 0;
    }

    @Check("played by the autopilot, a Hunter goes for the shooters its own learn from, as long as they do; others for the strongest species they beat")
    void trainsItsShooters() throws ReflectiveOperationException {
        HeadlessApp app = game();
        World w = app.world();
        w.level = 5;
        w.army.cap = World.armyCap(5, 0);
        while (!w.army.isFull()) {
            w.addStartingMinion(AnimalType.byId(w.army.minions.size() < 3 ? "mole" : "squirrel"));
        }
        PlayerBot bot = bot(w);
        isTrue("a mole or a beetle, not " + hunts(bot), hunts(bot).rung > AnimalType.byId("squirrel").rung);
        w.become(ShamanClass.HUNTER);
        same("the only shooter of zone 1", AnimalType.byId("squirrel"), hunts(bot));
        w.level = 1;
        for (int i = 0; i < 3; i++) {
            Unit u = new Unit(AnimalType.byId("squirrel"), Unit.TEAM_WILD, w.ts);
            u.setPosition(w.player.x + 2 * w.ts, w.player.y);
            w.addUnit(u);
            app.steps(1);
            w.level = 1;
            w.xp = 0;
            w.damage(u, 2 * u.hp, w.player);
            app.steps(1);
        }
        w.level = 1;
        isTrue("trained up to its level, it hunts " + hunts(bot), hunts(bot) != AnimalType.byId("squirrel"));
    }

    @Check("the autopilot holds the keys the player chose")
    void holdsHisKeys() {
        HeadlessApp app = game();
        Keybinds.bind(Action.RIGHT, 0, Keys.VK_K);
        try {
            app.setAutoPilot(AutoPilot.live(app, "play", null));
            boolean held = false;
            for (int i = 0; i < 20 * 60 && !held; i++) {
                app.steps(1);
                held = app.keyH.isDown(Keys.VK_K);
            }
            isTrue("his own key for the right", held);
        } finally {
            app.setAutoPilot(null);
            Keybinds.reset();
        }
    }

    @Check("played by the autopilot, the player who fell comes back by himself")
    void comesBack() {
        HeadlessApp app = game();
        app.setAutoPilot(AutoPilot.live(app, "play", null));
        World first = app.world();
        app.steps(60);
        first.damage(first.player, 1e30, null);
        for (int s = 0; s < 20 && (app.world() == null || app.world() == first); s++) {
            app.steps(60);
        }
        isTrue("a new run", app.world() != null && app.world() != first);
        isTrue("he is alive in it", !app.world().player.dead);
    }

    @Check("the player's bot buys ranks at his hut, with his own essence")
    void buysAtTheHut() {
        HeadlessApp app = game();
        World w = app.world();
        SaveData save = SaveData.get();
        save.essence = 500;
        double[] hut = ((AdventureMode) w.mode).huts().get(0);
        PlayerBot bot = bot(w);
        w.player.setPosition(hut[0], hut[1] + w.ts * 12);
        bot.play(1 / 60.0);
        isTrue("nothing bought away from it", Arrays.stream(save.upgrades).sum() == 0 && save.essence == 500);
        w.player.setPosition(hut[0], hut[1] + w.ts);
        for (int i = 0; i < 60; i++) {      // until it thinks again
            bot.play(1 / 60.0);
        }
        isTrue("ranks bought at it", Arrays.stream(save.upgrades).sum() > 0);
        isTrue("and paid for", save.essence < 500);
        isTrue("the ranks are his own", bot.rank(Upgrade.LEADERSHIP) == save.rank(Upgrade.LEADERSHIP));
    }

    @Check("the player's bot goes on to the next zone only once he beat the boss himself, whoever opened the gate")
    void goesOnAfterHisVictory() {
        World w = game().world();
        PlayerBot bot = bot(w);
        bot.play(1 / 60.0);
        w.level = 60;
        for (AnimalType t : AnimalType.values()) {
            w.heroes.kills[t.ordinal()] = 1000;
        }
        bot.play(1 / 60.0);
        w.host.tileM.openGate(0);
        isTrue("the rivals opened it: he stays", !bot.wantsNextZone());
        SaveData.get().bossDefeated[0] = true;
        isTrue("he beat it: he goes", bot.wantsNextZone());
    }

    @Check("the player's bot orders his army to fight only while a hostile rival is close")
    void ordersTheFight() {
        HeadlessApp app = game();
        World w = app.world();
        BotShaman rival = w.bots.get(0);
        rival.x = w.player.x;
        rival.y = w.player.y + 5 * w.ts;
        w.diplomacy.onAttack(rival.team, w.player.team);        // no talk of an alliance now
        for (int s = 0; s < 20 && rival.unit == null; s++) {
            app.steps(60);
        }
        PlayerBot bot = bot(w);
        rival.unit.setPosition(w.player.x + 4 * w.ts, w.player.y);
        w.diplomacy.onAttack(rival.team, w.player.team);
        isTrue("the rival is hostile", w.diplomacy.hostile(rival.team, w.player.team));
        bot.play(1 / 60.0);
        isTrue("one close by: the order", w.attackRivals);
        rival.unit.setPosition(w.player.x + 40 * w.ts, w.player.y);
        bot.play(1 / 60.0);
        isTrue("far away: no order", !w.attackRivals);
    }

    @Check("the player's bot walks on when his creatures strike what takes no notice of them")
    void leavesWhatIgnoresHim() {
        HeadlessApp app = game();
        World w = app.world();
        for (WildPack p : List.copyOf(w.packs)) {
            w.removePack(p);
        }
        Unit raider = w.spawnPack(AnimalType.byId("goblin_raider"), w.player.x + 3 * w.ts, w.player.y, 1, 30).leader();
        Unit mouse = new Unit(AnimalType.MOUSE, w.player.team, w.ts);
        mouse.setPosition(w.player.x + 2 * w.ts, w.player.y);
        w.addUnit(mouse);
        w.army.minions.add(mouse);
        PlayerBot bot = bot(w);
        boolean struck = false, near = false;
        for (int i = 0; i < 20 * 60; i++) {
            app.steps(1);
            bot.play(1 / 60.0);
            struck |= mouse.target == raider;
            near |= struck && bot.goal.equals("fighting");
        }
        isTrue("his mouse strikes it", struck);
        isTrue("he does not fight it", !near);
    }

    @Check("the player's bot leaves a dead end whose only way out passes by a guard")
    void leavesTheDeadEnd() {
        HeadlessApp app = game();
        World w = app.world();
        for (WildPack p : List.copyOf(w.packs)) {
            w.removePack(p);
        }
        for (int i = 0; i < 3; i++) {
            Unit mouse = new Unit(AnimalType.MOUSE, w.player.team, w.ts);
            mouse.setPosition(366.5 * w.ts, 1573 * w.ts);
            w.addUnit(mouse);
            w.army.minions.add(mouse);
        }
        w.player.setPosition(366.5 * w.ts, 1573 * w.ts);
        Unit guard = w.spawnPack(AnimalType.byId("hive_mother"), 373.5 * w.ts, 1561.5 * w.ts, 1, 0).leader();
        SaveData.get().essence = 500;       // ranks to buy at his hut, far away
        app.setAutoPilot(AutoPilot.live(app, "play", null));
        boolean out = false;
        for (int s = 0; s < 600 && !out; s++) {
            app.steps(60);
            guard.setPosition(373.5 * w.ts, 1561.5 * w.ts);
            guard.hp = guard.maxHp;
            w.player.hp = w.player.maxHp;       // the guard may hit him on the way: this is about the way out
            out = w.player.x < 358 * w.ts || w.player.y > 1582 * w.ts;      // past the walls around it, west or south
        }
        isTrue("out of it within 10 minutes", out);
    }

    @Check("the player's bot walks to a potion on the ground when it is hurt")
    void fetchesAPotion() {
        World w = game().world();
        for (WildPack p : List.copyOf(w.packs)) {
            w.removePack(p);
        }
        PlayerBot bot = bot(w);
        w.pickups.add(new Pickup(w.player.x - 3 * w.ts, w.player.y));
        w.player.hp = w.player.maxHp * 0.3;
        bot.play(1 / 60.0);
        isTrue("toward it", bot.moveX() < -0.5);
        w.player.hp = w.player.maxHp;
    }
}
