package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Text;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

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
        save.bots.setProperty("bots.maxStartZone", "1");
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
        for (w.enemyMul = 1; alone > 0.2; w.enemyMul *= 1.01) {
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

    @Check("a creature that falls to allies joins one of them only, now one, now the other")
    void oneOfThemTamesIt() {
        Unit ally = shamanOf(b);
        w.diplomacy.ally(b.team, ME, 1e6);
        AnimalType elite = AnimalType.elitesOf(0).get(0);
        int mine = 0, theirs = 0;
        for (int i = 0; i < 40; i++) {
            w.army.minions.clear();
            b.army.minions.clear();
            ally.hp = ally.maxHp;
            ally.setPosition(w.player.x + w.ts, w.player.y);
            placeC(false);
            kill(elite, i % 2 == 0 ? w.player : ally, ally.x, ally.y);
            int me = elites(w.army.minions, elite), it = elites(b.army.minions, elite);
            same("copies of it", 1, me + it);
            mine += me;
            theirs += it;
        }
        isTrue("he tamed " + mine + ", his ally " + theirs, mine >= 4 && theirs >= 4);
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
        for (int i = 0; i < 1200 * 60 && shared < 4; i++) {
            if (!w.diplomacy.allied(b.team, c.team)) {
                w.diplomacy.ally(b.team, c.team, 300);      // a fall ends an alliance
            }
            double before = Arrays.stream(b.heroKills).sum(), others = Arrays.stream(c.heroKills).sum();
            boolean both = !b.dead && !c.dead && sameZone();
            app.steps(1);
            double more = Arrays.stream(b.heroKills).sum() - before;
            if (both && !b.dead && !c.dead && sameZone()) {
                near("the same kills for both", more, Arrays.stream(c.heroKills).sum() - others, 1e-6);
                shared += more;
            }
        }
        isTrue("they hunt", shared >= 4);
    }

    private boolean sameZone() {
        return b.adv.zoneAt(b.x, b.y) == b.adv.zoneAt(c.x, c.y);
    }

    @Check("a zone's boss beaten by an ally in the zone is beaten for the player: the next run starts behind its gate")
    void allysBossCounts() {
        w.diplomacy.ally(b.team, ME, 300);
        int[] lair = b.adv.info().boss[0];
        w.player.setPosition((lair[0] + 4) * w.ts, lair[1] * w.ts);
        app.steps(60);
        b.x = w.player.x;
        b.y = w.player.y;
        Unit ally = shamanOf(b);
        Unit boss = w.units.stream().filter(u -> u.type == AnimalType.bossOfZone(0) && u.team == Unit.TEAM_WILD).findFirst().orElseThrow();
        w.damage(boss, 1e12, ally);
        app.steps(2);
        isTrue("for the ally", b.bossBeaten[0]);
        isTrue("for the player", save.bossDefeated[0]);
        same("the waystone", 1, save.waystone);
        isTrue("not for the other rival", !c.bossBeaten[0]);
    }

    @Check("a shaman is not pushed by its ally's creatures, only by those of a side that is no ally")
    void allysCreaturesDoNotPush() {
        shamanOf(b);
        w.diplomacy.ally(ME, b.team, 1e6);
        near("pushed by its ally's creatures", 0, pushOf(b), 0.01);
        w.diplomacy.breakAlliance(ME, b.team);
        double push = pushOf(b);
        isTrue("the creatures of a side that is no ally push: " + push, push > 0.1);
    }

    /** How far 12 creatures of this side, crowding him, push the player's shaman who stands still, in one step (pixels). */
    private double pushOf(BotShaman side) {
        Unit me = w.player;
        for (int i = 0; i < 12; i++) {
            Unit m = new Unit(AnimalType.MOUSE, side.team, w.ts);
            m.setPosition(me.x - 6 - i % 3, me.y - 4 + i % 4);
            m.hp = m.maxHp = 1e9;
            w.addUnit(m);
        }
        app.steps(1);
        side.unit.setPosition(me.x + 4 * w.ts, me.y);       // its shaman aside: two shamans do push each other
        double x = me.x, y = me.y;
        app.steps(1);
        return Math.hypot(me.x - x, me.y - y);
    }
}
