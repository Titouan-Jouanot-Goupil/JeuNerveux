package com.example.app.game;

import com.example.app.core.Rgb;

import java.util.Arrays;

/**
 * The dark path: the first time the player's side leaves nobody standing in a zone's village before the morning, a shadow spreads over that
 * zone, and stays. Once a zone; a new cycle begins in the light.
 */
public final class DarkPath {

    /** Seconds of play the shadow takes to cover its zone, and to close on a shaman who walks into it. */
    private static final double SPREADS = 240, CLOSES = 3;

    /** What is written of it. */
    public static final Rgb COLOR = Rgb.of(196, 140, 235);

    private final AdventureMode mode;
    private final SaveData save = SaveData.get();
    /** The shadow around the shaman, 0 to 1. */
    private double around;

    DarkPath(AdventureMode mode) {
        this.mode = mode;
    }

    /** Nobody is left standing in that zone's village. */
    void nobodyLeft(int zone) {
        if (isDark(zone) || mode.nextCycleBegun()) {
            return;     // as the end of a won cycle shows, the save is that of the next one
        }
        save.darkSince[zone] = save.calendar;
        save.saveSoon();
        mode.banner("Nobody is left standing", "A shadow spreads over " + mode.info().names[zone] + ". " + told(), 7);
        System.out.println("[DARK] zone " + (zone + 1) + " (" + zones() + " so far)");
    }

    public boolean isDark(int zone) {
        return zone >= 0 && zone < save.darkSince.length && save.darkSince[zone] >= 0;
    }

    /** How many zones it covers. */
    public int zones() {
        return (int) Arrays.stream(save.darkSince).filter(since -> since >= 0).count();
    }

    /** How far the player walked it, in words. */
    public String told() {
        return "The dark path: " + zones() + " of " + mode.info().zones + " zones";
    }

    /** How dark that zone is by now, 0 to 1. */
    double darkness(int zone) {
        return isDark(zone) ? Math.max(0, Math.min(1, (save.calendar - save.darkSince[zone]) / SPREADS)) : 0;
    }

    void update(double dt) {
        Unit shaman = mode.w.player;
        if (shaman != null) {
            double there = darkness(mode.zoneAt(shaman.x, shaman.y));
            around += Math.max(-dt / CLOSES, Math.min(dt / CLOSES, there - around));
        }
    }

    /** The shadow around the shaman, 0 to 1. */
    public double around() {
        return around;
    }
}
