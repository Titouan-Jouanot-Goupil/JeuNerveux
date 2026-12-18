package com.example.app.handler;

import com.example.app.core.Input;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mouse buttons. Clicks are latched by the platform's input thread and published at the start of a frame,
 * so a click is visible for exactly one frame and never lost. Was the desktop's MouseHandler and MouseMotionHandler
 * until 5.2.2 (the pointer's place, in view pixels): the platforms feed it; it is the core's {@link Input.Pointer}.
 */
public class Mouse implements Input.Pointer {
    /** Wheel notches turned since the last frame (negative: away from the user), for one frame. */
    public int wheel;
    private final AtomicInteger wheelAwt = new AtomicInteger();

    public boolean leftClickPressed, rightClickPressed; // True while the button is held down
    public boolean leftClickClicked, rightClickClicked; // True only one frame

    private volatile boolean leftDownAwt, rightDownAwt;
    private volatile boolean leftLatch, rightLatch;
    private int screenX, screenY;
    private boolean isDragging = false;

    /** Called once at the start of every frame by the game loop. */
    public void beginFrame() {
        leftClickClicked = leftLatch;
        rightClickClicked = rightLatch;
        leftLatch = false;
        rightLatch = false;
        leftClickPressed = leftDownAwt || leftClickClicked;
        rightClickPressed = rightDownAwt || rightClickClicked;
        wheel = wheelAwt.getAndSet(0);
    }

    /** Debug (autopilot): a left click published at the start of the next frame. */
    public void injectClick() {
        leftLatch = true;
    }

    /** Debug (autopilot): hold or release the left button. */
    public void injectHold(boolean down) {
        leftDownAwt = down;
    }

    /** Consume the current left click so that nothing else reacts to it this frame. */
    public void consumeLeftClick() {
        leftClickClicked = false;
    }

    /** A button went down (left or right). */
    public void press(boolean left) {
        if (left) {
            leftDownAwt = true;
            leftLatch = true;
        } else {
            rightDownAwt = true;
            rightLatch = true;
        }
    }

    /** A button went up. */
    public void release(boolean left) {
        if (left) {
            leftDownAwt = false;
        } else {
            rightDownAwt = false;
        }
    }

    /** The wheel turned by notches (towards the player: positive). */
    public void turnWheel(int notches) {
        wheelAwt.addAndGet(notches);
    }

    /** The pointer moved, in view pixels (a button held: dragging). */
    public void moveTo(int x, int y, boolean dragging) {
        isDragging = dragging;
        screenX = x;
        screenY = y;
    }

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

    // The core's pointer (5.2.1: the HUD's buttons)
    @Override
    public int x() {
        return screenX;
    }

    @Override
    public int y() {
        return screenY;
    }

    @Override
    public boolean clicked() {
        return leftClickClicked;
    }

    @Override
    public void consumeClick() {
        consumeLeftClick();
    }
}
