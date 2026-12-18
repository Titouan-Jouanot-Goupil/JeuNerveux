package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.example.app.core.Action;
import com.example.app.core.Input;

/**
 * The player's controls on libGDX (5.2.0): the desktop's default keys (handler.Keybinds), read once a frame like the Swing
 * game's KeyHandler. Keys are physical places (W, A, S, D move on QWERTY, Z, Q, S, D on AZERTY: the same keys). The
 * player's own key mapping (keys.properties) and the Controls screen come with the menus.
 */
final class GdxInput extends Input {
    private static final Action[] ACTIONS = Action.values();
    private final boolean[] down = new boolean[ACTIONS.length], pressed = new boolean[ACTIONS.length];
    private final boolean[] injected = new boolean[ACTIONS.length];

    private static int[] keys(Action a) {
        return switch (a) {
            case UP -> new int[]{Keys.W, Keys.UP};
            case DOWN -> new int[]{Keys.S, Keys.DOWN};
            case LEFT -> new int[]{Keys.A, Keys.LEFT};
            case RIGHT -> new int[]{Keys.D, Keys.RIGHT};
            case DASH -> new int[]{Keys.SPACE};
            case RALLY -> new int[]{Keys.NUM_1, Keys.NUMPAD_1};
            case WAR_CRY -> new int[]{Keys.NUM_2, Keys.NUMPAD_2};
            case SPIRIT_BOLT -> new int[]{Keys.NUM_3, Keys.NUMPAD_3};
            case ITEM_1 -> new int[]{Keys.NUM_4, Keys.NUMPAD_4};
            case ITEM_2 -> new int[]{Keys.NUM_5, Keys.NUMPAD_5};
            case ITEM_3 -> new int[]{Keys.NUM_6, Keys.NUMPAD_6};
            case INTERACT -> new int[]{Keys.E, Keys.F};
            case TALK -> new int[]{Keys.T};
            case RIVALS -> new int[]{Keys.R};
            case LEADERBOARD -> new int[]{Keys.L};
            case HEROES -> new int[]{Keys.H};
            case CAMP -> new int[]{Keys.U};
            case BESTIARY -> new int[]{Keys.B};
            case MAP -> new int[]{Keys.M};
            case MAP_ZOOM_IN -> new int[]{Keys.PLUS, Keys.EQUALS, Keys.PAGE_UP};
            case MAP_ZOOM_OUT -> new int[]{Keys.MINUS, Keys.PAGE_DOWN};
            case PAUSE -> new int[]{Keys.P};
            case MUSIC -> new int[]{Keys.N};
            case FULLSCREEN -> new int[]{Keys.F11};
        };
    }

    private static final int[][] KEYS = new int[ACTIONS.length][];

    static {
        for (Action a : ACTIONS) {
            KEYS[a.ordinal()] = keys(a);
        }
    }

    /** Reads the keys: called once per fixed step, before the rules run. */
    void beginFrame() {
        for (Action a : ACTIONS) {
            int i = a.ordinal();
            boolean d = injected[i];
            for (int k : KEYS[i]) {
                d |= Gdx.input.isKeyPressed(k);
            }
            pressed[i] = d && !down[i];
            down[i] = d;
        }
        upPressed = down[Action.UP.ordinal()];
        downPressed = down[Action.DOWN.ordinal()];
        leftPressed = down[Action.LEFT.ordinal()];
        rightPressed = down[Action.RIGHT.ordinal()];
    }

    /** The bench holds or releases an action, like the Swing autopilot's injected keys. */
    void inject(Action a, boolean held) {
        injected[a.ordinal()] = held;
    }

    @Override
    public boolean isDown(Action a) {
        return down[a.ordinal()];
    }

    @Override
    public boolean isPressed(Action a) {
        return pressed[a.ordinal()];
    }

    @Override
    public boolean boostHeld() {
        return Gdx.input.isKeyPressed(Keys.C);
    }

    @Override
    public String name(Action a) {
        return Keys.toString(KEYS[a.ordinal()][0]);
    }
}
