package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.ui.Gui;

import java.awt.Graphics2D;

/** Rules of a world: map, spawns, victory / defeat. */
public abstract class GameMode {

    protected World w;

    void attach(World world) {
        this.w = world;
    }

    /** Load the map and create the starting units. */
    public abstract void start();

    public void update(double dt) {
    }

    /** A wild unit was killed by the player's team. */
    public void onWildKilled(Unit victim, Unit killer) {
    }

    /** A wild unit was killed by a bot shaman's side (Adventure). */
    public void onWildKilledByBot(Unit victim, com.example.app.game.bots.BotShaman bot) {
    }

    /** A wild unit was killed by another species (Adventure, 4.20.31: a guard can die while it hunts). */
    public void onWildKilledByWild(Unit victim) {
    }

    public void onPlayerDeath() {
    }

    /** Called once when the run ends (save progress here). */
    public void onRunEnd(boolean victory) {
    }

    /** Extra lines for the end of run summary (label, value). */
    public void addEndLines(java.util.List<String[]> lines) {
    }

    /** A new instance of this mode, to play again. */
    public abstract GameMode freshCopy();

    /** True for modes whose run can be kept and resumed later ("Save and quit"). */
    public boolean canSaveRun() {
        return false;
    }

    /** Keep the run in progress so it can be resumed (only when {@link #canSaveRun()}). */
    public void saveRun() {
    }

    /** True when the run's Spirit Essence goes to a save (shown at the end of the run). */
    public boolean banksEssence() {
        return false;
    }

    /** Show a message the first time a species is killed. */
    public boolean announcesDiscoveries() {
        return false;
    }

    /**
     * Creature tier (0-9) of the place the shaman is in, or -1 (the bestiary compares species with it; sizes no
     * longer depend on it, see {@link World#drawScale}).
     */
    public int creatureTier() {
        return -1;
    }

    /** Roaming packs do not pick a spot here (the area around the start). */
    public boolean isSafeArea(double x, double y) {
        return false;
    }

    /** True when waves set the pace (Endless): the quick XP curve, no XP cut for creatures below the level. */
    public boolean quickLeveling() {
        return false;
    }

    /** True when wild species fight each other's roaming packs (see {@link World#isRival}). */
    public boolean wildInfighting() {
        return false;
    }

    /** True when the run has days and nights (see {@link World#darkness}). */
    public boolean hasDayNight() {
        return true;
    }

    /** Seconds of play on the day clock (see {@link World#clockHours}): the run time here. */
    public double clockTime() {
        return w.stats.time;
    }

    /** What the stats panel says at night (the moon is beside it). */
    public String nightLabel() {
        return "Night: elites x2";
    }

    /** Night fell (true) or day broke (false). */
    public void onNightChange(boolean night) {
        if (w.player != null && !w.player.dead) {
            w.effects.text(w.player.x, w.player.y - w.ts * 2.2, night ? "Night falls: more elites" : "Day breaks",
                    night ? Rgb.of(150, 170, 255) : Palette.GOLD, Effects.LARGE, 2.5);
        }
    }

    /** True when kills give gold, kept in a save (Adventure: merchants, items, seasons). */
    public boolean hasEconomy() {
        return false;
    }

    /** Gold earned by a kill (only when {@link #hasEconomy()}). */
    public void onGold(double amount) {
    }

    /** False when heroes cannot be deployed or recalled here (Adventure: away from a camp hut). */
    public boolean canChangeHeroes() {
        return true;
    }

    /** Line shown in the hero panel about where heroes can be changed, or null for the default text. */
    public String heroChangeHint() {
        return null;
    }

    /** Drawn on the ground, under the creatures (camera offsets in pixels). */
    public void drawGround(Graphics2D g2, int camX, int camY) {
    }

    /** Drawn over the creatures, under the night (season tint and particles). */
    public void drawWeather(Graphics2D g2, int camX, int camY) {
    }

    /** Sky layer, over the night (flocks in flight). */
    public void drawSky(Graphics2D g2, int camX, int camY) {
    }

    /** False for modes without the run HUD (map editor free roam). */
    public boolean showHud() {
        return true;
    }

    /** Extra HUD drawn on top of the world. */
    public void drawHud(Graphics2D g2) {
    }

    public abstract String name();
}
