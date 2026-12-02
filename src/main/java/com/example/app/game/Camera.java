package com.example.app.game;

import com.example.app.GameCanvas;
import com.example.app.ITrackable;

/** Smoothly follows a point and clamps to the map borders. */
public class Camera implements ITrackable {

    private final GameCanvas gc;
    private double x, y;

    public Camera(GameCanvas gc) {
        this.gc = gc;
    }

    public void snapTo(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public void follow(double tx, double ty, double dt) {
        double k = 1 - Math.exp(-dt * 10);
        x += (tx - x) * k;
        y += (ty - y) * k;
    }

    @Override
    public double getWorldX() {
        return x;
    }

    @Override
    public double getWorldY() {
        return y;
    }

    @Override
    public int getCameraWorldX() {
        int worldW = gc.tileM.getWorldWidth();
        if (worldW <= gc.screenWidth) {
            return -(gc.screenWidth - worldW) / 2;
        }
        return (int) calcCameraWorldX(gc.screenWidth, worldW);
    }

    @Override
    public int getCameraWorldY() {
        int worldH = gc.tileM.getWorldHeight();
        if (worldH <= gc.screenHeight) {
            return -(gc.screenHeight - worldH) / 2;
        }
        return (int) calcCameraWorldY(gc.screenHeight, worldH);
    }
}
