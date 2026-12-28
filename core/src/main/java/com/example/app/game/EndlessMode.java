package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.core.Text;
import com.example.app.music.Track;

import java.util.List;

/**
 * Endless Survival: an arena, waves of hunting animals that grow stronger: a zone boss every 10 waves (the Ember
 * Dragon every 50), a mini boss on the other multiples of 5, elite packs now and then (1 pack in 25).
 * Always a fresh start: no save, no camp upgrades (both abilities are unlocked), heroes and discovered species
 * start empty every run. Only the records are kept. Score = kills x 10 + waves x 100 + bosses x 500.
 */
public class EndlessMode extends GameMode {

    public static final String MAP = "arena";
    /** The classic map of this run: the arena, or in the debug mode another map an editor's Play button names. */
    private final String map;

    public EndlessMode() {
        this(MAP);
    }

    /** Debug mode (an editor's Play button, -Djn.play=map:<name>): Endless on another classic map. */
    public EndlessMode(String map) {
        this.map = map;
    }
    // From balance.properties ({@link #balance()}; the defaults there)
    public static double WAVE_TIME;
    public static final double CLEAR_DELAY = 4;
    public static int MAX_WILD;
    /** Ladder rungs climbed per wave: each wave is ~x1.4 stronger (x2 every two waves). */
    public static final double RUNGS_PER_WAVE = 0.5;
    public static int MAX_PACKS;
    /** Seconds before the first wave (time to tame the calm animals around). */
    public static double FIRST_WAVE;

    static {
        balance();
    }

    /**
     * The Endless numbers of balance.properties: at the start, and again at a live save of the creature designer (debug mode): the
     * next wave uses them, the one counting down keeps its time.
     */
    static void balance() {
        WAVE_TIME = Balance.number("endless.wave_seconds", 35, 1, 600);
        MAX_WILD = Balance.whole("endless.max_wild", 140, 1, 1000);
        MAX_PACKS = Balance.whole("endless.max_packs", 6, 1, 100);
        FIRST_WAVE = Balance.number("endless.first_wave_seconds", 10, 0, 600);
    }

    int wave;
    double waveTimer = FIRST_WAVE;
    /** Creatures of the weakest species tamed at the start (Endless has no camp upgrades). */
    public static final int START_BAND = 3;
    double clearTimer = -1;
    int waveAlive;
    double bannerTimer;
    String banner;
    private int bestBefore;

    @Override
    public void start() {
        bestBefore = Records.get().endlessBestScore;
        w.host.tileM.loadMap(map);
        double cx = w.host.tileM.getMaxWorldCol() / 2 * w.ts + w.ts / 2.0;
        double cy = w.host.tileM.getMaxWorldRow() / 2 * w.ts + w.ts * 0.8;
        w.spawnPlayer(cx, cy, AdventureMode.SHAMAN_HP, AdventureMode.SHAMAN_DMG);
        w.applyUpgrades(new int[Upgrade.values().length]);
        w.abilities.unlocked[Abilities.WAR_CRY] = true;
        w.abilities.unlocked[Abilities.SPIRIT_BOLT] = true;
        w.companionZone = 0;      // the weakest species
        for (int i = 0; i < START_BAND; i++) {
            w.addStartingMinion(w.companionType());
        }
        // A few calm packs of the two weakest species to tame before the first wave
        List<AnimalType> ladder = AnimalType.ladder();
        for (int i = 0; i < 3; i++) {
            if (w.randomSpotIn(3, 3, w.host.tileM.getMaxWorldCol() - 4, w.host.tileM.getMaxWorldRow() - 4, w.ts * 5, w.tmp)) {
                w.spawnPack(ladder.get(i == 0 ? 1 : 0), w.tmp[0], w.tmp[1], 3, 6);
            }
        }
        showBanner("Survive!", 2.5);
    }

    @Override
    public Track music() {
        return Track.ENDLESS;
    }

    private void showBanner(String text, double seconds) {
        banner = text;
        bannerTimer = seconds;
    }

    public int score() {
        return Text.whole(w.stats.kills) * 10 + Math.max(0, wave - 1) * 100 + w.stats.bossesKilled * 500;
    }

    // ------------------------------------------------------------------ WAVES

    private boolean edgeSpot(double[] out) {
        int cols = w.host.tileM.getMaxWorldCol(), rows = w.host.tileM.getMaxWorldRow();
        for (int attempt = 0; attempt < 20; attempt++) {
            int side = (int) (Math.random() * 4);
            int c0, c1, r0, r1;
            switch (side) {
                case 0 -> { c0 = 1; c1 = 3; r0 = 1; r1 = rows - 2; }
                case 1 -> { c0 = cols - 4; c1 = cols - 2; r0 = 1; r1 = rows - 2; }
                case 2 -> { c0 = 1; c1 = cols - 2; r0 = 1; r1 = 3; }
                default -> { c0 = 1; c1 = cols - 2; r0 = rows - 4; r1 = rows - 2; }
            }
            if (w.randomSpotIn(c0, r0, c1, r1, w.ts * 6, out)) {
                return true;
            }
        }
        return false;
    }

