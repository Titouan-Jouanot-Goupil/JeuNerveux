package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.DebugFlags;
import com.example.app.core.Text;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.GateKeys;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.world.WorldInfo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** What two allied shamans share. */
final class AlliesTest {

    private static final int ME = Unit.TEAM_PLAYER;

    private final HeadlessApp app;
    private final World w;
    private final BotShaman b, c;
    private final SaveData save = SaveData.create(6);

    AlliesTest() {
        save.bots.setProperty("bots.personalities", "KIND,VENGEFUL");
        save.bots.setProperty("bots.count", "2");
        app = HeadlessApp.adventure(save);
        w = app.world();
        b = w.bots.get(0);
        c = w.bots.get(1);
        b.x = w.player.x;
        b.y = w.player.y;
        placeC(false);
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
    }

    /** A creature of that species falls to a side's shaman, on that spot. */
    private void kill(AnimalType t, Unit killer, double x, double y) {
        Unit v = new Unit(t, Unit.TEAM_WILD, w.ts);
        v.setPosition(x, y);
        w.addUnit(v);
        w.damage(v, 1e12, killer);
        app.steps(1);
    }

    private Unit shamanOf(BotShaman rival) {
        for (int i = 0; i < 600 && rival.unit == null; i++) {
            app.steps(1);
        }
        rival.unit.baseMaxHp = rival.unit.maxHp = rival.unit.hp = 1e9;
        return rival.unit;
    }

    /** The second rival stands in the player's zone, or just behind its gate: too far to meet the others and ally by itself. */
    private void placeC(boolean sameZone) {
        int[] at = sameZone ? b.adv.groundsOf(AnimalType.byId("beetle"), 0) : b.adv.entrance(1);
        c.x = (at[0] + 0.5) * w.ts;
        c.y = (at[1] - (sameZone ? 0 : 3)) * w.ts;
        same("its zone", sameZone ? 0 : 1, b.adv.zoneAt(c.x, c.y));
    }

    @Check("far from the player, a rival counts the ally close to it when it judges a boss, not one further away")
    void alliesFightTogetherFarAway() {
        b.x = c.x;
        b.y = c.y - 20 * w.ts;
        for (BotShaman rival : List.of(b, c)) {
            rival.zone = 0;
            rival.level = Progression.entryLevel(1);
            rival.stored.clear();
            rival.stored.addAll(Collections.nCopies(10, AnimalType.strongestOf(0)));
        }
        double alone = 1;
        for (w.enemyMul = 0.4; alone > 0.3; w.enemyMul *= 1.02) {
            w.time += 60;       // it works them out again
            alone = b.bossOdds(0);
        }
        w.diplomacy.ally(b.team, c.team, 300);
        w.time += 1;
        double together = b.bossOdds(0);
        isTrue("alone " + alone + ", together " + together, together > alone + 0.3);
        b.y = c.y - 60 * w.ts;
        w.time += 1;
        near("alone again", alone, b.bossOdds(0), 0.2);
    }

    @Check("far from the player, an elite one rival beat is gone for the others too until it comes back")
    void oneEliteForAll() {
        double nightElites = World.NIGHT_ELITE_CHANCE;
        World.NIGHT_ELITE_CHANCE = 0;
        w.enemyMul = 0.3;
        int[] farAway = b.adv.entrance(5);
        w.player.setPosition((farAway[0] + 0.5) * w.ts, (farAway[1] + 0.5) * w.ts);     // both stay on paper
        b.x = c.x;
        b.y = c.y - 60 * w.ts;
        for (BotShaman rival : List.of(b, c)) {
            rival.zone = 0;
            rival.level = Progression.entryLevel(1);
            rival.stored.clear();
            rival.stored.addAll(Collections.nCopies(10, AnimalType.strongestOf(0)));
            rival.bossLater(1000);
            for (AnimalType mini : AnimalType.miniBossesOf(0)) {
                rival.guardLater(mini, 1000);
            }
        }
        w.diplomacy.breakAlliance(b.team, c.team);      // a kill of one would count for both
        try {
            for (int s = 0; s < 280; s++) {
                w.time += 1;
                b.update(1);
                c.update(1);
            }
        } finally {
            World.NIGHT_ELITE_CHANCE = nightElites;
        }
        double beaten = 0;
        for (AnimalType elite : AnimalType.elitesOf(0)) {
            double kills = b.heroKills[elite.ordinal()] + c.heroKills[elite.ordinal()];
            isTrue(elite.displayName + " beaten " + kills + " times in less than 5 minutes", kills <= 1);
            beaten += kills;
        }
        isTrue("they beat some", beaten > 0);
    }

