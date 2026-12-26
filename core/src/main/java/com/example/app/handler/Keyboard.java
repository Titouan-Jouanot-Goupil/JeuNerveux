package com.example.app.handler;

import com.example.app.core.Action;
import com.example.app.core.Input;
import com.example.app.core.Keys;

import java.util.Arrays;

/**
 * Keyboard state. The platform's key events are latched ({@link #press}, {@link #release}, {@link #typed}) and only published
 * to the game at the start of each step ({@link #beginFrame}), so a key tapped between two pictures is never lost. Key codes
 * are core.Keys' (Java's).
 */
public class Keyboard extends Input {

    // STATIC
    public final static int ERASE = 8;
    public final static int ESCAPE = 27;

    private static final int KEY_COUNT = 1024;

    // Written by the platform's input thread (AWT's on the desktop)
    private final boolean[] downAwt = new boolean[KEY_COUNT];
    private final boolean[] pressedLatch = new boolean[KEY_COUNT];
    private volatile int typedLatch = -1;
    private double stickX, stickY;

    // Read by the game thread (stable during a frame)
    private final boolean[] down = new boolean[KEY_COUNT];
    private final boolean[] pressed = new boolean[KEY_COUNT];
    private int typedThisFrame = -1;
    private int firstPressed = -1;

    /** Set while the Controls screen waits for a key: actions do not fire. */
    public boolean capturing;

    /**
     * Called at the start of every step. When a slow computer takes several steps for one picture, only the last one (`drawn`) is given
     * the keys that went down and the letter typed: the rules see them once, and so do the menus, which answer while they are drawn.
     */
    public synchronized void beginFrame(boolean drawn) {
        firstPressed = -1;
        for (int i = 0; i < KEY_COUNT; i++) {
            down[i] = downAwt[i];
            pressed[i] = drawn && pressedLatch[i];
            pressedLatch[i] &= !drawn;
            if (pressed[i] && firstPressed < 0) {
                firstPressed = i;
            }
        }
        typedThisFrame = drawn ? typedLatch : -1;
        typedLatch = drawn ? -1 : typedLatch;

        upPressed = isDown(Action.UP);
        downPressed = isDown(Action.DOWN);
        leftPressed = isDown(Action.LEFT);
        rightPressed = isDown(Action.RIGHT);
        leanX = stickX;
        leanY = stickY;
    }

    /** The keys that went down count for one step only: several steps in this frame (debug game speed). */
    public void clearPressed() {
        Arrays.fill(pressed, false);
    }

    /** True while one of the keys of the action is held. */
    @Override
    public boolean isDown(Action a) {
        return Keybinds.anyDown(this, a);
    }

    /** True only during the frame where one of the keys of the action went down. */
    @Override
    public boolean isPressed(Action a) {
        return Keybinds.anyPressed(this, a);
    }

    /** The debug fast move: C held. */
    @Override
    public boolean boostHeld() {
        return isDown(Keys.VK_C);
    }

    /** First key of an action, "T", or its button. */
    @Override
    public String name(Action a) {
        return touch ? a.button : Keybinds.first(a);
    }

    /** Pause / back: Escape (always) or the keys of the Pause action. */
    public boolean backPressed() {
        return !capturing && (isPressed(Keys.VK_ESCAPE) || isPressed(Action.PAUSE));
    }

    /** Code of a key that went down this frame (the Controls screen waits for one), or -1. */
    public int firstPressed() {
        return firstPressed;
    }

    /** True while the key is held. */
    public boolean isDown(int keyCode) {
        return keyCode >= 0 && keyCode < KEY_COUNT && down[keyCode];
    }

    /** True only during the frame where the key went down. */
    public boolean isPressed(int keyCode) {
        return keyCode >= 0 && keyCode < KEY_COUNT && pressed[keyCode];
    }

    /** Return the character typed this frame, or -1. */
    public int getLastKeyCode() {
        return typedThisFrame;
    }

    /** Simulate a key change (used by the debug autopilot). */
    public synchronized void inject(int code, boolean isDown) {
        if (code >= 0 && code < KEY_COUNT) {
            if (isDown && !downAwt[code]) {
                pressedLatch[code] = true;
            }
            downAwt[code] = isDown;
        }
    }

    /** A character was typed (the platform's typed key: letters, Backspace 8, Enter, Escape 27). */
    public void typed(int ch) {
        typedLatch = ch;
    }

    /** A key went down. */
    public synchronized void press(int code) {
        if (code >= 0 && code < KEY_COUNT) {
            if (!downAwt[code]) {
                pressedLatch[code] = true;
            }
            downAwt[code] = true;
        }
    }

    /** The stick of a touch screen leans that way from now on; 0, 0: it is let go. */
    public synchronized void lean(double x, double y) {
        stickX = x;
        stickY = y;
    }

    /** A key pressed and let go at once: seen by the next step. */
    public void tap(int code) {
        press(code);
        release(code);
    }

    /** A key went up. */
    public synchronized void release(int code) {
        if (code >= 0 && code < KEY_COUNT) {
            downAwt[code] = false;
        }
    }
}
