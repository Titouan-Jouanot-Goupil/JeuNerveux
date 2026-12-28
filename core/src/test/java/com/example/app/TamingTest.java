package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Who joins the army, as what, and how many there is room for. */
final class TamingTest {

    private static final int TRIES = 2000;

    private static World world(SaveData save) {
        save.bots.setProperty("bots.count", "0");
        return HeadlessApp.adventure(save).world();
    }

    private static Unit beaten(World w, AnimalType type) {
        Unit u = new Unit(type, Unit.TEAM_WILD, w.ts);
        u.setPosition(w.player.x + w.ts, w.player.y);
        u.rescale(w.enemyMul, w.enemyMul);
        u.hp = 0;
        return u;
    }

    private static double joined(World w, AnimalType type) {
        int n = 0;
        for (int i = 0; i < TRIES; i++) {
            Unit m = w.tryCapture(beaten(w, type));
            if (m != null) {
                n++;
                w.removeUnit(m);
            }
        }
        return n / (double) TRIES;
    }

    @Check("one beaten creature in two joins, 5% more with each rank of Taming")
    void chance() {
        SaveData save = SaveData.create(0);
        near("no rank", 0.5, joined(world(save), AnimalType.MOUSE), 0.045);
        save = SaveData.create(0);
        save.upgrades[Upgrade.TAMING.ordinal()] = 4;
        near("4 ranks", 0.7, joined(world(save), AnimalType.MOUSE), 0.045);
    }

    @Check("elites, mini bosses and bosses always join, without a charge of the Taming Bell; a full army makes room for any elite, and for the first mini boss or boss of its species, and the player is told who left; another of the same only for a weaker one")
    void strongOnes() {
        World w = world(SaveData.create(0));
        w.sureTames = 3;
        AnimalType strongest = AnimalType.strongestOf(0);
        while (!w.army.isFull()) {
            w.addStartingMinion(strongest);
        }
        int full = w.army.minions.size();
        isTrue("nobody said it yet", w.events.stream().noneMatch(e -> e.text().contains("lone wolf")));
        AnimalType mini = AnimalType.miniBossesOf(0).get(0);
        isTrue("a mini boss in the place of the strongest species", w.tryCapture(beaten(w, mini)) != null);
        same("told who left", 1L, w.events.stream().filter(e -> e.text().equals(mini.displayName + " joins you, " + strongest.displayName + " leaves: your army was full")).count());
        same("the player is told once why a mini boss is worth its hero", 1L, w.events.stream().filter(e -> e.text().contains("lone wolf")).count());
        w.army.minions.stream().filter(u -> u.type == mini).forEach(u -> u.dmg *= 1e6);
        isTrue("no second one", w.tryCapture(beaten(w, mini)) == null);
        for (AnimalType t : AnimalType.values()) {
            if (t.alwaysTamed && (t.isElite() || t.zone > 0)) {
                w.army.minions.forEach(u -> u.dmg = 0);      // any other is stronger
                isTrue(t.id + " joins", w.tryCapture(beaten(w, t)) != null);
                same("the army with " + t.id, full, w.army.minions.size());
            }
        }
        same("charges", 3, w.sureTames);
        for (AnimalType t : AnimalType.values()) {
            same(t.id + " is sure to join", t.boss || AnimalType.elites().contains(t), t.alwaysTamed);
        }
    }

    @Check("a full army lets its weakest go for a stronger creature, never for a weaker one")
    void swap() {
        World w = world(SaveData.create(0));
        w.addStartingMinion(AnimalType.MOUSE);
        while (!w.army.isFull()) {
            w.addStartingMinion(AnimalType.BEAR);
        }
        int full = w.army.minions.size();
        w.sureTames = 10;
        isTrue("a mouse finds no room", w.tryCapture(beaten(w, AnimalType.MOUSE)) == null);
        isTrue("a bear takes the mouse's", w.tryCapture(beaten(w, AnimalType.BEAR)) != null);
        same("as many", full, w.army.minions.size());
        isTrue("bears only", w.army.minions.stream().allMatch(u -> u.type == AnimalType.BEAR));
        isTrue("no better than those there: no room", w.tryCapture(beaten(w, AnimalType.BEAR)) == null);
        same("one charge of the bell spent", 9, w.sureTames);
    }

    @Check("a creature joins in full health, with its species' tamed strength, whatever the cycle")
    void strength() {
        for (int cycle : new int[]{0, 2}) {
            SaveData save = SaveData.create(0);
            save.cycle = cycle;
            World w = world(save);
            w.sureTames = 1;
            for (AnimalType t : new AnimalType[]{AnimalType.WOLF, AnimalType.elites().get(0), AnimalType.bossOfZone(0)}) {
                Unit m = w.tryCapture(beaten(w, t));
                near(t.id + " health", t.tamedToughness * w.minionToughness(), m.maxToughness(), m.maxToughness() * 1e-9);
                near(t.id + " damage", t.tamedForce * w.minionForce(), m.force(), m.force() * 1e-9);
                near(t.id + " is not wounded", m.maxHp, m.hp, 1e-9);
            }
        }
    }

    @Check("in play the army holds what the shaman's level and Leadership allow, and no more")
    void limit() {
        SaveData save = SaveData.create(0);
        save.level = 30;
        save.upgrades[Upgrade.LEADERSHIP.ordinal()] = 6;
        World w = world(save);
        same("the limit", World.armyCap(30, 6), w.army.cap);
        w.sureTames = 100;
        for (int i = 0; i < 40; i++) {
            w.tryCapture(beaten(w, AnimalType.WOLF));
        }
        same("creatures", World.armyCap(30, 6), w.army.minions.size());
        isTrue("a companion of the start finds no room either", w.addStartingMinion(AnimalType.WOLF) == null);
    }
}
