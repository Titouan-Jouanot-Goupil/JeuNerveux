package com.example.app.handler;

import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;

/** The desktop's mouse buttons and wheel: AWT's events fed to the core's {@link Mouse} (5.2.2; the state is core). */
public class MouseHandler extends Mouse implements MouseListener, MouseWheelListener {
    private static final int BUTTON_LEFT = 1;
    private static final int BUTTON_RIGHT = 3;

    @Override
    public void mouseClicked(MouseEvent mouseEvent) {
    }

    @Override
    public void mousePressed(MouseEvent mouseEvent) {
        int button = mouseEvent.getButton();
        if (button == BUTTON_LEFT) {
            press(true);
        }
        if (button == BUTTON_RIGHT) {
            press(false);
        }
    }

    @Override
    public void mouseReleased(MouseEvent mouseEvent) {
        int button = mouseEvent.getButton();
        if (button == BUTTON_LEFT) {
            release(true);
        }
        if (button == BUTTON_RIGHT) {
            release(false);
        }
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        turnWheel(e.getWheelRotation());
    }

    @Override
    public void mouseEntered(MouseEvent mouseEvent) {
    }

    @Override
    public void mouseExited(MouseEvent mouseEvent) {
    }
}
