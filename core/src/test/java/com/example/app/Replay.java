package com.example.app;

import com.example.app.core.Pixels;
import com.example.app.debug.DevSeed;

/**
 * One seeded game without a window (-Djn.seed, -Djn.autopilot...): the same checksums of the world ("[SIM]") as the real
 * game with the same options, as fast as the rules go. Run by {@link ReplayTest}, or by hand to compare two versions.
 */
public final class Replay {

    private Replay() {
    }

    public static void main(String[] args) {
        DevSeed.install();
        Pixels.png = new TestPng();
        HeadlessApp app = new HeadlessApp();
        app.start();
        while (!app.over()) {
            app.keyH.beginFrame();
            app.mouseH.beginFrame();
            app.update();
        }
        System.exit(0);       // the world's background loader is still there
    }
}
