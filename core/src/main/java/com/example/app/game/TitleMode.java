package com.example.app.game;

/** Background of the title screen: a small meadow with wandering mice, the camera drifts slowly. */
public class TitleMode extends GameMode {

    /** The title screen's classic map. */
    public static final String MAP = "TitleScenery";

    private double camT;

    @Override
    public void start() {
        w.host.tileM.loadMap(MAP);
        for (int i = 0; i < 4; i++) {
            if (w.randomSpotIn(1, 1, w.host.tileM.getMaxWorldCol() - 2, w.host.tileM.getMaxWorldRow() - 2, 0, w.tmp)) {
                AnimalType type = i % 2 == 0 ? AnimalType.MOUSE : AnimalType.RABBIT;
                w.spawnPack(type, w.tmp[0], w.tmp[1], 2 + (int) (Math.random() * 2), 6);
            }
        }
        w.camera.snapTo(w.host.tileM.getWorldWidth() / 2.0, w.host.tileM.getWorldHeight() / 2.0);
    }

    @Override
    public void update(double dt) {
        camT += dt * 0.15;
        double cx = w.host.tileM.getWorldWidth() / 2.0 + Math.cos(camT) * w.ts * 3;
        double cy = w.host.tileM.getWorldHeight() / 2.0 + Math.sin(camT * 0.7) * w.ts * 2;
        w.camera.snapTo(cx, cy);
    }

    @Override
    public boolean hasDayNight() {
        return false;
    }

    @Override
    public GameMode freshCopy() {
        return new TitleMode();
    }

    @Override
    public String name() {
        return "Title";
    }
}
