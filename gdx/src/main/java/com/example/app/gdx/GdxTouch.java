package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.screen.App;
import com.example.app.screen.TouchControls;

/** The player's controls on a touch screen: the fingers, given to the game's own buttons and stick, and Android's Back. */
final class GdxTouch extends GdxInput {
    /** The room each side needs for the stick or for two columns of buttons, in the picture's pixels. */
    private static final int BESIDE = 190;

    /** Fingers that were playing when an error stopped the game do not close it: only a tap after this long (nanoseconds). */
    private static final long READ_FIRST = 1_500_000_000L;

    private TouchControls controls;

    GdxTouch() {
        super(new GdxView(BESIDE));
        touch = true;
    }

    @Override
    void listen(App app) {
        controls = new TouchControls(app, view.lens);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int x, int y, int finger, int button) {
                int[] at = glass().at(x, y);
                controls.down(finger, at[0], at[1]);
                return true;
            }

            @Override
            public boolean touchDragged(int x, int y, int finger) {
                int[] at = glass().at(x, y);
                controls.move(finger, at[0], at[1]);
                return true;
            }

            @Override
            public boolean touchUp(int x, int y, int finger, int button) {
                controls.up(finger);
                return true;
            }

            /** Android took the finger for a gesture of its own: nothing was tapped. */
            @Override
            public boolean touchCancelled(int x, int y, int finger, int button) {
                controls.letGo();
                return true;
            }

            /** Android 13 and later only tell that Back went down, never that it went up. */
            @Override
            public boolean keyDown(int key) {
                if (key == Input.Keys.BACK) {
                    tap(Keys.VK_ESCAPE);
                }
                return key == Input.Keys.BACK;
            }
        });
    }

    /** The whole screen in the picture's pixels, as when nothing is enlarged. */
    private GdxView.Place glass() {
        return view.unzoomed(Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
    }

    @Override
    void beginStep(boolean drawn) {
        GdxView.Place glass = glass();
        // Not under a hole in the screen for its camera
        controls.room(glass.at(Gdx.graphics.getSafeInsetLeft(), 0)[0],
                glass.at(Gdx.graphics.getWidth() - Gdx.graphics.getSafeInsetRight(), 0)[0]);
        controls.refresh();
        super.beginStep(drawn);
    }

    @Override
    void drawBeside(Gfx g) {
        controls.draw(g);
    }

    @Override
    void letGo() {
        controls.letGo();
    }

    @Override
    void closeOnTap() {
        long from = System.nanoTime() + READ_FIRST;
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int x, int y, int finger, int button) {
                if (System.nanoTime() - from > 0) {
                    Gdx.app.exit();
                }
                return true;
            }
        });
    }
}
