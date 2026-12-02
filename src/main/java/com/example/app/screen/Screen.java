package com.example.app.screen;

import java.awt.Graphics2D;

/** A full-screen state of the game (title, camp, playing...). */
public interface Screen {

    void update(double dt);

    void draw(Graphics2D g2);

    default void onEnter() {
    }
}
