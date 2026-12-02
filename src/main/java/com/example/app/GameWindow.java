package com.example.app;

import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class GameWindow extends JFrame {

    public GameWindow(GameCanvas canvas) {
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

        add(canvas);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }
}
