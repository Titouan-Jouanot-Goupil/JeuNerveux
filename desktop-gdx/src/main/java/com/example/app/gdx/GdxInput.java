package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Buttons;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.InputAdapter;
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

    // The mouse (5.2.1): in view pixels, its click (pressed this step) until taken, its wheel
    private int mx = Integer.MIN_VALUE, my = Integer.MIN_VALUE;
    private boolean clicked, leftDown;
    private float wheelSum;
    // The bench's mouse (GdxBench, like the Swing autopilot's): a position, a click for the next step, a held button
    private boolean benchMouse, benchClick, benchHold, realDown;
    private int benchX, benchY;
    /** Wheel notches turned since the last step, down (towards the player) positive like Swing's. */
    int wheel;

    /** Takes the wheel's turns (GdxGame sets it as the input processor). */
    final InputAdapter processor = new InputAdapter() {
        @Override
        public boolean scrolled(float amountX, float amountY) {
            wheelSum += amountY;
            return true;
        }
    };

    GdxInput() {
        pointer = new Pointer() {
            @Override
            public int x() {
                return mx;
            }

            @Override
            public int y() {
                return my;
            }

            @Override
            public boolean clicked() {
                return clicked;
            }

            @Override
            public void consumeClick() {
                clicked = false;
            }
        };
    }

    /** The left button is held (dragging the world map). */
    boolean leftHeld() {
        return leftDown;
    }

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
        // The mouse, in the view's pixels (the window may be shown at another size)
        mx = Gdx.input.getX() * GdxGame.WIDTH / Math.max(1, Gdx.graphics.getWidth());
        my = Gdx.input.getY() * GdxGame.HEIGHT / Math.max(1, Gdx.graphics.getHeight());
        if (benchMouse) {
            mx = benchX;
            my = benchY;
        }
        // Like Swing's MouseHandler: a click is a press since the last step; held while down or clicked
        boolean d = Gdx.input.isButtonPressed(Buttons.LEFT);
        clicked = d && !realDown || benchClick;
        realDown = d;
        benchClick = false;
        leftDown = d || benchHold || clicked;
        wheel = (int) wheelSum;
        wheelSum -= wheel;
    }

    /** The bench's pointer: at (x, y) from now on. */
    void injectPosition(int x, int y) {
        benchMouse = true;
        benchX = x;
        benchY = y;
    }

    /** The bench's left click, taken at the next step. */
    void injectClick() {
        benchClick = true;
    }

    /** The bench holds or releases the left button. */
    void injectHold(boolean down) {
        benchHold = down;
    }

    /** The action of a key named as in the Swing autopilot's scripts (KeyEvent's VK_ names: M, EQUALS, R...), or null. */
    static Action actionOfKey(String name) {
        int code;
        try {
            code = Keys.class.getField(name.toUpperCase()).getInt(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
        for (Action a : ACTIONS) {
            for (int k : KEYS[a.ordinal()]) {
                if (k == code) {
                    return a;
                }
            }
        }
        return null;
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