    /** What a kill of that species by that shaman brings the player: essence, gold, experience and kills for its hero. */
    private double[] broughtBy(AnimalType t, Unit killer) {
        w.level = 40;                       // far from the next level: the experience can be read
        w.xp = 0;
        double essence = w.essenceEarned, gold = w.stats.gold, hero = w.heroes.kills[t.ordinal()];
        kill(t, killer, killer.x, killer.y);
        return new double[]{w.essenceEarned - essence, w.stats.gold - gold, w.xp, w.heroes.kills[t.ordinal()] - hero};
    }

    @Check("allies in the same zone divide all a kill brings by their number: a half each for two, a third for three")
    void gainsAreDivided() {
        Unit ally = shamanOf(b);
        AnimalType elite = AnimalType.elitesOf(0).get(0);
        for (double nothing : broughtBy(elite, ally)) {
            same("no ally", 0.0, nothing);
        }
        double[] alone = broughtBy(elite, w.player);
        for (int others = 1; others <= 2; others++) {
            placeC(others == 2);
            w.diplomacy.ally((others == 1 ? b : c).team, ME, 300);
            for (Unit killer : others == 1 ? List.of(w.player, ally) : List.of(w.player)) {
                double theirs = b.heroKills[elite.ordinal()];
                double[] shared = broughtBy(elite, killer);
                for (int k = 0; k < alone.length; k++) {
                    isTrue("alone he gets some of " + k, alone[k] > 0);
                    near("his share of " + k, alone[k] / (others + 1), shared[k], alone[k] * 1e-9);
                }
                near("his ally's", 1.0 / (others + 1), b.heroKills[elite.ordinal()] - theirs, 1e-9);
            }
        }
    }

    @Check("a creature that falls to allies joins the one whose side hurt it most, whoever struck last; only that one")
    void whoHurtItMostTamesIt() {
        Unit ally = shamanOf(b);
        w.diplomacy.ally(b.team, ME, 1e6);
        AnimalType elite = AnimalType.elitesOf(0).get(0);
        for (int i = 0; i < 12; i++) {
            w.army.minions.clear();
            b.army.minions.clear();
            ally.hp = ally.maxHp;
            ally.setPosition(w.player.x + w.ts, w.player.y);
            placeC(false);
            boolean mine = i % 2 == 0, last = i % 4 < 2;
            Unit v = new Unit(elite, Unit.TEAM_WILD, w.ts);
            v.setPosition(ally.x, ally.y);
            w.addUnit(v);
            // Allies deal a share of their blows: far from the last of its health
            w.damage(v, v.maxToughness() * 0.3, mine ? w.player : ally);
            w.damage(v, v.maxToughness() * 0.1, mine ? ally : w.player);
            isTrue("still stands", !v.dead);
            w.damage(v, v.toughness() * 0.9, mine ? w.player : ally);
            w.damage(v, 1e12, last ? w.player : ally);
            app.steps(1);
            same("the player's, mine " + mine + ", last blow " + last, mine ? 1 : 0, elites(w.army.minions, elite));
            same("the ally's", mine ? 0 : 1, elites(b.army.minions, elite));
        }
    }

    private static int elites(List<Unit> creatures, AnimalType elite) {
        return (int) creatures.stream().filter(m -> m.type == elite).count();
    }

    @Check("parts of a kill add up: three thirds are a whole kill, and nine give the hero of an elite")
    void partsAddUp() {
        AnimalType elite = AnimalType.elitesOf(0).get(0);
        for (int thirds = 1; thirds <= 9; thirds++) {
            w.heroes.onKill(elite, 1.0 / 3);
            same("shown after " + thirds, thirds / 3, Text.whole(w.heroes.kills[elite.ordinal()]));
            same("its hero after " + thirds, thirds == 9, w.heroes.isUnlocked(elite));
        }
    }

