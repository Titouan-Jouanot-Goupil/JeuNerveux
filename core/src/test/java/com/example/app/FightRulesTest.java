package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Phoenix;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The rules of a fight, in a real adventure without a window. */
final class FightRulesTest {

    private final HeadlessApp app;
    private final World w;

    FightRulesTest() {
        SaveData save = SaveData.create(3);
        save.bots.setProperty("bots.personalities", "HONORABLE");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.maxStartZone", "1");
        save.bots.setProperty("bots.alwaysReal", "true");
        app = HeadlessApp.adventure(save);
        w = app.world();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
        for (int i = 0; i < 600 && w.bots.get(0).unit == null; i++) {
            app.steps(1);
        }
    }

    private Unit add(AnimalType type, int team, double x, double y) {
        Unit u = new Unit(type, team, w.ts);
        u.setPosition(x, y);
        w.addUnit(u);
        return u;
    }

    private Unit minion(AnimalType type) {
        Unit m = add(type, Unit.TEAM_PLAYER, w.player.x + w.ts, w.player.y);
        w.army.minions.add(m);
        w.army.assignSlots();
        return m;
    }

    @Check("a weak venom after a strong one that ran out does its own damage, not the strong one's")
    void venom() {
        Unit viper = null;
        for (AnimalType t : AnimalType.values()) {
            if (t.has("venom")) {
                viper = new Unit(t, Unit.TEAM_WILD, w.ts);
                break;
            }
        }
        isTrue("a species has venom", viper != null);
        Unit v = minion(AnimalType.BEAR);
        w.behaviors.onHit(viper, v, 10_000);
        double strong = v.poisonDps;
        w.behaviors.onHit(viper, v, 10);
        near("the strongest counts while it lasts", strong, v.poisonDps, 1e-9);
        v.poisonTime = 0;
        w.behaviors.onHit(viper, v, 10);
        near("then the new one", strong / 1000, v.poisonDps, 1e-9);
    }

    private Unit rivalNextTo(Unit m) {
        BotShaman b = w.bots.get(0);
        isTrue("the rival is in the world", b.unit != null);
        b.unit.baseMaxHp = b.unit.maxHp = b.unit.hp = 1e9;
        b.unit.setPosition(m.x + w.ts, m.y);
        return b.unit;
    }

    @Check("the army leaves a rival alone, even one that attacks, until the player's order")
    void rivalsOnOrderOnly() {
        Unit m = minion(AnimalType.MOUSE);
        m.baseMaxHp = m.maxHp = m.hp = 1e9;
        app.steps(1);
        Unit rival = rivalNextTo(m);
        isTrue("no order at the start", !w.attackRivals);
        for (int i = 0; i < 90; i++) {
            w.damage(m, 1, rival);
            app.steps(1);
            isTrue("not its target", m.target != rival);
        }
        w.attackRivals = true;
        rivalNextTo(m);
        w.damage(m, 1, rival);
        same("on the order it hits back", rival, m.target);
        w.attackRivals = false;
        app.steps(20);
        isTrue("the rival still stands", !rival.dead);
        isTrue("the order taken back, it lets go", m.target != rival);
    }

    @Check("a wild creature that is hit fights back, and so does the army against it")
    void wildFightsBack() {
        Unit m = minion(AnimalType.BEAR);
        app.steps(1);
        Unit wolf = add(AnimalType.WOLF, Unit.TEAM_WILD, m.x + w.ts, m.y);
        w.damage(m, 1, wolf);
        same("the creature's target", wolf, m.target);
    }

    @Check("an enraged boss's copy comes back calm from a save, an ordinary creature as it was")
    void enrageNotKept() {
        AnimalType boss = AnimalType.bossOfZone(0);
        Unit b = w.restoreMinion(new SaveData.Minion(boss, false, 1, 100, 10, boss.atk * 0.5, boss.speed * 2, 1));
        near("attack", boss.atk, b.atkInterval, 1e-9);
        near("speed", boss.speed, b.speed, 1e-9);
        AnimalType wolf = AnimalType.WOLF;
        Unit c = w.restoreMinion(new SaveData.Minion(wolf, false, 1, 100, 10, wolf.atk * 0.9, wolf.speed * 1.1, 1));
        near("attack", wolf.atk * 0.9, c.atkInterval, 1e-9);
    }

    @Check("a unit taken out in the step it was added never enters the world")
    void takenOutAtOnce() {
        Unit u = add(AnimalType.WOLF, Unit.TEAM_WILD, w.player.x + 5 * w.ts, w.player.y);
        w.takeOut(u);
        app.steps(1);
        isTrue("not in the world", !w.units.contains(u));
    }

    @Check("the player's own win over the phoenix is the achievement, not a rival's")
    void phoenix() throws ReflectiveOperationException {
        var unit = Phoenix.class.getDeclaredField("unit");
        var phoenix = AdventureMode.class.getDeclaredField("phoenix");
        unit.setAccessible(true);
        phoenix.setAccessible(true);
        for (boolean byRival : new boolean[]{true, false}) {
            Unit bird = new Unit(AnimalType.byId(Phoenix.ID), Unit.TEAM_WILD, w.ts);
            unit.set(phoenix.get(w.mode), bird);
            if (byRival) {
                w.mode.onWildKilledByBot(bird, w.bots.get(0));
            } else {
                w.mode.onWildKilled(bird, w.player);
            }
            same(byRival ? "after a rival's win" : "after the player's", !byRival, Achievements.get().has(Achievements.Id.PHOENIX));
        }
    }

    @Check("an Honorable rival's challenge ends with its fight")
    void challengeEnds() {
        BotShaman b = w.bots.get(0);
        w.diplomacy.playerChallenges(b);
        w.attackRivals = false;
        same("challenged", Unit.TEAM_PLAYER, w.diplomacy.challengeOf(b.team));
        b.unit.setPosition(w.player.x + 60 * w.ts, w.player.y);
        w.time += 100;      // past the 90 s of an attack
        app.steps(120);
        same("over", -1, w.diplomacy.challengeOf(b.team));
    }
}
