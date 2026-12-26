package com.example.app.gdx;

import com.example.app.core.Gfx;
import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;
import com.example.app.screen.App;

/** The player's controls on libGDX: the core's keyboard and mouse, that a platform feeds from its keys and mouse or from fingers. */
abstract class GdxInput extends Keyboard {
    final Mouse mouse = new Mouse();
    /** Where the game's picture lies in the window. */
    final GdxView view;

    GdxInput(GdxView view) {
        this.view = view;
        pointer = mouse;
    }

    /** Takes the platform's events: called once the window and the game exist. */
    abstract void listen(App app);

    /** What lies over the window beside the game's picture, drawn in the picture's pixels: a touch screen's buttons. */
    void drawBeside(Gfx g) {
    }

    /** The player leaves the game for a while: nothing is held any more. */
    void letGo() {
    }

    /** The game has stopped on an error: a touch screen has no window to close, a tap does it. */
    void closeOnTap() {
    }

    /** Called once at the start of every step; `drawn`: the picture is drawn after it. */
    void beginStep(boolean drawn) {
        beginFrame(drawn);
        mouse.beginFrame(drawn);
    }

    /** The window closes. */
    void dispose() {
    }
}
