package com.example.app.handler;

import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;

/** The desktop's mouse moves, fed to the core's {@link Mouse} (5.2.2: the pointer's place is kept there). */
public class MouseMotionHandler implements MouseMotionListener {
    private final Mouse mouse;

    public MouseMotionHandler(Mouse mouse) {
        this.mouse = mouse;
    }

    /** Debug (autopilot): move the pointer. */
    public void injectPosition(int x, int y) {
        mouse.injectPosition(x, y);
    }

    public int getScreenX() {
        return mouse.getScreenX();
    }

    public int getScreenY() {
        return mouse.getScreenY();
    }

    public boolean isDragging() {
        return mouse.isDragging();
    }

    /** How the game picture is drawn on the canvas (fullscreen: scaled and centred), set by GameCanvas. */
    public static volatile double viewScale = 1, viewX, viewY;

    private void updatePosition(MouseEvent mouseEvent, boolean dragging){
        // Back to game coordinates (the picture may be scaled and letterboxed)
        mouse.moveTo((int) Math.round((mouseEvent.getX() - viewX) / viewScale), (int) Math.round((mouseEvent.getY() - viewY) / viewScale), dragging);
    }

    @Override
    public void mouseDragged(MouseEvent mouseEvent) {
        updatePosition(mouseEvent, true);
    }

    @Override
    public void mouseMoved(MouseEvent mouseEvent) {
        updatePosition(mouseEvent, false);
    }
}
