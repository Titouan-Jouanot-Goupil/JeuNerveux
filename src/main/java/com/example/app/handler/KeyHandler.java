package com.example.app.handler;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;

/**
 * Keyboard state.
 * AWT events are latched and only published to the game at the start of each frame
 * ({@link #beginFrame()}), so a key tapped between two frames is never lost.
 */
public class KeyHandler implements KeyListener {

    // STATIC
    public final static int ERASE = 8;
    public final static int ESCAPE = 27;

    private static final int KEY_COUNT = 1024;

    // Written by the AWT thread
    private final boolean[] downAwt = new boolean[KEY_COUNT];
    private final boolean[] pressedLatch = new boolean[KEY_COUNT];
    private volatile int typedLatch = -1;

    // Read by the game thread (stable during a frame)
    private final boolean[] down = new boolean[KEY_COUNT];
    private final boolean[] pressed = new boolean[KEY_COUNT];
    private int typedThisFrame = -1;

    // Legacy fields kept for the map editor tools
    public boolean upPressed, leftPressed, downPressed, rightPressed;

    /** Called once at the start of every frame by the game loop. */
    public synchronized void beginFrame() {
        for (int i = 0; i < KEY_COUNT; i++) {
            down[i] = downAwt[i];
            pressed[i] = pressedLatch[i];
            pressedLatch[i] = false;
        }
        typedThisFrame = typedLatch;
        typedLatch = -1;

        upPressed = isDown(KeyEvent.VK_Z) || isDown(KeyEvent.VK_W) || isDown(KeyEvent.VK_UP);
        downPressed = isDown(KeyEvent.VK_S) || isDown(KeyEvent.VK_DOWN);
        leftPressed = isDown(KeyEvent.VK_Q) || isDown(KeyEvent.VK_A) || isDown(KeyEvent.VK_LEFT);
        rightPressed = isDown(KeyEvent.VK_D) || isDown(KeyEvent.VK_RIGHT);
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

    @Override
    public void keyTyped(KeyEvent keyEvent) {
        typedLatch = keyEvent.getKeyChar();
    }

    @Override
    public synchronized void keyPressed(KeyEvent keyEvent) {
        int code = keyEvent.getKeyCode();
        if (code >= 0 && code < KEY_COUNT) {
            if (!downAwt[code]) {
                pressedLatch[code] = true;
            }
            downAwt[code] = true;
        }
    }

    @Override
    public synchronized void keyReleased(KeyEvent keyEvent) {
        int code = keyEvent.getKeyCode();
        if (code >= 0 && code < KEY_COUNT) {
            downAwt[code] = false;
        }
    }
}
