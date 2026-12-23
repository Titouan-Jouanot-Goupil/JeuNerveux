package com.example.app.handler;

import com.example.app.core.Input;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mouse: the pointer's place, in view pixels, its buttons and its wheel, fed by the platform. Clicks are latched by its input
 * thread and published at the start of a frame, so a click is visible for exactly one frame and never lost. It is the core's
 * {@link Input.Pointer}.
 */
public class Mouse implements Input.Pointer {
    /** Wheel notches turned since the last frame (negative: away from the user), for one frame. */
    public int wheel;
    private final AtomicInteger wheelAwt = new AtomicInteger();

    public boolean leftClickPressed, rightClickPressed; // True while the button is held down
    public boolean leftClickClicked, rightClickClicked; // True only one frame

    private volatile boolean leftDownLive, rightDownLive;
    private volatile boolean leftLatch, rightLatch;
    private int screenX, screenY;
    private boolean isDragging = false;

    /** Called at the start of every step; the clicks and the wheel wait for the step before a picture, like the keyboard's keys. */
    public void beginFrame(boolean drawn) {
        leftClickClicked = drawn && leftLatch;
        rightClickClicked = drawn && rightLatch;
        leftLatch &= !drawn;
        rightLatch &= !drawn;
        leftClickPressed = leftDownLive || leftClickClicked;
        rightClickPressed = rightDownLive || rightClickClicked;
        wheel = drawn ? wheelAwt.getAndSet(0) : 0;
    }

    /** Debug (autopilot): a left click published at the start of the next frame. */
    public void injectClick() {
        leftLatch = true;
    }

    /** Debug (autopilot): hold or release the left button. */
    public void injectHold(boolean down) {
        leftDownLive = down;
    }

    /** Consume the current left click so that nothing else reacts to it this frame. */
    public void consumeLeftClick() {
        leftClickClicked = false;
    }

    /** A button went down (left or right). */
    public void press(boolean left) {
        if (left) {
            leftDownLive = true;
            leftLatch = true;
        } else {
            rightDownLive = true;
            rightLatch = true;
        }
    }

    /** A button went up. */
    public void release(boolean left) {
        if (left) {
            leftDownLive = false;
        } else {
            rightDownLive = false;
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

    // The core's pointer (the HUD's buttons)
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
