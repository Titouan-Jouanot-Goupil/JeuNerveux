package com.example.app;

public class Main {
    public static void main(String[] args) {
        // 4.20.58 (the user's #15 "try to reach the more frames possible"): draw with the graphics card on Windows
        // (Direct3D). The JetBrains Java the game runs on draws in software by default, where a see-through fill over
        // the whole screen (the season's tint) costs 1.2 ms a frame, 0.05 ms on the card: 320 -> 520 frames a second
        // on the bench. Set before any window code loads; -Dsun.java2d.d3d=false on the command line keeps software.
        if (System.getProperty("sun.java2d.d3d") == null) {
            System.setProperty("sun.java2d.d3d", "true");
        }
        com.example.app.debug.LogCapture.install();
        com.example.app.debug.DevSeed.install();     // -Djn.seed (development, 4.20.58): replayable bench runs
        com.example.app.core.Pixels.png = new com.example.app.ui.AwtPng();   // the rules' PNG files (5.0.x)
        com.example.app.core.Keys.text = java.awt.event.KeyEvent::getKeyText;   // key names in the system's language, as before (5.2.2)
        System.out.println("Working dir: " + System.getProperty("user.dir"));
        System.out.println("Classpath: " + System.getProperty("java.class.path"));
        System.out.println("Java version: " + System.getProperty("java.version"));

        boolean assertionsEnabled = false;
        assert assertionsEnabled = true;
        System.out.println("Assertions enabled: " + assertionsEnabled);

        GameCanvas canvas = new GameCanvas();
        new GameWindow(canvas);
        canvas.startGameThread();
    }
}
