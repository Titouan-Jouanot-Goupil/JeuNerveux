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
        near("its health", guard.type.hp, guard.maxHp, guard.type.hp * 1e-6);
        near("its damage", guard.type.dmg, guard.dmg, guard.type.dmg * 1e-6);
        w.damage(guard, 1e12, w.player);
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

    @Check("a beaten side gate is open, also after the run and for the next one; a mini boss always joins the army")
    void gateStaysOpen() {
        isTrue("shut at first", !w.host.tileM.isGateOpen(gate.id));
        AnimalType mini = beat(gate.guard);
        isTrue("in the army", w.army.minions.stream().anyMatch(m -> m.type == mini));
        isTrue("open", w.host.tileM.isGateOpen(gate.id));
        w.commitRun();
        isTrue("saved", SaveData.peek(5).sideGateOpen[gate.id]);
        isTrue("open in the next run", adventure().world().host.tileM.isGateOpen(gate.id));
    }

    @Check("a zone's boss beaten: the gates to the next zone open, the next run starts there, the boss keeps its health")
    void zoneBoss() {
        for (int i = 0; i < 3; i++) {
            same("the way is open after the first win", i > 0, w.host.tileM.isGateOpen(0));
            beat(mode.info().boss[0]);
        }
        same("next start", 1, save.waystone);
        isTrue("the zone's boss is beaten", save.bossDefeated[0] && !save.bossDefeated[1]);
    }
}
