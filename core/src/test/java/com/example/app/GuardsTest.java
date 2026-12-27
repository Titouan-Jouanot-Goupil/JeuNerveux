package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.DebugFlags;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.world.WorldInfo;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Bosses, mini bosses and the gates they keep. */
final class GuardsTest {

    private final SaveData save = SaveData.create(5);
    private HeadlessApp app = adventure();
    private World w = app.world();
    private AdventureMode mode = (AdventureMode) w.mode;
    /** The side gate whose mini boss the tests beat: the first of the map. */
    private final WorldInfo.Gate gate = mode.info().sideGates().get(0);

    GuardsTest() {
        DebugFlags.bossRespawn = 0;      // back at once
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
    }

    private HeadlessApp adventure() {
        save.bots.setProperty("bots.count", "0");
        return HeadlessApp.adventure(save);
    }

    /** The boss or mini boss that stands at a tile, its health its species' own, killed by the player. */
    private AnimalType beat(int[] at) {
        w.player.setPosition((at[0] + 1.5) * w.ts, (at[1] + 0.5) * w.ts);
        Unit guard = null;
        for (int i = 0; i < 600 && guard == null; i++) {
            app.steps(1);
            for (Unit u : w.units) {
                if (u.type != null && u.type.boss && !u.dead && u.team == Unit.TEAM_WILD
                        && Math.hypot(u.x / w.ts - at[0], u.y / w.ts - at[1]) < 12) {
                    guard = u;
                }
            }
        }
        isTrue("it stands there", guard != null);
        near("its health", guard.type.wildStats().health(), guard.maxHp, guard.type.wildStats().health() * 1e-6);
        near("its damage", guard.type.wildStats().strength(), guard.dmg, guard.type.wildStats().strength() * 1e-6);
        w.damage(guard, 2 * guard.maxToughness(), w.player);
        app.steps(2);
        isTrue("it fell", guard.dead);
        return guard.type;
    }

    @Check("a mini boss beaten five times comes back just as strong")
    void neverStronger() {
        for (int i = 0; i < 5; i++) {
            beat(gate.guard);
        }
    }

    /** The player walks up to that gate. */
    private void walkUpTo(WorldInfo.Gate to) {
        int[] at = mode.beforeGate(to);
        w.player.setPosition((at[0] + 0.5) * w.ts, (at[1] + 0.5) * w.ts);
        app.steps(2);
    }

    @Check("a mini boss brings the key of its side gate, which opens as the shaman walks up to it and stays open in the next runs")
    void gateStaysOpen() {
        walkUpTo(gate);
        isTrue("shut without its key", !w.host.tileM.isGateOpen(gate.id));
        AnimalType mini = beat(gate.guard);
        isTrue("in the army", w.army.minions.stream().anyMatch(m -> m.type == mini));
        same("a whole key", 1.0, save.keys[gate.id]);
        isTrue("shut until the shaman is there", !w.host.tileM.isGateOpen(gate.id));
        walkUpTo(gate);
        isTrue("open", w.host.tileM.isGateOpen(gate.id));
        same("the key is gone", 0.0, save.keys[gate.id]);
        beat(gate.guard);
        same("no key of an open gate", 0.0, save.keys[gate.id]);
        w.commitRun();
        isTrue("saved", SaveData.peek(5).gateOpen[gate.id]);
        isTrue("open in the next run", adventure().world().host.tileM.isGateOpen(gate.id));
    }

    @Check("a zone's boss brings the key of the next zone's gate: a death does not lose it, and behind that gate the next run starts")
    void zoneBoss() {
        beat(mode.info().boss[0]);
        beat(mode.info().boss[0]);
        same("one key, however often the boss falls", 1.0, save.keys[0]);
        isTrue("the zone's boss is beaten", save.bossDefeated[0] && !save.bossDefeated[1]);
        same("the next run starts in zone 1", 0, save.startZone(10));
        w.commitRun();
        app = adventure();
        w = app.world();
        mode = (AdventureMode) w.mode;
        isTrue("still shut", !w.host.tileM.isGateOpen(0));
        same("still there after the run", 1.0, save.keys[0]);
        walkUpTo(mode.info().gateById(0));
        isTrue("open", w.host.tileM.isGateOpen(0));
        same("the next run starts in zone 2", 1, save.startZone(10));
        same("a second camp hut", 2, mode.huts().size());
    }

    @Check("a beaten mini boss whose key is still to use is away for minutes in the next run too, like one whose gate is open")
    void awayWithItsKey() {
        beat(gate.guard);
        same("the key", 1.0, save.keys[gate.id]);
        DebugFlags.bossRespawn = 300;
        w.endRun(false, "The end");
        app = adventure();
        mode = (AdventureMode) app.world().mode;
        isTrue("away", mode.guardRespawnLeft(0) > 100);
    }

    @Check("a lair is remembered once its mini boss is beaten in this cycle, whatever the cycles before")
    void lairOfALaterCycle() {
        WorldInfo.Gate lair = mode.info().lairs.get(0);
        w.heroes.kills[AnimalType.miniBossesOf(lair.a).get(0).ordinal()] = 7;
        w.heroes.kills[AnimalType.miniBossesOf(lair.a).get(1).ordinal()] = 7;
        beat(lair.guard);
        isTrue("remembered", save.gateOpen[lair.id]);
    }

    @Check("the mini boss of a lair and the last boss keep no gate: no key")
    void noGateNoKey() {
        beat(mode.info().lairs.get(0).guard);
        beat(mode.info().boss[mode.info().zones - 1]);
        for (double key : save.keys) {
            same("key", 0.0, key);
        }
    }
}
