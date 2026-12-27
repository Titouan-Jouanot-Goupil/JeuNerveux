package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.Abilities;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Who heals, when and how fast; the shaman's three abilities. */
final class HealingTest {

    private static final double HEALTH = 1e6;

    private final HeadlessApp app;
    private final World w;

    HealingTest() {
        SaveData save = SaveData.create(5);
        save.bots.setProperty("bots.count", "0");
        save.bossDefeated[0] = save.gateOpen[0] = true;        // a second hut, far from the village
        app = HeadlessApp.adventure(save);
        w = app.world();
        w.player.baseMaxHp = w.player.maxHp = HEALTH;
        fromHut(30);
    }

    /** The shaman that many tiles from the second zone's camp hut. */
    private void fromHut(double tiles) {
        double[] hut = ((AdventureMode) w.mode).huts().getLast();
        w.player.setPosition(hut[0] + tiles * w.ts, hut[1]);
    }

    private Unit minion() {
        Unit m = w.addStartingMinion(AnimalType.WOLF);
        m.baseMaxHp = m.maxHp = HEALTH;
        return m;
    }

    private Unit wild(AnimalType t) {
        Unit u = w.spawnPack(t, w.player.x + 20 * w.ts, w.player.y, 1, 10).members.get(0);
        u.baseMaxHp = u.maxHp = HEALTH;
        return u;
    }

    /** The share of its health it gets back in a second, nobody near it. */
    private double healed(Unit u, boolean fighting) {
        u.hp = HEALTH / 2;
        for (int i = 0; i < 60; i++) {
            for (Unit other : List.copyOf(w.units)) {
                if (other.team == Unit.TEAM_WILD && other != u) {
                    w.takeOut(other);
                }
            }
            u.combatTimer = fighting ? 0 : 60;
            u.target = null;
            app.steps(1);
        }
        return u.hp / HEALTH - 0.5;
    }

    @Check("a wild creature heals 1% of its health a second, in a fight too; an elite, a mini boss and a boss 10% once out of it")
    void wildOnes() {
        for (AnimalType t : new AnimalType[]{AnimalType.WOLF, AnimalType.elitesOf(0).get(0), AnimalType.miniBossesOf(0).get(0), AnimalType.bossOfZone(0)}) {
            Unit u = wild(t);
            near(t.id + " in a fight", 0.01, healed(u, true), 0.001);
            near(t.id + " calm", t == AnimalType.WOLF ? 0.01 : 0.10, healed(u, false), 0.002);
            w.takeOut(u);
        }
    }

    @Check("a camp hut heals 10% a second of the shaman and of all its army within four tiles, in a fight too, and nobody further")
    void hut() {
        Unit m = minion();
        for (double tiles : new double[]{3.5, 6}) {
            fromHut(tiles);
            w.player.hp = HEALTH / 2;
            near("the army at " + tiles, tiles < 4 ? 0.10 : 0, healed(m, true), 0.002);
            fromHut(tiles);
            near("the shaman at " + tiles, tiles < 4 ? 0.10 : 0, healed(w.player, true), 0.002);
        }
    }

    @Check("away from a hut the shaman heals 1.5% a second once out of a fight for 7 seconds, its army not at all")
    void alone() {
        Unit m = minion();
        near("the army", 0, healed(m, false), 1e-9);
        near("the shaman in a fight", 0, healed(w.player, true), 1e-9);
        near("the shaman out of it", 0.015, healed(w.player, false), 0.001);
    }

    @Check("a level gained is one level, all the shaman's health back and as much essence as its number")
    void levelUp() {
        for (int level = 1; level <= 3; level++) {
            same("level", level, w.level);
            w.player.hp = 1;
            double essence = w.essenceEarned;
            w.gainXp(w.xpForNext() * 1.0001 / w.xpMul);
            same("one more", level + 1, w.level);
            same("full health", w.player.maxHp, w.player.hp);
            near("essence", level + 1, w.essenceEarned - essence, 1e-9);
        }
        w.gainXp((w.xpForNext() + World.xpToNext(w.level + 1)) * 1.0001 / w.xpMul);
        same("enough for two at once", 6, w.level);
    }

    @Check("Rally heals a quarter of each creature's and hero's health and 15% of the shaman's, once every 30 seconds")
    void rally() {
        Unit m = minion();
        w.heroes.kills[AnimalType.BEAR.ordinal()] = 1000;
        isTrue("a hero", w.heroes.deploy(AnimalType.BEAR));
        app.steps(1);
        Unit h = w.heroes.unitOf(AnimalType.BEAR);
        m.hp = m.maxHp / 2;
        h.hp = h.maxHp / 2;
        w.player.hp = w.player.maxHp / 2;
        isTrue("ready", w.abilities.use(Abilities.RALLY));
        near("a creature", 0.75, m.hp / m.maxHp, 1e-9);
        near("a hero", 0.75, h.hp / h.maxHp, 1e-9);
        near("the shaman", 0.65, w.player.hp / w.player.maxHp, 1e-9);
        isTrue("not twice", !w.abilities.use(Abilities.RALLY));
        w.abilities.update(29.9);
        isTrue("not before 30 seconds", !w.abilities.isReady(Abilities.RALLY));
        w.abilities.update(0.2);
        isTrue("then again", w.abilities.use(Abilities.RALLY));
    }

    @Check("War Cry makes the army hit half as hard again and run a fifth faster for 6 seconds; locked until the camp teaches it")
    void warCry() {
        Unit m = minion();
        app.steps(1);
        double blow = m.blow();
        w.abilities.unlocked[Abilities.WAR_CRY] = false;
        isTrue("locked", !w.abilities.use(Abilities.WAR_CRY));
        w.abilities.unlocked[Abilities.WAR_CRY] = true;
        isTrue("cried", w.abilities.use(Abilities.WAR_CRY));
        near("its blows", 1.5, m.blow() / blow, 1e-9);
        near("its pace", 1.2, m.buffSpeedMul, 1e-9);
        app.steps(59 * 6);
        near("until the end", 1.5, m.blow() / blow, 1e-9);
        app.steps(10);
        near("then as before", blow, m.blow(), 1e-9);
    }

    @Check("Spirit Bolt takes a tenth of the shaman's own health from every enemy within three tiles, whatever theirs, and from nobody else")
    void spiritBolt() {
        Unit m = minion();
        Unit close = wild(AnimalType.WOLF), boss = wild(AnimalType.bossOfZone(0)), far = wild(AnimalType.WOLF);
        fromHut(2);       // open ground
        m.setPosition(w.player.x, w.player.y + w.ts);
        close.setPosition(w.player.x + w.ts, w.player.y);
        boss.setPosition(w.player.x - w.ts, w.player.y);
        far.setPosition(w.player.x, w.player.y - 5 * w.ts);
        app.steps(1);
        for (Unit u : new Unit[]{close, boss, far, m, w.player}) {
            u.hp = u.maxHp;
        }
        w.abilities.unlocked[Abilities.SPIRIT_BOLT] = true;
        isTrue("cast", w.abilities.use(Abilities.SPIRIT_BOLT));
        near("a creature", HEALTH - w.player.maxToughness() / 10 / close.points.hard, close.hp, 1);
        near("a boss as much", HEALTH - w.player.maxToughness() / 10 / boss.points.hard, boss.hp, 1);
        near("out of reach", HEALTH, far.hp, 1e-6);
        near("its own creature", HEALTH, m.hp, 1e-6);
        near("itself", w.player.maxHp, w.player.hp, 1e-6);
    }
}
