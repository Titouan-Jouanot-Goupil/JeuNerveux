package com.example.app.handler;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;

/** The desktop's keyboard: AWT's key events fed to the core's {@link Keyboard} (5.2.2; the state itself is core). */
public class KeyHandler extends Keyboard implements KeyListener {

    @Override
    public void keyTyped(KeyEvent keyEvent) {
        typed(keyEvent.getKeyChar());
    }

    @Override
    public void keyPressed(KeyEvent keyEvent) {
        press(keyEvent.getKeyCode());
        keepFromWindows(keyEvent);
    }

    @Override
    public void keyReleased(KeyEvent keyEvent) {
        release(keyEvent.getKeyCode());
        keepFromWindows(keyEvent);
    }

    /**
     * F10, the debug overlays' key, is also Windows' menu key: handed to Windows, it puts the window in menu mode and the next key
     * press only takes it out (5.2.7, the user, #45: "it sort of locks our keys and we have to double tap the next key"). AWT gives
     * Windows a key only when the game did not consume it. The libGDX build never had it (GLFW turns the menu key off).
     */
    private static void keepFromWindows(KeyEvent keyEvent) {
        if (keyEvent.getKeyCode() == KeyEvent.VK_F10) {
            keyEvent.consume();
        }
    }
}
