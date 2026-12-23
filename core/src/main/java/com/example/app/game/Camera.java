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

    /** The left edge of the view in the world, to the fraction of a pixel. */
    double viewX() {
        int worldW = host.tileM.getWorldWidth();
        return worldW <= host.screenWidth ? -(host.screenWidth - worldW) / 2.0 : calcCameraWorldX(host.screenWidth, worldW);
    }

    /** Its top edge. */
    double viewY() {
        int worldH = host.tileM.getWorldHeight();
        return worldH <= host.screenHeight ? -(host.screenHeight - worldH) / 2.0 : calcCameraWorldY(host.screenHeight, worldH);
    }

    @Override
    public int getCameraWorldX() {
        return (int) viewX();
    }

    @Override
    public int getCameraWorldY() {
        return (int) viewY();
    }
}
