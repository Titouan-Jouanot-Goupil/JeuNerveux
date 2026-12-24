package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.game.World;
import com.example.app.music.Track;

/** A full-screen state of the game (title, camp, playing...). */
public interface Screen {

    void update(double dt);

    void draw(Gfx g);

    default void onEnter() {
    }

    /** The music that goes with it. */
    default Track music() {
        return Track.MENU;
    }

    /** The world it shows, or null (a platform frees that world's pictures once no screen shows it). */
    default World world() {
        return null;
    }
}
