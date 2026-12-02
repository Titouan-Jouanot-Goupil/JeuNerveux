package com.example.app.handler;

import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

/**
 * Mouse buttons. Clicks are latched by the AWT thread and published at the start of a frame,
 * so a click is visible for exactly one frame and never lost.
 */
public class MouseHandler implements MouseListener {
    public boolean leftClickPressed, rightClickPressed; // True while the button is held down
    public boolean leftClickClicked, rightClickClicked; // True only one frame

    private static final int BUTTON_LEFT = 1;
    private static final int BUTTON_RIGHT = 3;

    private volatile boolean leftDownAwt, rightDownAwt;
    private volatile boolean leftLatch, rightLatch;

    /** Called once at the start of every frame by the game loop. */
    public void beginFrame() {
        leftClickClicked = leftLatch;
        rightClickClicked = rightLatch;
        leftLatch = false;
        rightLatch = false;
        leftClickPressed = leftDownAwt || leftClickClicked;
        rightClickPressed = rightDownAwt || rightClickClicked;
    }

    /** Debug (autopilot): a left click published at the start of the next frame. */
    public void injectClick() {
        leftLatch = true;
    }

    /** Consume the current left click so that nothing else reacts to it this frame. */
    public void consumeLeftClick() {
        leftClickClicked = false;
    }

    @Override
    public void mouseClicked(MouseEvent mouseEvent) {
    }

    @Override
    public void mousePressed(MouseEvent mouseEvent) {
        int button = mouseEvent.getButton();
        if (button == BUTTON_LEFT) {
            leftDownAwt = true;
            leftLatch = true;
        }
        if (button == BUTTON_RIGHT) {
            rightDownAwt = true;
            rightLatch = true;
        }
    }

    @Override
    public void mouseReleased(MouseEvent mouseEvent) {
        int button = mouseEvent.getButton();
        if (button == BUTTON_LEFT) {
            leftDownAwt = false;
        }
        if (button == BUTTON_RIGHT) {
            rightDownAwt = false;
        }
    }

    @Override
    public void mouseEntered(MouseEvent mouseEvent) {
    }

    @Override
    public void mouseExited(MouseEvent mouseEvent) {
    }
}