    @Check("a kill of the player counts for his ally in the same zone, not for the one that is no ally")
    void playersKillCounts() {
        w.diplomacy.ally(b.team, ME, 300);
        AnimalType boss = AnimalType.bossOfZone(0);
        placeC(true);
        kill(boss, w.player, w.player.x, w.player.y);
        same("the ally", 0.5, b.heroKills[boss.ordinal()]);
        same("the other rival", 0.0, c.heroKills[boss.ordinal()]);
    }

    @Check("allies in two zones share nothing")
    void notAcrossZones() {
        w.diplomacy.ally(b.team, ME, 300);
        int[] zone2 = b.adv.entrance(1);
        b.x = (zone2[0] + 0.5) * w.ts;
        b.y = (zone2[1] + 0.5) * w.ts;
        same("the ally is in zone 2", 1, b.adv.zoneAt(b.x, b.y));
        AnimalType elite = AnimalType.elitesOf(0).get(0);
        kill(elite, w.player, w.player.x, w.player.y);
        same("nothing for it", 0.0, b.heroKills[elite.ordinal()]);
        same("all of it for him", 1.0, w.heroes.kills[elite.ordinal()]);
    }

    @Check("two rivals allied share the kills worked out on paper, as many for one as for the other")
    void rivalsOnPaper() {
        w.player.setPosition(w.player.x + 60 * w.ts, w.player.y);
        double shared = 0;
        boolean half = false;
        for (int i = 0; i < 1200 * 60 && (shared < 4 || !half); i++) {
            if (!w.diplomacy.allied(b.team, c.team)) {
                w.diplomacy.ally(b.team, c.team, 300);      // a fall ends an alliance
            }
            double before = Arrays.stream(b.heroKills).sum(), others = Arrays.stream(c.heroKills).sum();
            boolean both = !b.dead && !c.dead && together();
            app.steps(1);
            double more = Arrays.stream(b.heroKills).sum() - before;
            if (both && !b.dead && !c.dead && together()) {
                near("the same kills for both", more, Arrays.stream(c.heroKills).sum() - others, 1e-6);
                shared += more;
                half |= more % 1 == 0.5;
            }
        }
        isTrue("they hunt", shared >= 4);
        isTrue("a half of each kill", half);
    }

    private boolean together() {
        return w.allies.group(b.team).contains(c.team);
    }

    @Check("far from the player, a rival that stands on no zone's ground is in the zone it plays, and divides its kills there")
    void onNoZone() {
        c.x = b.x;
        c.y = b.y;
        w.player.setPosition(w.player.x + 60 * w.ts, w.player.y);
        app.steps(1);
        isTrue("both on paper", b.unit == null && c.unit == null);
        w.diplomacy.ally(b.team, c.team, 300);
        b.x = b.y = 2 * w.ts;      // the sea, at the corner of the map
        same("on no zone", -1, b.adv.zoneAt(b.x, b.y));
        isTrue("both play zone 1: together", b.zone == 0 && c.zone == 0 && together());
        c.zone = 1;
        c.x = c.y = 2 * w.ts;
        isTrue("in two zones: not", !together());
    }

    /** The player and the first rival by the boss of zone 1; the rival beats it. */
    private void allyBeatsTheBoss() {
        w.diplomacy.ally(b.team, ME, 300);
        int[] lair = b.adv.info().boss[0];
        w.player.setPosition((lair[0] + 4) * w.ts, lair[1] * w.ts);
        b.x = w.player.x;
        b.y = w.player.y;
        Unit ally = shamanOf(b), boss = null;
        for (int i = 0; i < 600 && boss == null; i++) {
            app.steps(1);
            boss = w.units.stream().filter(u -> u.type == AnimalType.bossOfZone(0) && u.team == Unit.TEAM_WILD && !u.dead).findFirst().orElse(null);
        }
        isTrue("the boss is there", boss != null);
        w.damage(boss, 1e12, ally);
        app.steps(1);
    }

