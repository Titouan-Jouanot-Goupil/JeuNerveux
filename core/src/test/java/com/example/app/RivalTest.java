package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.RivalSave;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** How a rival crosses the island. */
final class RivalTest {

    private final HeadlessApp app;
    private final World w;
    private final BotShaman b;

    RivalTest() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.personalities", "KIND");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.maxStartZone", "1");
        app = HeadlessApp.adventure(save);
        w = app.world();
        b = w.bots.get(0);
        int[] gate = b.adv.entrance(1);
        b.x = (gate[0] + 0.5) * w.ts;
        b.y = (gate[1] - 3) * w.ts;
        b.zone = 0;
    }

    /** The pace that zone's guards would have (AnimalType.GUARD_POWER), so that a scene does not hang on how long zones last today. */
    private void guards(int zone, double pace) {
        w.enemyMul = Progression.statMulOfPower(pace / AnimalType.GUARD_POWER[zone]);
    }

    /** Its side: ten creatures of a species. */
    private void army(AnimalType t) {
        b.stored.clear();
        b.stored.addAll(Collections.nCopies(10, t));
    }

    /** The elite or mini boss it goes for with the army it has now: it thinks its fights over again after a while, one a step. */
    private AnimalType guardItWants() {
        w.time += 60;
        for (AnimalType ignored : AnimalType.values()) {
            b.nextGuard();
            w.time += 0.01;
        }
        return b.nextGuard();
    }

    /** The zone it plays after a while. */
    private int zoneAfter(int seconds) {
        for (int i = 0; i < seconds * 60 && !b.dead; i++) {
            app.steps(1);
        }
        return b.zone;
    }

    @Check("a rival that beat its zone's boss opens the gate with its key and goes on at once, whatever its level and army")
    void onAfterTheBoss() {
        army(AnimalType.MOUSE);
        isTrue("not before", !b.wantsNextZone());
        b.onBossDefeated(0);
        isTrue("not before the gate is open", !b.wantsNextZone());
        same("the zone it has earned", 0, b.earnedZone());
        b.adv.keys().onBossFell(b.team, 0);
        b.adv.keys().open(b.adv.info().gateById(0), b);
        isTrue("at once", b.wantsNextZone());
        same("the zone it has earned", 1, b.earnedZone());
    }

    @Check("far from the player, a rival with the key of a gate is there at once")
    void opensItsGateFarAway() {
        WorldInfo.Gate side = b.adv.info().gates.stream().filter(g -> !g.route && g.a == 0).findFirst().orElseThrow();
        b.keys[side.id] = 1;
        app.steps(60);
        isTrue("on paper", b.unit == null);
        isTrue("open", w.host.tileM.isGateOpen(side.id));
    }

    @Check("a rival with the key of its zone's gate walks up to it and opens it for everyone")
    void opensItsGate() {
        army(AnimalType.strongestOf(1));
        b.onBossDefeated(0);
        b.adv.keys().onBossFell(b.team, 0);
        int[] lair = b.adv.info().boss[0];
        b.x = (lair[0] + 0.5) * w.ts;
        b.y = (lair[1] + 0.5) * w.ts;
        w.player.setPosition(b.x, b.y + 5 * w.ts);
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
        int seconds = 0;
        for (; seconds < 90 && !w.host.tileM.isGateOpen(0); seconds++) {
            app.steps(60);
            if (b.unit != null) {
                b.unit.hp = b.unit.maxHp;
            }
        }
        isTrue("open after " + seconds + " s", w.host.tileM.isGateOpen(0) && seconds > 2);
        same("its key", 0.0, b.keys[0]);
        same("no waystone for a player who did not beat the boss", 0, SaveData.get().startZone(10));
    }

    @Check("a rival with half a key beats the boss again for the rest")
    void theOtherHalf() {
        army(AnimalType.strongestOf(1));
        b.level = 60;
        b.onBossDefeated(0);
        b.keys[0] = 0.5;
        w.time += 120;
        isTrue("again", b.bossAgain());
        b.keys[0] = 1;
        w.host.tileM.openGate(0);
        isTrue("not once it can go on", !b.bossAgain());
    }

    @Check("the zone before is only ground a rival crosses on the way to a place in its own: it leaves zone 8's entrance")
    void leavesTheEntrance() {
        for (int z = 0; z < 7; z++) {
            b.bossBeaten[z] = true;
            w.host.tileM.openGate(z);
        }
        int[] gate = b.adv.entrance(7);
        b.zone = 7;
        b.level = 31;
        b.stored.clear();
        b.stored.addAll(Collections.nCopies(26, AnimalType.byId("glow_slime")));
        b.x = (gate[0] + 0.5) * w.ts;
        b.y = (gate[1] + 0.5) * w.ts;
        w.player.setPosition(b.x, b.y + 5 * w.ts);
        double tiles = 0;
        for (int i = 0; i < 60 * 60 && tiles < 25; i++) {
            app.steps(1);
            for (WildPack p : List.copyOf(w.packs)) {
                w.removePack(p);                    // nobody to fight: it walks to the grounds of its prey
            }
            tiles = Math.hypot(b.x / w.ts - gate[0], b.y / w.ts - gate[1]);
        }
        isTrue("a minute later it is " + Math.round(tiles) + " tiles from the entrance", tiles >= 25);
    }

    @Check("a rival that cannot beat a boss goes on through a gate opened by another once it beats the species behind it")
    void onWithoutTheBoss() {
        army(AnimalType.strongestOf(1));
        isTrue("not while the gate is shut", !b.wantsNextZone());
        w.host.tileM.openGate(0);
        isTrue("open, and its creatures beat zone 2's", b.wantsNextZone());
        army(AnimalType.MOUSE);
        isTrue("not with mice", !b.wantsNextZone());
    }

    @Check("too weak for the zone it went on to, a rival farms the one before until it beats the species there")
    void backUntilStrongEnough() {
        army(AnimalType.MOUSE);
        b.onBossDefeated(0);
        w.host.tileM.openGate(0);
        b.zone = 1;
        same("too weak: back to zone 1", 0, b.farmZone());
        b.turnsBack();
        b.zone = 0;
        isTrue("it does not go straight on again", !b.wantsNextZone());
        army(AnimalType.strongestOf(1));
        isTrue("strong enough now", b.wantsNextZone());
    }

    @Check("a rival calls a beaten mini boss back as the player does: 10 s inside its ring")
    void callsBack() {
        int[] spot = b.adv.guardSpot(0, AnimalType.miniBossesOf(0).get(0));
        double x = (spot[1] + 0.5) * w.ts, y = (spot[2] + 2) * w.ts;
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
        w.player.setPosition(x, y);
        for (int i = 0; i < 600 && b.adv.guardUnit(spot[0]) == null; i++) {
            app.steps(1);
        }
        w.damage(b.adv.guardUnit(spot[0]), 1e12, w.player);
        app.steps(2);
        isTrue("away for minutes", b.adv.guardRespawnLeft(spot[0]) > 100);
        w.player.setPosition(x + 12 * w.ts, y);         // out of the ring: only the rival stands in it
        for (int i = 0; i < 20 * 60 && b.unit == null; i++) {      // it may have fallen on its way meanwhile
            b.x = x;
            b.y = y;
            app.steps(1);
        }
        isTrue("the rival is there", b.unit != null);
        b.unit.baseMaxHp = b.unit.maxHp = b.unit.hp = 1e9;
        for (int i = 0; i < 9 * 60; i++) {
            b.unit.setPosition(x, y);
            app.steps(1);
        }
        isTrue("not before 10 s", b.adv.guardUnit(spot[0]) == null);
        for (int i = 0; i < 3 * 60; i++) {
            b.unit.setPosition(x, y);
            app.steps(1);
        }
        isTrue("back", b.adv.guardUnit(spot[0]) != null);
    }

    @Check("of two mini bosses it beats, a rival takes the one that makes it grow faster: called back on the spot before a long walk")
    void staysWithTheNearestMini() {
        List<AnimalType> minis = AnimalType.miniBossesOf(0);
        b.level = Progression.entryLevel(1);
        army(AnimalType.strongestOf(1));
        for (AnimalType mini : minis) {
            int[] spot = b.adv.guardSpot(0, mini);
            b.x = (spot[1] + 0.5) * w.ts;
            b.y = (spot[2] + 2) * w.ts;
            Arrays.fill(b.heroKills, 0);
            b.heroKills[mini.ordinal()] = 1;       // beaten already, the other never
            same("beside " + mini.displayName, mini, guardItWants());
        }
        guards(0, 5);
        army(AnimalType.MOUSE);
        isTrue("with mice against strong ones, none", guardItWants() == null);
    }

    @Check("a rival counts the creatures a fight costs: it pays them for a mini boss's hero, not for one more copy of it")
    void countsWhatAFightCosts() {
        guards(5, 1);        // an army without mini bosses' heroes beats them with ease
        b.zone = 5;
        b.level = Progression.entryLevel(6);
        for (Upgrade u : Upgrade.values()) {
            b.ranks[u.ordinal()] = u.maxRank;       // nothing left to buy at a camp
        }
        AnimalType yak = AnimalType.byId("rockhide_yak");      // no copy of a guard of the zone is stronger
        List<AnimalType> learnt = new ArrayList<>(AnimalType.elitesOf(5));
        b.stored.addAll(Collections.nCopies(b.armyCap(), yak));
        learnt.add(AnimalType.strongestOf(5));
        learnt.forEach(t -> b.heroKills[t.ordinal()] = 1_000_000);
        b.deployHeroes();
        for (AnimalType mini : AnimalType.miniBossesOf(5)) {
            int[] spot = b.adv.guardSpot(5, mini);
            b.x = (spot[1] + 0.5) * w.ts;       // even beside it
            b.y = (spot[2] + 2) * w.ts;
            b.stored.clear();
            b.stored.addAll(Collections.nCopies(b.armyCap(), yak));
            AnimalType next = guardItWants();
            isTrue("a mini boss whose hero it has not, not " + next, next != null && next.isMiniBoss());
            AnimalType.miniBossesOf(5).forEach(t -> b.heroKills[t.ordinal()] = 1_000_000);       // nothing left to learn from them
            isTrue("its odds are good: " + b.fightOdds(mini), b.fightOdds(mini) > 0.9);
            next = guardItWants();
            isTrue("with their heroes, not " + next, next == null || next.isElite());
            AnimalType.miniBossesOf(5).forEach(t -> b.heroKills[t.ordinal()] = 0);
        }
    }

    @Check("once its strength stops growing, a rival hunts for its level: an elite or a mini boss only for a hero it has not")
    void huntsForItsLevel() {
        guards(5, 1.8);      // an army of the zone's strongest species beats them without heroes
        AnimalType mini = AnimalType.miniBossesOf(5).get(0);
        int[] spot = b.adv.guardSpot(5, mini);
        b.zone = 5;
        b.level = Progression.entryLevel(6);
        b.x = (spot[1] + 0.5) * w.ts;
        b.y = (spot[2] + 2) * w.ts;
        b.stored.clear();
        b.stored.addAll(Collections.nCopies(b.armyCap(), AnimalType.strongestOf(5)));
        for (List<AnimalType> guards : List.of(AnimalType.elitesOf(5), AnimalType.miniBossesOf(5))) {
            guards.forEach(t -> b.heroKills[t.ordinal()] = 1_000_000);
        }
        b.deployHeroes();
        same("while it grows", mini, b.nextGuard());
        b.zoneTime = 21 * 60;
        isTrue("then not " + b.nextGuard(), b.nextGuard() == null);
        b.heroKills[mini.ordinal()] = 0;
        b.deployHeroes();
        same("but for a hero it has not", mini, b.nextGuard());
    }

    @Check("a rival hunts when no elite and no mini boss makes it grow faster")
    void huntsWhenGuardsBringLess() {
        army(AnimalType.bossOfZone(3));     // no creature of zone 1 is worth a place among them
        for (AnimalType t : AnimalType.values()) {
            b.heroKills[t.ordinal()] = 1_000_000;       // and every hero is at its last level
        }
        int[] farAway = b.adv.entrance(5);              // what it hunts meanwhile brings more than a guard so far away
        b.x = (farAway[0] + 0.5) * w.ts;
        b.y = (farAway[1] + 0.5) * w.ts;
        isTrue("not " + b.nextGuard(), b.nextGuard() == null);
    }

    @Check("the grounds a rival walks to are clear of the zone's boss, on the near side of its lair")
    void groundsAwayFromTheBoss() {
        for (AnimalType t : AnimalType.values()) {
            if (t.isRegular() && t.zone < b.adv.info().zones) {
                int[] grounds = b.adv.groundsOf(t, t.zone), boss = b.adv.info().boss[t.zone];
                double tiles = Math.hypot(grounds[0] - boss[0], grounds[1] - boss[1]);
                isTrue(t.displayName + ": " + Math.round(tiles) + " tiles from the boss", tiles >= 25);
                isTrue(t.displayName + " before the lair", b.adv.roadProgress(t.zone, grounds[0], grounds[1])
                        < b.adv.roadProgress(t.zone, boss[0], boss[1]));
            }
        }
    }

    @Check("a rival does not hunt beside a boss that would beat it")
    void neverBesideTheBoss() {
        army(AnimalType.byId("bee"));
        int[] start = b.adv.groundsOf(AnimalType.MOUSE, 0);
        double x = (start[0] + 0.5) * w.ts, y = (start[1] + 0.8) * w.ts;
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
        w.player.setPosition(x, y + 6 * w.ts);
        b.x = x;
        b.y = y;
        for (int i = 0; i < 20 * 60 && b.unit == null; i++) {
            app.steps(1);
        }
        for (AnimalType t : AnimalType.values()) {
            b.guardLater(t, 1e6);       // it has other plans than the guards
        }
        WildPack king = w.spawnPack(AnimalType.bossOfZone(0), x + 28 * w.ts, y, 1, 1);
        isTrue("it leaves the squirrels at the king's feet", !huntsSquirrels(king, x, y));
        w.removePack(king);
        isTrue("and hunts them once he is gone", huntsSquirrels(king, x, y));
    }

    /** Whether a rival put at that place goes for squirrels 17 tiles east of it in 5 seconds, with no other pack around than the guard. */
    private boolean huntsSquirrels(WildPack guard, double x, double y) {
        b.unit.setPosition(x, y);
        WildPack prey = w.spawnPack(AnimalType.byId("squirrel"), x + 17 * w.ts, y, 3, 1);
        boolean hunts = false;
        int alone = 0;      // steps with no other pack of that species, and this one still near the guard: it thinks again within 30
        for (int i = 0; i < 5 * 60; i++) {
            app.steps(1);
            alone++;
            for (WildPack p : List.copyOf(w.packs)) {
                if (p != prey && p != guard) {
                    w.removePack(p);
                    alone = p.type == prey.type ? 0 : alone;
                }
            }
            Unit leader = prey.leader();
            if (leader != null && w.packs.contains(guard) && guard.leader().distanceTo(leader) > 13 * w.ts) {
                alone = 0;
            }
            hunts |= alone > 30 && b.goal.contains(prey.type.displayName) && !b.goal.contains("grounds");
        }
        w.removePack(prey);
        return hunts;
    }

    @Check("a rival that went on without the boss keeps the zone it reached, in a saved game too")
    void keepsWhatItReached() {
        army(AnimalType.strongestOf(1));
        w.host.tileM.openGate(0);
        b.bossLater(1e6);       // it has other plans than the boss
        same("zone", 1, zoneAfter(30));
        same("earned", 1, b.earnedZone());
        Properties p = new Properties();
        RivalSave.save(b, p);
        same("saved", 1, RivalSave.load(w, b.adv, b.index, p).earnedZone());
        isTrue("the boss it left behind is not beaten", !b.bossBeaten[0]);
    }
}
