package com.example.app.game;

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
     * Creature tier (0-9) of the place the shaman is in, or -1: species are drawn bigger the stronger they are
     * for that tier (see {@link World#drawScale}).
     */
    public int creatureTier() {
        return -1;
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
