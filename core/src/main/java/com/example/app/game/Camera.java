package com.example.app.game;

import com.example.app.core.Host;
import com.example.app.ITrackable;

/** Smoothly follows a point and clamps to the map borders. */
public class Camera implements ITrackable {

    private final Host host;
    private double x, y;

    public Camera(Host host) {
        this.host = host;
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
        int worldW = host.tileM.getWorldWidth();
        if (worldW <= host.screenWidth) {
            return -(host.screenWidth - worldW) / 2;
        }
        return (int) calcCameraWorldX(host.screenWidth, worldW);
    }

    @Override
    public int getCameraWorldY() {
        int worldH = host.tileM.getWorldHeight();
        if (worldH <= host.screenHeight) {
            return -(host.screenHeight - worldH) / 2;
        }
        return (int) calcCameraWorldY(host.screenHeight, worldH);
    }
}
