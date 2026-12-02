package com.example.app.game;

import com.example.app.ui.Gui;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Endless Survival: an arena, waves of hunting animals that grow stronger, a boss every 5 waves.
 * Always a fresh start: no save, no camp upgrades (both abilities are unlocked), heroes and discovered species
 * start empty every run. Only the records are kept. Score = kills x 10 + waves x 100 + bosses x 500.
 */
public class EndlessMode extends GameMode {

    public static final String MAP = "arena";
    public static final double WAVE_TIME = 35;
    public static final double CLEAR_DELAY = 4;
    public static final int MAX_WILD = 140;
    /** Wave at which the last zone's creatures are reached. */
    public static final int LAST_ZONE_WAVE = 37;

    private int wave;
    private double waveTimer = FIRST_WAVE;
    /** Seconds before the first wave (time to tame the calm animals around). */
    public static final double FIRST_WAVE = 10;
    /** Meadow creatures tamed at the start (Endless has no camp upgrades). */
    public static final int START_BAND = 3;
    private double clearTimer = -1;
    private int waveAlive;
    private double bannerTimer;
    private String banner;
    private int bestBefore;

    @Override
    public void start() {
        bestBefore = Records.get().endlessBestScore;
        w.gc.tileM.loadMap(MAP);
        double cx = w.gc.tileM.getMaxWorldCol() / 2 * w.ts + w.ts / 2.0;
        double cy = w.gc.tileM.getMaxWorldRow() / 2 * w.ts + w.ts * 0.8;
        w.spawnPlayer(cx, cy, AdventureMode.SHAMAN_HP, AdventureMode.SHAMAN_DMG);
        w.applyUpgrades(new int[Upgrade.values().length]);
        w.abilities.unlocked[Abilities.WAR_CRY] = true;
        w.abilities.unlocked[Abilities.SPIRIT_BOLT] = true;
        w.companionZone = 1;      // creatures of the first zone
        for (int i = 0; i < START_BAND; i++) {
            w.addStartingMinion(w.companionType());
        }
        // A few calm meadow animals to tame before the first wave
        for (int i = 0; i < 3; i++) {
            if (w.randomSpotIn(3, 3, w.gc.tileM.getMaxWorldCol() - 4, w.gc.tileM.getMaxWorldRow() - 4, w.ts * 5, w.tmp)) {
                w.spawnPack(i == 0 ? AnimalType.RABBIT : AnimalType.MOUSE, w.tmp[0], w.tmp[1], 3, 6);
            }
        }
        showBanner("Survive!", 2.5);
    }

    private void showBanner(String text, double seconds) {
        banner = text;
        bannerTimer = seconds;
    }

    public int score() {
        return w.stats.kills * 10 + Math.max(0, wave - 1) * 100 + w.stats.bossesKilled * 500;
    }

    // ------------------------------------------------------------------ WAVES

    private static int packSize(AnimalType t) {
        return t.packSize() + (t.packMax > 1 ? 1 : 0);
    }

    private boolean edgeSpot(double[] out) {
        int cols = w.gc.tileM.getMaxWorldCol(), rows = w.gc.tileM.getMaxWorldRow();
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
        // The zone tables already grow ~x1.6 per zone (one zone every 4 waves); past the last zone, waves grow fast
        w.enemyMul = 1 + 0.03 * (wave - 1) + 0.10 * Math.max(0, wave - LAST_ZONE_WAVE);
        w.rewardMul = 1 + 0.05 * (wave - 1);
        w.eliteChance = Math.min(0.30, 0.04 + 0.012 * wave);
        waveTimer = WAVE_TIME;
        clearTimer = -1;

        int budget = (int) (18 + wave * 12 + Math.pow(wave, 1.6) * 2.6);
        int maxZone = Math.min(9, (wave - 1) / 4);
        int minZone = Math.max(0, maxZone - 1);

        if (wave % 5 == 0) {
            // Zone bosses in order; the Ember Dragon every 50 waves
            int b = wave % 50 == 0 ? 9 : Math.min(8, (wave / 5 - 1) % 9);
            AnimalType boss = AdventureLayout.BOSSES[b];
            if (edgeSpot(w.tmp)) {
                WildPack p = w.spawnPack(boss, w.tmp[0], w.tmp[1], 1, 999);
                p.hunting = true;
                p.aggro = true;
            }
            budget /= 2;
            showBanner("Wave " + wave + " - " + w.nameOf(boss) + "!", 3);
        } else {
            showBanner("Wave " + wave, 2);
        }

        List<AnimalType> pool = new ArrayList<>();
        for (AnimalType t : AnimalType.CAPTURABLE) {
            if (t.zone >= minZone && t.zone <= maxZone) {
                pool.add(t);
            }
        }
        int guard = 0;
        while (budget > 0 && guard++ < 40 && wildCount() < MAX_WILD) {
            AnimalType t = pool.get((int) (Math.random() * pool.size()));
            int n = packSize(t);
            if (!edgeSpot(w.tmp)) {
                break;
            }
            WildPack p = w.spawnPack(t, w.tmp[0], w.tmp[1], n, 999);
            p.hunting = true;
            p.aggro = true;
            // Cost in "zone-0 skirmishers" (4 points each), whatever the zone
            double tierXp = AnimalType.BASE_XP * Math.pow(AnimalType.TIER_XP, t.zone);
            budget -= (int) Math.max(1, Math.round(4 * t.xp / tierXp)) * n;
        }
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
            w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated!", Gui.GOLD, Effects.LARGE, 3);
        }
    }

    @Override
    public void onPlayerDeath() {
        w.endRun(false, "Fallen at wave " + Math.max(1, wave));
    }

    @Override
    public void onRunEnd(boolean victory) {
        // Endless keeps nothing but its records
        Records r = Records.get();
        w.stats.score = score();
        r.endlessRuns++;
        r.endlessBestScore = Math.max(r.endlessBestScore, w.stats.score);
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
    public void drawHud(Graphics2D g2) {
        int x = w.gc.screenWidth - 190, y = 10;
        Gui.panel(g2, x, y, 180, 74);
        Gui.text(g2, "Wave " + Math.max(1, wave), x + 12, y + 26, Gui.H2, Gui.GOLD);
        String next = clearTimer >= 0 ? "Next wave soon" : "Next wave " + (int) Math.ceil(Math.max(0, waveTimer)) + "s";
        Gui.text(g2, next, x + 12, y + 46, Gui.SMALL, Gui.TEXT);
        Gui.text(g2, "Enemies " + waveAlive + "   Score " + score(), x + 12, y + 64, Gui.SMALL, Gui.MUTED);

        if (bannerTimer > 0 && banner != null) {
            Composite old = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, bannerTimer)));
            Gui.textCentered(g2, banner, w.gc.screenWidth / 2, 140, Gui.H1, Gui.GOLD);
            g2.setComposite(old);
        }
    }

    @Override
    public boolean announcesDiscoveries() {
        return true;
    }

    @Override
    public GameMode freshCopy() {
        return new EndlessMode();
    }

    @Override
    public String name() {
        return "Endless Survival";
    }
}
