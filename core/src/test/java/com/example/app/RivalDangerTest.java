package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.Behaviors;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;

/** How a live rival stays out of danger: the blows it sees coming, the guards that would beat it. */
final class RivalDangerTest {

    private final HeadlessApp app;
    private final World w;
    private final BotShaman b;
    /** Where it stands: open ground at the start of zone 1. */
    private final double x, y;

    RivalDangerTest() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.personalities", "KIND");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.maxStartZone", "1");
        app = HeadlessApp.adventure(save);
        w = app.world();
        app.villageAway();
        b = w.bots.get(0);
        int[] start = b.adv.groundsOf(AnimalType.MOUSE, 0);
        x = (start[0] + 0.5) * w.ts;
        y = (start[1] + 0.8) * w.ts;
    }

    /** It stands there with ten creatures of a species (null: alone), and with no plan about the elites and mini bosses. */
    private void live(AnimalType creatures) {
        b.stored.clear();
        b.stored.addAll(creatures == null ? List.of() : Collections.nCopies(10, creatures));
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        w.player.setPosition(x, y + 9 * w.ts);
        b.x = x;
        b.y = y;
        for (int i = 0; i < 20 * 60 && b.unit == null; i++) {
            app.steps(1);
        }
        for (AnimalType t : AnimalType.values()) {
            b.guardLater(t, 1e6);
        }
        b.unit.setPosition(x, y);
        b.dashCooldown = 0;
    }

    /** One step of the game with no other pack around than these. */
    private void step(WildPack... kept) {
        app.steps(1);
        for (WildPack p : List.copyOf(w.packs)) {
            if (!Arrays.asList(kept).contains(p)) {
                w.removePack(p);
            }
        }
    }

    @Check("a rival's shaman dashes through a charge it cannot outrun, unhurt")
    void dashesThroughACharge() {
        live(null);
        WildPack boars = w.spawnPack(AnimalType.byId("boar"), x + 5 * w.ts, y, 1, 30);
        Unit boar = boars.leader(), shaman = b.unit;
        double health = shaman.hp;
        for (int i = 0; i < 5 * 60 && !boar.dashHit; i++) {
            if (!boar.charging) {
                boar.setPosition(shaman.x + 3 * w.ts, shaman.y);    // beside it, ready to charge
                boar.target = shaman;
                boar.charging = true;
            }
            step(boars);
        }
        isTrue("the charge arrived", boar.dashHit);
        isTrue("it is alive and unhurt", !shaman.dead && shaman.hp >= health);
    }

    @Check("a rival's shaman walks out of a blast while the fuse burns")
    void leavesABlast() {
        live(AnimalType.byId("wildcat"));
        WildPack wisps = w.spawnPack(AnimalType.byId("wisp"), x + 1.2 * w.ts, y, 1, 30);
        Unit wisp = wisps.leader();
        wisp.maxHp = wisp.hp = wisp.hp * 20;     // it lives until its blast
        wisp.fuse = Behaviors.FUSE;
        b.dashCooldown = 60;                    // on foot
        Unit shaman = b.unit;
        double health = shaman.hp;
        for (int i = 0; i < 2 * 60 && !wisp.dead; i++) {
            for (Unit m : b.army.minions) {
                m.setPosition(x - 5 * w.ts, y);     // a blast hits few of them: none stands in its way
            }
            step(wisps);
        }
        isTrue("the blast came", wisp.dead);
        isTrue("it is alive and unhurt", !shaman.dead && shaman.hp >= health);
    }

    @Check("in the middle of a fight, a rival pulls back from a boss that would beat it")
    void pullsBackFromABoss() {
        live(AnimalType.byId("bee"));
        WildPack mice = w.spawnPack(AnimalType.MOUSE, x + 2 * w.ts, y, 1, 30), king = w.spawnPack(AnimalType.bossOfZone(0), x + 11 * w.ts, y, 1, 1);
        Unit mouse = mice.leader();
        mouse.dmg = 0;
        double tiles = 0;
        for (int i = 0; i < 10 * 60 && tiles <= 13; i++) {
            mouse.maxHp = mouse.hp = 1e6;       // the fight goes on, there
            mouse.setPosition(x + 2 * w.ts, y);
            king.leader().setPosition(x + 11 * w.ts, y);
            for (Unit m : b.army.minions) {
                m.setPosition(x + w.ts, y);
                m.target = mouse;
            }
            step(mice, king);
            tiles = king.leader().distanceTo(b.unit) / w.ts;
        }
        isTrue("it stands " + Math.round(tiles) + " tiles from the king", tiles > 13);
    }

    @Check("behind its creatures, a rival's shaman walks up less close to a foe that hits hard")
    void keepsClearOfAHardHitter() {
        live(AnimalType.byId("bee"));
        double soft = tilesFromAFoe(0), hard = tilesFromAFoe(b.unit.hp * 0.3);
        isTrue("soft " + soft + ", hard " + hard, hard > soft + 1.5);
    }

    /** How far its shaman stands from a creature that hits this hard, 4 seconds after its own went at it, 7 tiles ahead. */
    private double tilesFromAFoe(double damage) {
        WildPack pack = w.spawnPack(AnimalType.MOUSE, x + 2 * w.ts, y, 1, 30);
        Unit foe = pack.leader();
        foe.dmg = damage;
        b.unit.setPosition(x - 5 * w.ts, y);
        for (int i = 0; i < 4 * 60; i++) {
            foe.maxHp = foe.hp = 200;           // weak enough to mind their hits; healed at every step, it never falls
            foe.setPosition(x + 2 * w.ts, y);
            foe.atkTimer = 1;                   // it never strikes: its shaman's health stays the same
            for (Unit m : b.army.minions) {
                m.setPosition(x + w.ts, y);
                m.target = foe;
            }
            step(pack);
        }
        w.removePack(pack);
        return foe.distanceTo(b.unit) / w.ts;
    }

    @Check("a live rival fights its zone's boss from 60% odds on")
    void sureOfTheBoss() {
        live(AnimalType.strongestOf(0));
        int between = 0, good = 0;
        double full = b.army.minions.get(0).maxHp;
        for (double health = 0.1; health < 40; health *= 1.1) {
            step();
            for (Unit m : b.army.minions) {
                m.maxHp = m.hp = full * health;
            }
            b.unit.setPosition(x, y);
            b.level = b.level == 1 ? 2 : 1;     // its odds are worked out again
            double odds = b.bossOdds(0);
            isTrue("odds " + odds, b.bossReady() == odds >= 0.6);
            between += odds >= 0.45 && odds < 0.6 ? 1 : 0;
            good += odds >= 0.6 ? 1 : 0;
        }
        isTrue(between + " even fights, " + good + " good ones", between > 0 && good > 0);
    }

    /** Its odds against zone 1's boss, from a boss far too weak for its army to one far too strong. */
    private double[] oddsByStrength() {
        double[] odds = new double[12];
        for (int i = 0; i < odds.length; i++) {
            w.enemyMul = 0.1 * Math.pow(1.3, i);
            w.time += 60;       // it works them out again
            odds[i] = b.bossOdds(0);
        }
        w.enemyMul = 1;
        return odds;
    }

    @Check("far from the player, a rival has the same odds against a boss as when it stands there")
    void sameOddsFarAway() {
        b.level = Progression.entryLevel(1);
        b.stored.clear();
        b.stored.addAll(Collections.nCopies(10, AnimalType.strongestOf(0)));
        double[] far = oddsByStrength();
        live(AnimalType.strongestOf(0));
        double[] there = oddsByStrength();
        isTrue("sure of a weak boss, not of a strong one", there[0] > 0.9 && there[there.length - 1] < 0.1);
        for (int i = 0; i < far.length; i++) {
            near("boss " + i, there[i], far[i], 0.2);
        }
    }

    @Check("a rival counts the ally at its side when it judges a guard")
    void countsItsAlly() {
        live(AnimalType.MOUSE);
        w.player.dmg = 1e9;
        double alone = b.bossOdds(0);
        w.diplomacy.ally(b.team, Unit.TEAM_PLAYER, 300);
        step();
        double together = b.bossOdds(0);
        isTrue("alone " + alone + ", together " + together, alone < 0.1 && together > 0.9);
        w.player.setPosition(x, y + 60 * w.ts);
        step();
        isTrue("not from far away", b.bossOdds(0) < 0.1);
    }

    @Check("on its way, a rival walks around a boss that would beat it")
    void aroundTheLair() {
        live(AnimalType.byId("bee"));
        b.onBossDefeated(0);        // it goes on to zone 2
        w.host.tileM.openGate(0);
        int[] lair = b.adv.info().boss[0], gate = b.adv.entrance(1);
        double fromX = lair[0] * w.ts, fromY = lair[1] * w.ts, toX = gate[0] * w.ts, toY = gate[1] * w.ts;
        b.x = fromX;
        b.y = fromY;
        b.unit.setPosition(fromX, fromY);
        WildPack wolf = w.spawnPack(AnimalType.bossOfZone(5), (fromX + toX) / 2, (fromY + toY) / 2, 1, 1);
        double nearest = 1e9;
        for (int i = 0; i < 60 * 60 && b.unit != null && b.zone == 0; i++) {
            w.player.setPosition(b.unit.x, b.unit.y + 2 * w.ts);
            step(wolf);
            nearest = b.unit == null ? 0 : Math.min(nearest, wolf.leader().distanceTo(b.unit) / w.ts);
        }
        isTrue("in zone " + (b.zone + 1) + ", " + Math.round(nearest) + " tiles from the wolf at the nearest", b.zone == 1 && nearest > 12);
    }
}
