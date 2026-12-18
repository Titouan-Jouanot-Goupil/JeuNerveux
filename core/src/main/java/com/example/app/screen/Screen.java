package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.game.World;

/** A full-screen state of the game (title, camp, playing...). */
public interface Screen {

    void update(double dt);

    void draw(Gfx g);

    default void onEnter() {
    }

    /** The world it shows, or null (5.2.3: a platform frees that world's pictures once no screen shows it). */
    default World world() {
        return null;
    }
}
