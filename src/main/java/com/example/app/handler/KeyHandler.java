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
    }

    @Override
    public void keyReleased(KeyEvent keyEvent) {
        release(keyEvent.getKeyCode());
    }
}