    private void startWave() {
        wave++;
        w.stats.wave = wave;
        // Waves climb the species ladder; past its strongest species they keep growing x2 per rung
        double rung = rungOf(wave);
        List<AnimalType> ladder = AnimalType.ladder();
        double top = ladder.get(ladder.size() - 1).rung;
        w.enemyMul = Progression.rungMul(Math.max(0, rung - top));
        waveTimer = WAVE_TIME;
        clearTimer = -1;
        // Packs are tuned for the Adventure army (with Leadership): scale them to this run's army
        double armyShare = Math.min(1, w.army.cap / (double) Progression.expectedArmy(
                (int) Math.round(Progression.levelAtRung(rung)), Progression.zoneOfRung(rung) - 1));
        int packs = Math.min(MAX_PACKS, 2 + wave / 6);

        if (wave % 5 == 0) {
            // The boss of the zone this wave is in (the Ember Dragon every 50 waves, a mini boss of that zone on the
            // waves that are not multiples of 10), brought to the wave's rung: like a zone boss against an army of its
            // zone's strongest species
            int b = wave % 50 == 0 ? 9 : Math.min(8, Progression.zoneOfRung(rung));
            AnimalType boss = AdventureLayout.BOSSES[b];
            List<AnimalType> minis = AnimalType.miniBossesOf(b);
            if (wave % 10 != 0 && !minis.isEmpty()) {
                boss = minis.get((wave / 10) % minis.size());
            }
            if (edgeSpot(w.tmp)) {
                WildPack p = w.spawnPack(boss, w.tmp[0], w.tmp[1], 1, 999);
                p.hunting = true;
                p.aggro = true;
                double mul = w.enemyMul * Progression.rungMul(rung - 1 - Progression.topRung(boss.zone)) * armyShare;
                for (Unit u : p.members) {
                    u.rescale(mul, mul, Points.grown(mul));
                    u.hp = u.maxHp;
                }
            }
            packs = Math.max(1, packs / 2);
            showBanner("Wave " + wave + " - " + w.nameOf(boss) + "!", 3);
        } else {
            showBanner("Wave " + wave, 2);
        }

        List<AnimalType> pool = AnimalType.ladder();
        List<AnimalType> elites = AnimalType.elites();
        for (int i = 0; i < packs && wildCount() < MAX_WILD; i++) {
            AnimalType t = Math.random() < w.eliteChance()
                    ? AnimalType.pickNear(elites, rung, 3, 1.5)
                    : AnimalType.pickNear(pool, rung, 1.5, 0.6);
            int n = Math.max(1, (int) Math.round(t.packSize() * armyShare));
            if (!edgeSpot(w.tmp)) {
                break;
            }
            WildPack p = w.spawnPack(t, w.tmp[0], w.tmp[1], n, 999);
            p.hunting = true;
            p.aggro = true;
        }
    }

    @Override
    public int creatureTier() {
        return Progression.zoneOfRung(rungOf(Math.max(1, wave)));
    }

    /** Ladder rung of a wave's creatures. */
    public static double rungOf(int wave) {
        return (wave - 1) * RUNGS_PER_WAVE;
    }

    private int wildCount() {
        int n = 0;
        for (Unit u : w.units) {
            if (u.team == Unit.TEAM_WILD && !u.dead) {
                n++;
            }
        }
        return n;
    }

    @Override
    public void update(double dt) {
        if (w.ending) {
            return;
        }
        bannerTimer -= dt;
        waveTimer -= dt;
        waveAlive = 0;
        for (WildPack p : w.packs) {
            if (p.hunting) {
                waveAlive += p.members.size();
            }
        }
        if (wave > 0 && waveAlive == 0 && clearTimer < 0) {
            clearTimer = CLEAR_DELAY;
            double bonus = wave * 3;
            w.addEssence(bonus);
            showBanner("Wave " + wave + " cleared!  +" + Math.round(bonus * w.essenceMul) + " essence", 2.5);
        }
        if (clearTimer >= 0) {
            clearTimer -= dt;
            if (clearTimer < 0) {
                waveTimer = 0;
            }
        }
        if (waveTimer <= 0) {
            startWave();
        }
    }

    @Override
    public void onWildKilled(Unit victim, Unit killer) {
        if (victim.boss) {
            w.stats.bossesKilled++;
            w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated!", Palette.GOLD, Effects.LARGE, 3);
        }
    }

    @Override
    public void onPlayerDeath() {
        w.endRun(false, "Fallen at wave " + Math.max(1, wave));
    }

    @Override
    public void onRunEnd(boolean victory) {
        // Endless keeps nothing but its records
        Records.get().endlessRuns++;
        w.stats.score = score();
        keepRecord();
    }

    /** A phone may end the game while the player is away: a record of this run is written before that. */
    
    public void setAside() {
        keepRecord();
    }

    private void keepRecord() {
        Records r = Records.get();
        r.endlessBestScore = Math.max(r.endlessBestScore, score());
        r.endlessBestWave = Math.max(r.endlessBestWave, wave);
        r.save();
    }

    @Override
    public void addEndLines(List<String[]> lines) {
        lines.add(new String[]{"Wave reached", String.valueOf(wave)});
        boolean record = w.stats.score > bestBefore;
        lines.add(new String[]{record ? "Score  (new record!)" : "Score", String.valueOf(w.stats.score)});
        lines.add(new String[]{"Best score", String.valueOf(Math.max(bestBefore, w.stats.score))});
    }


    @Override
    public boolean announcesDiscoveries() {
        return true;
    }

    @Override
    public GameMode freshCopy() {
        return new EndlessMode(map);
    }

    @Override
    public boolean quickLeveling() {
        return true;
    }

    @Override
    public String name() {
        return "Endless Survival";
    }
}
