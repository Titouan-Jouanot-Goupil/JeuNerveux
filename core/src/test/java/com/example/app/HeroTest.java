package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** A hero in play: its kills, its levels. */
final class HeroTest {

    private final HeadlessApp app;
    private final World w;
    private final AnimalType t = AnimalType.BEAR;

    HeroTest() {
        SaveData save = SaveData.create(2);
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
    }

    private void kill(Unit killer) {
        Unit u = w.spawnPack(t, w.player.x + 3 * w.ts, w.player.y, 1, 10).members.get(0);
        w.damage(u, 2 * u.maxToughness(), killer);
        w.damage(u, 2 * u.maxToughness(), killer);     // two blows in the same step
        app.steps(1);
    }

    @Check("one creature the player's side kills is one kill for its hero, whoever strikes and however many blows")
    void oneKill() {
        kill(w.player);
        same("by the shaman", 1.0, w.heroes.kills[t.ordinal()]);
        kill(w.addStartingMinion(AnimalType.WOLF));
        same("by the army", 2.0, w.heroes.kills[t.ordinal()]);
        same("kills of the run", 2.0, w.stats.kills);
        kill(null);
        same("by nobody", 2.0, w.heroes.kills[t.ordinal()]);
        same("no other hero", 2.0, java.util.Arrays.stream(w.heroes.kills).sum());
    }

    @Check("a hero, the player's or a rival's, strikes a tile and a half farther than its species: over the army around the foe")
    void reach() {
        w.heroes.kills[t.ordinal()] = 1e6;
        isTrue("deployed", w.heroes.deploy(t));
        app.steps(1);
        Unit hero = w.units.stream().filter(u -> u.hero && !u.dead).findFirst().orElseThrow(), foe = w.spawnPack(AnimalType.WOLF, w.player.x, w.player.y, 1, 10).members.get(0);
        near("reach", (t.reach + 1.5) * w.ts, hero.reach, 1e-9);
        near("a rival's", hero.reach, HeroRoster.hero(t, 3, w.ts).reach, 1e-9);
        foe.setPosition(hero.x + hero.radius + foe.radius + (t.reach + 1.4) * w.ts, hero.y);
        isTrue("in its reach", hero.inReach(foe));
        isTrue("not in its species'", !w.addStartingMinion(t).inReach(foe));
    }

    @Check("five heroes fight at the same time, not one more, and one taken out makes room")
    void five() {
        AnimalType[] known = java.util.Arrays.stream(AnimalType.values()).filter(s -> !s.boss).limit(7).toArray(AnimalType[]::new);
        for (int i = 0; i < known.length; i++) {
            w.heroes.kills[known[i].ordinal()] = 1e6;
            same("hero " + (i + 1), i < 5, w.heroes.deploy(known[i]));
        }
        app.steps(1);
        same("in the field", 5L, w.units.stream().filter(u -> u.hero && !u.dead).count());
        w.heroes.recall(known[0]);
        isTrue("room for another", w.heroes.deploy(known[6]));
        isTrue("for one", !w.heroes.deploy(known[5]));
    }

    @Check("a hero in the field grows at the kill that brings a level, to x9 strength at the last, and keeps its share of health")
    void levels() {
        w.heroes.kills[t.ordinal()] = HeroRoster.killsForLevel(t, 1) - 1;
        isTrue("sent", w.heroes.deploy(t));
        app.steps(1);
        Unit h = w.heroes.unitOf(t);
        near("fresh", t.heroToughness * w.minionToughness(), h.maxToughness(), h.maxToughness() * 1e-9);
        h.hp = h.maxHp / 2;
        w.heroes.onKill(t, 1);
        same("level", 1, w.heroes.level(t));
        double mul = Math.pow(HeroRoster.strength(1), 2 / 3.0);
        near("health", t.heroToughness * w.minionToughness() * mul, h.maxToughness(), h.maxToughness() * 1e-9);
        near("damage", t.heroForce * w.minionForce() * mul, h.force(), h.force() * 1e-9);
        near("half healthy still", 0.5, h.hp / h.maxHp, 1e-9);
        while (w.heroes.level(t) < 20) {
            w.heroes.onKill(t, 1);
        }
        near("x9 strength", 9, Math.pow(h.maxToughness() / (t.heroToughness * w.minionToughness()), 1.5), 1e-6);
    }
}
