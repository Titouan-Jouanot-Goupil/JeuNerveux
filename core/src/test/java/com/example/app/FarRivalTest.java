package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.RivalSave;
import com.example.app.world.WorldInfo;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** What a rival keeps, and goes on doing, as the player comes and goes: near him it is a shaman on the island, far from him it plays on paper. */
final class FarRivalTest {

    private HeadlessApp app;
    private World w;
    private BotShaman b;

    /** A game with these rivals, all of them from zone 1, with no guard in mind. */
    private void play(String who, boolean real) {
        SaveData save = SaveData.create(4);
        save.gold = 1_000_000;
        save.bots.setProperty("bots.personalities", who);
        save.bots.setProperty("bots.count", String.valueOf(who.split(",").length));
        save.bots.setProperty("bots.maxStartZone", "1");
        save.bots.setProperty("bots.alwaysReal", String.valueOf(real));
        app = HeadlessApp.adventure(save);
        w = app.world();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e30;
        for (BotShaman rival : w.bots) {
            rival.bossLater(1e9);
            for (AnimalType t : AnimalType.values()) {
                rival.guardLater(t, 1e9);
            }
        }
        b = w.bots.get(0);
    }

    private static void army(BotShaman rival, int n, AnimalType t) {
        rival.stored.clear();
        rival.stored.addAll(Collections.nCopies(n, t));
    }

    /** It stands beside the player. */
    private void live(BotShaman rival) {
        for (int i = 0; i < 600 && rival.unit == null; i++) {
            rival.x = w.player.x + 5 * w.ts;
            rival.y = w.player.y;
            app.steps(1);
        }
        isTrue("on the island", rival.unit != null);
    }

    /** The player goes away, or comes back. */
    private void playerWalks(int tiles) {
        w.player.setPosition(w.player.x + tiles * w.ts, w.player.y);
        app.steps(5);
    }