    @Check("two allies who beat a boss get half its key each, and beat it again for the rest; the gate opened, both keys are gone")
    void halfAKeyEach() {
        DebugFlags.bossRespawn = 0;     // back at once
        allyBeatsTheBoss();
        isTrue("beaten by both", b.bossBeaten[0] && save.bossDefeated[0]);
        isTrue("not by the other rival", !c.bossBeaten[0]);
        same("the ally's part", 0.5, b.keys[0]);
        same("the player's part", 0.5, save.keys[0]);
        same("nothing for the other rival", 0.0, c.keys[0]);
        GateKeys keys = b.adv.keys();
        WorldInfo.Gate gate = b.adv.info().gateById(0);
        isTrue("half a key opens nothing", keys.toOpen(save.keys, 0) == null && keys.toOpen(b.keys, 0) == null);
        allyBeatsTheBoss();
        same("the ally's key", 1.0, b.keys[0]);
        same("the player's key", 1.0, save.keys[0]);
        c.keys[0] = 0.5;
        int[] at = b.adv.beforeGate(gate);
        w.player.setPosition((at[0] + 0.5) * w.ts, (at[1] + 0.5) * w.ts);
        app.steps(1);
        isTrue("open", w.host.tileM.isGateOpen(0));
        same("no key left", 0.0, save.keys[0] + b.keys[0] + c.keys[0]);
        same("the waystone behind it", 1, save.waystone);
    }

    @Check("the boss an ally strikes last is the player's too: he is first to it, before every rival, and beat it without a hero")
    void firstWithAnAlly() {
        HeadlessApp.noAchievements();
        allyBeatsTheBoss();
        isTrue("first to it", Achievements.get().has(Achievements.Id.FIRST_TO_BOSS));
        isTrue("without a hero", Achievements.get().has(Achievements.Id.NO_HEROES));
    }

    @Check("who beats the Ember Dragon before every rival has won the race, and only then")
    void theRace() {
        for (boolean late : new boolean[]{true, false}) {
            HeadlessApp.noAchievements();
            AdventureMode mode = farAlly();
            int last = mode.info().zones - 1;
            b.bossBeaten[last] = false;
            c.bossBeaten[last] = late;
            save.bossDefeated[last] = false;
            mode.guards().onPaper(AnimalType.bossOfZone(last), b);
            isTrue("beaten", Achievements.get().has(Achievements.Id.DRAGON));
            same("the race", !late, Achievements.get().has(Achievements.Id.RACE));
        }
    }

    /** The player's ally in his zone, far from him: on paper. */
    private AdventureMode farAlly() {
        HeadlessApp.noAchievements();
        w.diplomacy.ally(b.team, ME, 1e6);
        b.y = w.player.y - 60 * w.ts;
        same("in his zone", 0, b.adv.zoneAt(b.x, b.y));
        return (AdventureMode) w.mode;
    }

    @Check("the boss an ally beats far from the player is beaten for him too and gone from the island, but not a boss he beat without a hero")
    void beatenFarFromHim() {
        AdventureMode mode = farAlly();
        AnimalType boss = AnimalType.bossOfZone(0);
        mode.guards().onPaper(boss, b);
        isTrue("beaten for both", save.bossDefeated[0] && b.bossBeaten[0]);
        isTrue("away: " + mode.bossRespawnLeft(0), mode.bossRespawnLeft(0) > 0.9 * DebugFlags.bossRespawn && DebugFlags.bossRespawn > 100);
        isTrue("he was not there", !Achievements.get().has(Achievements.Id.NO_HEROES));
        same("the other rival did not", false, c.bossBeaten[0]);
        w.pickups.clear();
        Unit fallen = new Unit(boss, Unit.TEAM_WILD, w.ts);
        fallen.setPosition(b.x, b.y);
        w.allies.onKill(b.team, fallen);
        isTrue("his share of its potions", !w.pickups.isEmpty());
        isTrue("beside him", w.pickups.stream().allMatch(p -> w.player.distanceTo(p.x, p.y) < 3 * w.ts));
        b.y = w.player.y - 27 * w.ts;       // on paper from 24 tiles away
        save.bossDefeated[0] = false;
        mode.guards().onPaper(boss, b);
        isTrue("nor from 27 tiles away", save.bossDefeated[0] && !Achievements.get().has(Achievements.Id.NO_HEROES));
    }

