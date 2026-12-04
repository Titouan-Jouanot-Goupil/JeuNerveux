package com.example.app;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class GameWindow extends JFrame {

    private final GameCanvas canvas;
    private final Dimension windowed;

    public GameWindow(GameCanvas canvas) {
        this.canvas = canvas;
        this.windowed = canvas.getPreferredSize();
        setTitle("JeuNerveux");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        // Keep the run in progress (adventure: saved to continue later) before the window exits
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                canvas.requestClose();
            }
        });
        getContentPane().setBackground(Color.BLACK);
        add(canvas);
        pack();
        setLocationRelativeTo(null);
        canvas.setFullscreenToggle(this::toggleFullscreen);
        if (Boolean.getBoolean("jn.fullscreen")) {
            setFullscreen(true);
        }
        setVisible(true);
    }

    /** F11 (Controls): fullscreen on the window's screen (the game picture is scaled to fit), or back to the window. */
    public void toggleFullscreen() {
        setFullscreen(!isUndecorated());
        setVisible(true);
        canvas.requestFocus();
        canvas.markStrategyDirty();
    }

    private void setFullscreen(boolean full) {
        if (isDisplayable()) {
            dispose();
        }
        setUndecorated(full);
        if (full) {
            Rectangle b = getGraphicsConfiguration().getBounds();
            canvas.setPreferredSize(b.getSize());
            pack();
            setBounds(b);
            System.out.println("[WINDOW] fullscreen " + b.width + "x" + b.height);
        } else {
            canvas.setPreferredSize(windowed);
            pack();
            System.out.println("[WINDOW] windowed " + windowed.width + "x" + windowed.height);
            setLocationRelativeTo(null);
        }
    }
}