    private static Object field(BotShaman rival, String name) {
        try {
            var f = BotShaman.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(rival);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void call(BotShaman rival, String name, Class<?> type, Object value) {
        try {
            var m = BotShaman.class.getDeclaredMethod(name, type);
            m.setAccessible(true);
            m.invoke(rival, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** The last zone its ways may cross. */
    private Object zoneLimit() {
        try {
            var walk = b.brain.getClass().getDeclaredField("walk");
            walk.setAccessible(true);
            var limit = walk.get(b.brain).getClass().getDeclaredMethod("pathZoneLimit", Unit.class);
            limit.setAccessible(true);
            return limit.invoke(walk.get(b.brain), b.unit);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Check("a Mercenary paid to fight a rival that is far away leaves the player's side and goes after it")
    void goesAfterItsTarget() {
        play("MERCENARY,VENGEFUL", false);
        BotShaman target = w.bots.get(1);
        b.level = 12;
        army(b, 10, AnimalType.strongestOf(1));
        target.level = 1;
        target.stored.clear();
        int[] far = b.adv.groundsOf(AnimalType.byId("beetle"), 0);
        target.x = (far[0] + 0.5) * w.ts;
        target.y = (far[1] + 0.5) * w.ts;
        live(b);
        isTrue("too far to be seen", target.unit == null && Math.hypot(target.x - b.x, target.y - b.y) > 40 * w.ts);
        w.diplomacy.playerHires(b, target.team);
        same("hired", target.team, w.diplomacy.huntJob(b.team));
        same("in whatever zone it is", Integer.MAX_VALUE, zoneLimit());
        boolean after = false;
        for (int s = 0; s < 70 && b.shamanKills == 0; s++) {       // it takes 40; waiting for the target to come may take 95
            app.steps(60);
            after |= b.goal.equals("going after " + target.name);
        }
        isTrue("it went after it", after);
        same("it beat it", 1, b.shamanKills);
    }

    @Check("a hero that fell comes back after its rest, wherever the player is meanwhile")
    void heroesComeBack() {
        play("KIND", false);
        AnimalType hero = AnimalType.bossOfZone(0);
        b.level = 9;
        army(b, 10, AnimalType.strongestOf(0));
        b.heroKills[hero.ordinal()] = 60;
        b.deployHeroes();
        live(b);
        same("its hero", 1, b.army.heroes.size());
        w.damage(b.army.heroes.get(0), 1e30, null);
        app.steps(3);
        same("fallen", 0, b.army.heroes.size());
        playerWalks(100);
        isTrue("on paper", b.unit == null);
        for (int s = 0; s < 130; s++) {
            b.update(1);
        }
        near("rested", 0, ((double[]) field(b, "heroRespawn"))[hero.ordinal()], 0.5);
    }

    @Check("the small copies a splitter leaves do not grow whole when the player walks away and back: two of them count as one")
    void smallCopiesStaySmall() {
        play("KIND", false);
        AnimalType splitter = null;
        for (AnimalType t : AnimalType.values()) {
            splitter = splitter == null && t.behavior.equals("splitter") && t.isRegular() ? t : splitter;
        }
        b.level = 30;
        b.stored.clear();
        live(b);
        b.army.minions.clear();
        for (int i = 0; i < 400 && b.army.minions.size() < 5; i++) {
            Unit small = new Unit(splitter, Unit.TEAM_WILD, w.ts);
            small.baseMaxHp *= 0.35;
            small.baseDmg *= 0.6;
            small.setPosition(b.unit.x, b.unit.y);
            b.onWildKilled(small, 1, true);
        }
        same("small ones", 5, b.army.minions.size());
        Properties saved = new Properties();
        RivalSave.save(b, saved);
        same("in the save", 2, RivalSave.load(w, b.adv, 0, saved).stored.size());
        playerWalks(100);
        same("on paper", 2, b.stored.size());
    }

    @Check("back after its fall far from the player, a rival does not wait for the guard that beat it: it hunts at once")
    void noWaitAfterItsFall() {
        play("KIND", false);
        playerWalks(100);
        call(b, "farUpdate", double.class, 0.01);
        w.enemyMul = 1e6;
        try {
            var wait = BotShaman.class.getDeclaredField("farGuardAt");
            wait.setAccessible(true);
            wait.setDouble(b, w.time + 300);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        b.die("a guard");
        w.enemyMul = 1;
        for (int s = 0; s < 20; s++) {
            b.update(1);
        }
        isTrue("back", !b.dead);
        isTrue("at its hunt, not " + b.goal, b.goal.startsWith("hunting"));
    }

    @Check("an elite a rival beats far from the player is gone for the rivals on the island too")
    void eliteGoneForAll() {
        play("KIND,HONORABLE", false);
        BotShaman near = w.bots.get(1);
        live(near);
        AnimalType elite = AnimalType.elitesOf(0).get(0);
        ((double[]) field(near, "guardAt"))[elite.ordinal()] = 0;
        call(b, "goneOnPaper", AnimalType.class, elite);
        isTrue("it goes for it later", ((double[]) field(near, "guardAt"))[elite.ordinal()] > w.time + 100);
    }

    @Check("a rival on paper that reaches its enemy, who stands near the player, stands on the island too: they fight there")
    void joinsItsEnemy() {
        play("VENGEFUL,HONORABLE", false);
        BotShaman foe = w.bots.get(1);
        live(foe);
        foe.unit.baseMaxHp = foe.unit.maxHp = foe.unit.hp = 1e30;
        b.level = 60;
        army(b, 10, AnimalType.strongestOf(2));
        w.diplomacy.breakAlliance(foe.team, b.team);      // they may have met as they came,
        w.time += 6;                                      // and a hit just after a peace starts nothing
        w.diplomacy.onAttack(foe.team, b.team);
        w.player.setPosition(foe.unit.x - 27 * w.ts, foe.unit.y);
        b.x = foe.unit.x + 2 * w.ts;
        b.y = foe.unit.y;
        for (int i = 0; i < 120 && b.unit == null; i++) {
            foe.unit.setPosition(w.player.x + 27 * w.ts, w.player.y);
            app.steps(1);
        }
        isTrue("it stands there", b.unit != null);
    }

    @Check("after a long time in its zone a rival takes on an elite from one chance in three, as it does a mini boss")
    void patientLikeForAMiniBoss() {
        play("KIND", false);
        playerWalks(100);
        army(b, 10, AnimalType.strongestOf(0));
        b.level = Progression.entryLevel(1);
        b.zoneTime = 30 * 60;
        int below = 0, above = 0;
        for (w.enemyMul = 1; w.enemyMul < 500 && below == 0; w.enemyMul *= 1.01) {
            w.time += 60;
            double odds = 1;
            for (AnimalType elite : AnimalType.elitesOf(0)) {
                w.time += 0.01;
                odds = Math.min(odds, b.fightOdds(elite));
            }
            if (odds > 0.25 && odds < 0.33) {
                isTrue("not at " + odds, !b.eliteFair());
                below++;
            } else if (odds > 0.34) {
                isTrue("at " + odds, b.eliteFair());
                above++;
            }
        }
        isTrue("both seen: " + below + ", " + above, below > 0 && above > 0);
    }

    @Check("an open side gate leads a rival back to an earlier zone: it stays a rival of its own zone and walks back by that gate")
    void backByTheSideGate() {
        play("KIND", true);
        WorldInfo info = b.adv.info();
        for (int z = 0; z < 5; z++) {
            b.bossBeaten[z] = true;
            w.host.tileM.openGate(z);
        }
        WorldInfo.Gate side = info.sideGates().stream().filter(g -> !g.lair && g.a == 3 && g.b == 5).findFirst().orElseThrow();
        w.host.tileM.openGate(side.id);
        int[] astray = steps(b.adv.beforeGate(side), 150, 3);
        b.level = 26;
        b.zone = 5;
        army(b, 20, AnimalType.strongestOf(5));
        b.x = (astray[0] + 0.5) * w.ts;
        b.y = (astray[1] + 0.5) * w.ts;
        same("it stands in zone 4", 3, b.adv.zoneAt(b.x, b.y));
        isTrue("strong enough for its own", b.canFarm(5));
        int seconds = 0;        // by the road, through zone 5, it takes 300
        for (; seconds < 100 && b.adv.zoneAt(b.x, b.y) != 5; seconds++) {
            app.steps(60);
            same("its zone after " + seconds + " s, " + b.goal, 5, b.zone);
        }
        same("back in zone 6 after " + seconds + " s", 5, b.adv.zoneAt(b.x, b.y));
    }

    /** A tile this many steps from another one, on foot through that zone only. */
    private int[] steps(int[] from, int far, int zone) {
        var tm = w.host.tileM;
        Map<Integer, Integer> steps = new HashMap<>(Map.of(from[0] + from[1] * 10_000, 0));
        ArrayDeque<int[]> next = new ArrayDeque<>(List.<int[]>of(from));
        while (!next.isEmpty()) {
            int[] at = next.poll();
            int done = steps.get(at[0] + at[1] * 10_000);
            if (done == far) {
                return at;
            }
            for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int col = at[0] + way[0], row = at[1] + way[1];
                if (!tm.isSolidTile(col, row) && tm.zoneAt(col, row) == zone && steps.putIfAbsent(col + row * 10_000, done + 1) == null) {
                    next.add(new int[]{col, row});
                }
            }
        }
        throw new AssertionError("no such place");
    }

    @Check("a saved rival is as patient as it was: its time in the zone, its growth, the guards and the heroes it waits for")
    void savedWaits() {
        play("KIND", false);
        AnimalType mini = AnimalType.miniBossesOf(0).get(0), hero = AnimalType.bossOfZone(0);
        b.zoneTime = 25 * 60;
        b.zone = 1;
        b.turnsBack();
        b.zone = 0;
        b.ranks[Upgrade.TAMING.ordinal()] = 2;
        ((double[]) field(b, "heroRespawn"))[hero.ordinal()] = 40;
        ((double[]) field(b, "guardAt"))[mini.ordinal()] = w.time + 120;
        Properties p = new Properties();
        RivalSave.save(b, p);
        BotShaman again = RivalSave.load(w, b.adv, b.index, p);
        near("time in its zone", 25 * 60, again.zoneTime, 1e-6);
        same("too weak for zone 2", 1, (Integer) field(again, "tooWeakFor"));
        near("its hero", 40, ((double[]) field(again, "heroRespawn"))[hero.ordinal()], 1e-6);
        near("a mini boss later", w.time + 120, ((double[]) field(again, "guardAt"))[mini.ordinal()], 1e-6);
        near("its boss later", (Double) field(b, "bossAt"), (Double) field(again, "bossAt"), 1);
        same("its ranks", 2, again.rank(Upgrade.TAMING));
        same("saved twice, the same", p.getProperty("bot.0.pace"), saved(again).getProperty("bot.0.pace"));
    }

    private static Properties saved(BotShaman rival) {
        Properties p = new Properties();
        RivalSave.save(rival, p);
        return p;
    }
}