    @Check("an ally far away who beats a boss or a mini boss again and again does not keep it away from the player for longer")
    void notAwayForLonger() {
        AdventureMode mode = farAlly();
        AnimalType boss = AnimalType.bossOfZone(0), mini = AnimalType.miniBossesOf(0).get(0);
        int place = mode.guardSpot(0, mini)[0];
        mode.guards().onPaper(boss, b);
        mode.guards().onPaper(mini, b);
        w.stats.time += 100;
        mode.guards().onPaper(boss, b);
        mode.guards().onPaper(mini, b);
        near("the boss", DebugFlags.bossRespawn - 100, mode.bossRespawnLeft(0), 1);
        near("the mini boss", DebugFlags.bossRespawn - 100, mode.guardRespawnLeft(place), 1);
    }

    @Check("an ally far from the player leaves him the boss that stands on the island; without him, a rival on paper has its own")
    void leftToHim() {
        AdventureMode mode = farAlly();
        AnimalType boss = AnimalType.bossOfZone(0);
        isTrue("it stands nowhere yet", !mode.guards().takenFrom(b, boss));
        int[] lair = mode.info().boss[0];
        double x = b.x, y = b.y;
        w.player.setPosition((lair[0] + 6) * w.ts, lair[1] * w.ts);
        for (int i = 0; i < 600 && w.units.stream().noneMatch(u -> u.type == boss); i++) {
            b.x = x;
            b.y = y;
            app.steps(1);
        }
        isTrue("left to him", mode.guards().takenFrom(b, boss));
        w.diplomacy.breakAlliance(b.team, ME);
        isTrue("no ally: its own", !mode.guards().takenFrom(b, boss));
    }

    @Check("an ally far away whose best mini boss stands before the player looks for another one meanwhile")
    void theNextBest() {
        AdventureMode mode = farAlly();
        AnimalType mini = AnimalType.miniBossesOf(0).get(0);
        for (AnimalType t : AnimalType.values()) {
            b.guardLater(t, t == mini ? 10 : 1e9);
        }
        b.bossLater(1e9);
        farAway(b, 12);
        double x = w.player.x, y = w.player.y - 60 * w.ts;
        int[] lair = mode.guardSpot(0, mini);
        w.player.setPosition((lair[1] + 6) * w.ts, lair[2] * w.ts);
        for (int i = 0; i < 11 * 60; i++) {
            b.x = x;
            b.y = y;
            app.steps(1);
        }
        isTrue("it stands before the player", mode.guards().takenFrom(b, mini));
        isTrue("the best one", b.fightOdds(mini) > 0.5);
        isTrue("it goes for that one no more", b.nextGuard() == null);
        same("nor did it fight it", 0.0, b.heroKills[mini.ordinal()]);
    }

    @Check("a lair whose mini boss an ally beats is remembered for the player")
    void lairWithAnAlly() {
        AdventureMode mode = farAlly();
        WorldInfo.Gate lair = mode.info().lairs.get(0);
        for (AnimalType mini : AnimalType.miniBossesOf(lair.a)) {
            mode.guards().onPaper(mini, b);
        }
        isTrue("remembered", save.gateOpen[lair.id]);
    }

    @Check("a rival that beats the mini boss of a lair, which keeps no gate, has no key of it")
    void lairWithoutKey() {
        AdventureMode mode = farAlly();
        w.diplomacy.breakAlliance(b.team, ME);
        WorldInfo.Gate lair = mode.info().lairs.get(0), gate = mode.info().gates.stream().filter(g -> !g.route && g.a == lair.a).findFirst().orElseThrow();
        for (AnimalType mini : AnimalType.miniBossesOf(lair.a)) {
            mode.guards().onPaper(mini, b);
        }
        same("of a side gate", 1.0, b.keys[gate.id]);
        same("of the lair", 0.0, b.keys[lair.id]);
    }

    /** A rival far from the player, in the zone of the other one, with this many creatures. */
    private void farAway(BotShaman rival, int creatures) {
        rival.x = c.x;
        rival.y = c.y;
        rival.level = 10;
        rival.stored.clear();
        rival.stored.addAll(Collections.nCopies(creatures, AnimalType.strongestOf(0)));
    }

