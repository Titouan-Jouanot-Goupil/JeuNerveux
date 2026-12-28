package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.EndlessMode;
import com.example.app.game.Progression;
import com.example.app.game.Records;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The bosses: when they come, and how strong. */
final class BossTest {

    private static HeadlessApp alone(SaveData save) {
        save.bots.setProperty("bots.count", "0");
        HeadlessApp app = HeadlessApp.adventure(save);
        Unit p = app.world().player;
        p.baseMaxHp = p.maxHp = p.hp = 1e12;
        return app;
    }

    private static Unit boss(World w) {
        return w.units.stream().filter(u -> u.team == Unit.TEAM_WILD && !u.dead && u.type != null && u.type.isZoneBoss()).findFirst().orElse(null);
    }

    /** The boss of that zone, the shaman gone to see it. */
    private static Unit visit(HeadlessApp app, int zone) {
        World w = app.world();
        int[] place = ((AdventureMode) w.mode).info().boss[zone];
        w.player.setPosition((place[0] + 4) * w.ts, place[1] * w.ts);
        app.steps(60);
        return boss(w);
    }

    private static void beat(HeadlessApp app, Unit boss) {
        app.world().damage(boss, 2 * boss.maxToughness(), app.world().player);
        app.steps(1);
    }

    @Check("a beaten boss is back after five minutes, no stronger and no quicker however often it fell")
    void backTheSame() {
        HeadlessApp app = alone(SaveData.create(1));
        World w = app.world();
        AnimalType t = AnimalType.bossOfZone(0);
        for (int defeats = 0; defeats < 4; defeats++) {
            Unit b = visit(app, 0);
            isTrue("there after " + defeats + " defeats", b != null && b.type == t);
            near("health", t.wildStats().health(), b.maxHp, 1e-6);
            near("strength", t.wildStats().strength(), b.dmg, 1e-9);
            near("attack", t.atk, b.atkInterval, 1e-9);
            near("speed", t.speed, b.speed, 1e-9);
            beat(app, b);
            w.stats.time += 297;
            app.steps(60);
            isTrue("not back before five minutes", boss(w) == null);
            w.stats.time += 3;
        }
        same("kills of its hero", 4.0, w.heroes.kills[t.ordinal()]);
    }

    @Check("each cycle's creatures and bosses are half as strong again as the first's, and bring a quarter more")
    void laterCycles() {
        for (int cycle = 0; cycle < 3; cycle++) {
            SaveData save = SaveData.create(1);
            save.cycle = cycle;
            HeadlessApp app = alone(save);
            Unit b = visit(app, 0);
            near("a boss's health", b.type.toughness * (1 + 0.5 * cycle), b.maxToughness(), b.maxToughness() * 1e-9);
            near("a boss's damage", b.type.force * (1 + 0.5 * cycle), b.force(), b.force() * 1e-9);
            app.world().level = 90;       // no level gained, which brings essence too
            double before = app.world().essenceEarned;
            Unit wolf = app.world().spawnPack(AnimalType.WOLF, app.world().player.x, app.world().player.y, 1, 10).members.get(0);
            near("a wolf's health", wolf.type.toughness * (1 + 0.5 * cycle), wolf.maxToughness(), wolf.maxToughness() * 1e-9);
            beat(app, wolf);
            near("a wolf's essence", wolf.type.essence * (1 + 0.25 * cycle), app.world().essenceEarned - before, 1e-6);
        }
    }

    @Check("the Ember Dragon beaten, the next cycle starts when the run ends: level 1, the gates shut")
    void victory() {
        SaveData save = SaveData.create(1);
        save.level = 90;
        save.bossDefeated[0] = true;
        HeadlessApp app = alone(save);
        Unit dragon = visit(app, Progression.ZONES - 1);
        same("the last boss", AnimalType.byId("ember_dragon"), dragon.type);
        beat(app, dragon);
        isTrue("won, the run goes on", save.cycleWon && save.cycle == 0 && !app.world().ending);
        ((AdventureMode) app.world().mode).endCycleRun();
        app.steps(4 * 60);
        same("cycle", 1, save.cycle);
        same("victories", 1, save.victories);
        same("level", 1, save.level);
        isTrue("nothing left of the first cycle", !save.cycleWon && !save.bossDefeated[0] && !save.bossDefeated[Progression.ZONES - 1]);
    }

    @Check("Endless: the first wave comes after 10 seconds, the next ones every 35, or 4 seconds after the last creature fell")
    void waveTimes() {
        HeadlessApp app = new HeadlessApp();
        app.start();
        app.startRun(new EndlessMode());
        app.steps(1);
        World w = app.world();
        near("the first", 10, untilNextWave(app, false), 0.1);
        near("the second, the first still there", 35, untilNextWave(app, false), 0.1);
        near("the third, all fallen", 4, untilNextWave(app, true), 0.1);
        same("waves", 3, w.stats.wave);
    }

    /** The seconds until the next wave, those of the last one all still there or all fallen. */
    private static double untilNextWave(HeadlessApp app, boolean fallen) {
        World w = app.world();
        int wave = w.stats.wave, steps = 0;
        for (; w.stats.wave == wave && steps < 100 * 60; steps++) {
            w.player.maxHp = w.player.hp = 1e300;
            for (Unit u : List.copyOf(w.units)) {
                if (u.team == Unit.TEAM_WILD && fallen) {
                    w.damage(u, 1e300, null);
                } else {
                    u.maxHp = u.hp = 1e300;
                }
            }
            app.steps(1);
        }
        return steps / 60.0;
    }

    @Check("Endless: every fifth wave brings a boss, the zone's every tenth, stronger each time, and the Ember Dragon at the 50th")
    void endless() throws ReflectiveOperationException {
        HeadlessApp app = new HeadlessApp();
        app.start();
        EndlessMode mode = new EndlessMode();
        app.startRun(mode);
        app.steps(2);
        var wave = EndlessMode.class.getDeclaredField("wave");
        var start = EndlessMode.class.getDeclaredMethod("startWave");
        wave.setAccessible(true);
        start.setAccessible(true);
        double before = 0;
        for (int n = 1; n <= 50; n++) {
            app.world().packs.clear();
            wave.setInt(mode, n - 1);
            start.invoke(mode);
            Unit b = app.world().packs.stream().flatMap(p -> p.members.stream()).filter(u -> u.boss).findFirst().orElse(null);
            same("a boss at wave " + n, n % 5 == 0, b != null);
            if (n % 10 == 0) {
                isTrue("wave " + n + " brings a zone's boss", b.type.isZoneBoss());
                double power = Progression.power(b.maxHp, b.dmg / b.atkInterval);
                isTrue("stronger than ten waves before", power > before);
                before = power;
            } else if (n % 5 == 0) {
                isTrue("wave " + n + " brings a mini boss", b.type.isMiniBoss());
            }
            same("the dragon at wave " + n, n == 50, b != null && b.type.id.equals("ember_dragon"));
        }
    }

    @Check("Endless put away, as a phone does when the player is called: the record so far is written, and the run counts once at its end")
    void endlessPutAway() {
        HeadlessApp app = new HeadlessApp();
        app.start();
        app.startRun(new EndlessMode());
        app.steps(1);
        World w = app.world();
        w.stats.kills = 1e6 + Records.get().endlessBestScore;
        int runs = Records.get().endlessRuns, best = Records.get().endlessBestScore;
        app.setAside();
        isTrue("the record", Records.get().endlessBestScore > best);
        same("no run ended", runs, Records.get().endlessRuns);
    }
}
