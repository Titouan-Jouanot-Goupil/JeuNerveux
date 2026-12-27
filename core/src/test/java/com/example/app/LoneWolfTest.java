package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoublePredicate;

import static com.example.app.Checks.isTrue;

/** What a mini boss or a boss is worth in an army, fought out in the game itself. */
final class LoneWolfTest {

    private final HeadlessApp app;
    private final World w;
    private final double[] ground;

    LoneWolfTest() {
        SaveData save = SaveData.create(3);
        save.bots.setProperty("bots.count", "0");
        Arrays.fill(save.gateOpen, true);
        app = HeadlessApp.adventure(save);
        w = app.world();
        w.army.cap = 99;
        ground = open();
    }

    /** The middle of open ground, nine tiles each way, near the start. */
    private double[] open() {
        for (int far = 12; far < 200; far += 2) {
            for (double turn = 0; turn < 2 * Math.PI; turn += 0.157) {
                double x = w.player.x + Math.cos(turn) * far * w.ts, y = w.player.y + Math.sin(turn) * far * w.ts;
                if (isOpen(x, y)) {
                    return new double[]{x, y};
                }
            }
        }
        throw new IllegalStateException("no open ground");
    }

    private boolean isOpen(double x, double y) {
        for (int i = 0; i < 19 * 19; i++) {
            if (w.isBlocked(x + (i % 19 - 9) * w.ts, y + (i / 19 - 9) * w.ts, w.player)) {
                return false;
            }
        }
        return true;
    }

    private void clear() {
        new ArrayList<WildPack>(w.packs).forEach(w::removePack);
        w.units.stream().filter(u -> !u.isPlayer && !u.isVillager()).toList().forEach(w::removeUnit);
        w.army.minions.clear();
    }

    /** An army of that many of a species, its shaman only looking on, beats its zone's boss made that many times as strong (health and damage). */
    private boolean beats(AnimalType species, int many, double strong) {
        clear();
        w.player.setPosition(ground[0], ground[1] + 6 * w.ts);
        app.steps(2);
        clear();
        AnimalType kind = AnimalType.bossOfZone(species.zone);
        Unit boss = w.spawnPack(kind, ground[0], ground[1], 1, 10).leader();
        boss.maxHp = boss.hp = kind.wildStats().health() * strong;
        boss.dmg = boss.baseDmg = kind.wildStats().strength() * strong;
        List<Unit> army = new ArrayList<>();
        for (int i = 0; i < many; i++) {
            Unit u = new Unit(species, Unit.TEAM_PLAYER, w.ts);
            u.setPosition(w.player.x + Math.cos(i * 2.4) * w.ts, w.player.y + Math.sin(i * 2.4) * w.ts);
            w.army.minions.add(u);
            w.addUnit(u);
            army.add(u);
        }
        w.army.assignSlots();
        for (int i = 0; i < 240 * 60 && !boss.dead && army.stream().anyMatch(u -> !u.dead); i++) {
            w.player.maxHp = w.player.hp = 1e30;        // each step: a new level gives it back its own
            w.player.dmg = 0;
            app.steps(1);
        }
        return boss.dead;
    }

    /** Two of three times. */
    private static boolean mostly(DoublePredicate won, double strong) {
        boolean first = won.test(strong);
        return first == won.test(strong) ? first : won.test(strong);
    }

    /** How strong a boss it beats half of the time. */
    private static double limit(DoublePredicate won) {
        double low = Math.log(0.01), high = Math.log(4);
        for (int i = 0; i < 8; i++) {
            double middle = (low + high) / 2;
            boolean more = mostly(won, Math.exp(middle));
            low = more ? middle : low;
            high = more ? high : middle;
        }
        return Math.exp((low + high) / 2);
    }

    @Check("in an army a mini boss or a boss is worth a little more than one of its zone's strongest species: a full army of them beats a boss a little stronger, not one twice as strong")
    void copies() {
        for (int[] at : new int[][]{{0, 6}, {2, 14}, {6, 23}}) {
            new LoneWolfTest().copies(at[0], at[1]);
        }
    }

    private void copies(int zone, int many) {
        AnimalType best = AnimalType.strongestOf(zone);
        double strongest = limit(m -> beats(best, many, m));
        for (AnimalType t : big(zone)) {
            isTrue(t.id + " beats what " + best.id + " does", mostly(m -> beats(t, many, m), 0.88 * strongest));
            isTrue(t.id + " is no hero", !mostly(m -> beats(t, many, m), 1.6 * strongest));
        }
    }

    @Check("only as a hero does a mini boss or a boss give all its strength, far more than its copy and than its zone's strongest species")
    void heroes() {
        for (int z = 0; z < Progression.ZONES; z++) {
            AnimalType best = AnimalType.strongestOf(z);
            for (AnimalType t : big(z)) {
                double hero = Progression.power(t.heroToughness, t.heroForce / t.atk);
                isTrue(t.id + "'s hero", hero > 3 * Progression.power(best.heroToughness, best.heroForce / best.atk));
                isTrue(t.id + "'s copy", hero > 3 * Progression.power(t.tamedToughness, t.tamedForce / t.atk));
            }
        }
    }

    private static List<AnimalType> big(int zone) {
        List<AnimalType> big = new ArrayList<>(AnimalType.miniBossesOf(zone));
        big.add(AnimalType.bossOfZone(zone));
        return big;
    }
}