    @Check("allies in the same zone keep the same share of their power, 80% among equals: together under the sum, and beside a far weaker one under the strongest alone")
    void lessThanTheSum() {
        for (int creatures : new int[]{12, 6, 0}) {
            farAway(b, 12);
            farAway(c, creatures);
            w.diplomacy.breakAlliance(b.team, c.team);
            w.time += 1;
            double one = w.diplomacy.power(b.team), other = w.diplomacy.power(c.team);
            same("alone, all of it", 1.0, w.allies.powerKept(b.team));
            double foreseen = w.allies.powerKeptWith(b.team, c.team);
            w.diplomacy.ally(b.team, c.team, 300);
            w.time += 1;
            double kept = w.allies.powerKept(b.team), together = w.diplomacy.power(b.team) + w.diplomacy.power(c.team);
            near("40% and as much again of the average over the greatest", 0.4 * (1 + (one + other) / 2 / one), kept, 1e-9);
            near("the same for both", kept, w.allies.powerKept(c.team), 1e-9);
            near("as foreseen", kept, foreseen, 1e-9);
            near("their total", (one + other) * kept, together, one * 1e-9);
            isTrue(Text.fraction(other / one) + " of the other's power: together " + together / one, creatures == 0 ? together < one : together > one);
        }
        c.x = w.player.x;
        c.y = w.player.y;
        w.time += 1;
        same("in two zones, all of it", 1.0, w.allies.powerKept(b.team));
    }

    @Check("beside an ally a side deals less and is hurt more, by what makes its power the share it keeps")
    void weakerInAFight() {
        shamanOf(b);
        w.diplomacy.ally(ME, b.team, 1e6);
        w.time += 1;
        double kept = w.allies.powerKept(ME), dealt = hurt(Unit.TEAM_WILD, w.player) / 1000, taken = hurt(ME, null) / 1000;
        isTrue("a share: " + kept, kept > 0.55 && kept <= 0.8);
        near("power: the root of health times damage", kept, Math.sqrt(1 / taken) * dealt, 1e-6);
        w.diplomacy.breakAlliance(ME, b.team);
        w.time += 1;
        near("alone, all it deals", 1000, hurt(Unit.TEAM_WILD, w.player), 1e-6);
        near("and no more than it is dealt", 1000, hurt(ME, null), 1e-6);
    }

    /** What a blow of 1000 takes from a creature of that side, its defense left out. */
    private double hurt(int team, Unit attacker) {
        Unit v = new Unit(AnimalType.BEAR, team, w.ts);
        v.setPosition(w.player.x, w.player.y);
        v.hp = v.maxHp = v.felt(1e6);
        w.damage(v, 1000, attacker);
        return 1e6 - v.toughness();
    }

    @Check("thirds of a key add up to a whole one, and show as fractions")
    void thirdsOfAKey() {
        for (int n = 1; n <= 6; n++) {
            double part = 0;
            for (int k = 1; k <= n; k++) {
                part += 1.0 / n;
            }
            double[] keys = new double[64];
            keys[0] = part;
            isTrue(n + " parts are a key", b.adv.keys().toOpen(keys, 0) != null);
            same("shown", "1", Text.fraction(part));
        }
        same("half and a third", "5/6", Text.fraction(0.5 + 1.0 / 3));
        same("two thirds", "2/3", Text.fraction(1.0 / 3 + 1.0 / 3));
    }

    @Check("a shaman is not pushed by its own creatures nor its ally's, only by those of a side that is no ally")
    void allysCreaturesDoNotPush() {
        shamanOf(b);
        w.diplomacy.ally(ME, b.team, 1e6);
        near("pushed by its own creatures", 0, pushOf(b, ME), 0.01);
        near("pushed by its ally's creatures", 0, pushOf(b, b.team), 0.01);
        w.diplomacy.breakAlliance(ME, b.team);
        double push = pushOf(b, b.team);
        isTrue("the creatures of a side that is no ally push: " + push, push > 0.1);
    }

    /** How far 12 creatures of this team, crowding him, push the player's shaman who stands still, in one step (pixels); the rival aside. */
    private double pushOf(BotShaman rival, int team) {
        Unit me = w.player;
        for (int i = 0; i < 12; i++) {
            Unit m = new Unit(AnimalType.MOUSE, team, w.ts);
            m.setPosition(me.x - 6 - i % 3, me.y - 4 + i % 4);
            m.hp = m.maxHp = 1e9;
            w.addUnit(m);
        }
        app.steps(1);
        rival.unit.setPosition(me.x + 4 * w.ts, me.y);       // out of the way: two shamans do push each other
        double x = me.x, y = me.y;
        app.steps(1);
        return Math.hypot(me.x - x, me.y - y);
    }
}
