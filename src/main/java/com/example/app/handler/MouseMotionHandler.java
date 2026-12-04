package com.example.app.handler;

import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;

public class MouseMotionHandler implements MouseMotionListener {
    int screenX, screenY;
    boolean isDragging = false;

    /** Debug (autopilot): move the pointer. */
    public void injectPosition(int x, int y) {
        screenX = x;
        screenY = y;
    }

    public int getScreenX() {
        return screenX;
    }

    public int getScreenY() {
        return screenY;
    }

    public boolean isDragging() {
        return isDragging;
    }

    /** How the game picture is drawn on the canvas (fullscreen: scaled and centred), set by GameCanvas. */
    public static volatile double viewScale = 1, viewX, viewY;

    private void updatePosition(MouseEvent mouseEvent){
        // Back to game coordinates (the picture may be scaled and letterboxed)
        screenX = (int) Math.round((mouseEvent.getX() - viewX) / viewScale);
        screenY = (int) Math.round((mouseEvent.getY() - viewY) / viewScale);
    }

    @Override
    public void mouseDragged(MouseEvent mouseEvent) {
        isDragging = true;
        updatePosition(mouseEvent);
    }

    @Override
    public void mouseMoved(MouseEvent mouseEvent) {
        isDragging = false;
        updatePosition(mouseEvent);
    }
}
