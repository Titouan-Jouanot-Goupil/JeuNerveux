package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Buttons;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.example.app.core.Keys;
import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWKeyCallback;

import java.util.Map;

import static java.util.Map.entry;

/**
 * The player's controls on libGDX (5.2.2): the core's keyboard and mouse, as the Swing game's, fed from GLFW's events.
 * Keys get Java's key codes (core.Keys), so the player's key mapping (keys.properties) and the Controls screen are the
 * same on both builds: letters, digits and signs as the keyboard's layout writes them (the key that writes M is M on
 * AZERTY too, as AWT gives it), the other keys by their place (arrows, F keys, the number row, the numeric pad). The
 * mouse is in the view's pixels.
 */
final class GdxInput extends Keyboard {
    final Mouse mouse = new Mouse();
    /** The Java key code each GLFW key went down as, so it goes up as the same one. */
    private final int[] downAs = new int[GLFW.GLFW_KEY_LAST + 1];
    private long window;
    private GLFWKeyCallback keyCallback, libgdxCallback;
    private float wheelSum;

    /** Typed letters, the mouse's buttons, moves and wheel (GdxGame sets it as the input processor). */
    final InputAdapter processor = new InputAdapter() {
        @Override
        public boolean keyTyped(char c) {
            if (c >= 32 && c != 127) {
                typed(c);       // the control characters come from the keys themselves (onKey)
            }
            return true;
        }

        @Override
        public boolean touchDown(int x, int y, int pointer, int button) {
            move(x, y, true);
            if (button == Buttons.LEFT || button == Buttons.RIGHT) {
                mouse.press(button == Buttons.LEFT);
            }
            return true;
        }

        @Override
        public boolean touchUp(int x, int y, int pointer, int button) {
            move(x, y, false);
            if (button == Buttons.LEFT || button == Buttons.RIGHT) {
                mouse.release(button == Buttons.LEFT);
            }
            return true;
        }

        @Override
        public boolean touchDragged(int x, int y, int pointer) {
            move(x, y, true);
            return true;
        }

        @Override
        public boolean mouseMoved(int x, int y) {
            move(x, y, false);
            return true;
        }

        @Override
        public boolean scrolled(float amountX, float amountY) {
            wheelSum += amountY;            // towards the player positive, like AWT's wheel rotation
            int notches = (int) wheelSum;
            if (notches != 0) {
                wheelSum -= notches;
                mouse.turnWheel(notches);
            }
            return true;
        }
    };

    GdxInput() {
        pointer = mouse;
    }

    /** Takes the window's key events (a GLFW callback that calls libGDX's own first): called once the window exists. */
    void listen() {
        window = ((Lwjgl3Graphics) Gdx.graphics).getWindow().getWindowHandle();
        keyCallback = GLFWKeyCallback.create((win, key, scancode, action, mods) -> {
            if (libgdxCallback != null) {
                libgdxCallback.invoke(win, key, scancode, action, mods);
            }
            onKey(key, scancode, action);
        });
        libgdxCallback = GLFW.glfwSetKeyCallback(window, keyCallback);
    }

    private void onKey(int key, int scancode, int action) {
        if (key < 0 || key > GLFW.GLFW_KEY_LAST) {
            return;
        }
        if (action == GLFW.GLFW_RELEASE) {
            if (downAs[key] != 0) {
                release(downAs[key]);
                downAs[key] = 0;
            }
            return;
        }
        int code = downAs[key] != 0 ? downAs[key] : javaCode(key, scancode);
        if (code != 0) {
            downAs[key] = code;
            press(code);
        }
        // The control characters AWT types with these keys (the debug panel's search and the editor's boxes read them)
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> typed(27);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> typed('\n');
            case GLFW.GLFW_KEY_BACKSPACE -> typed(8);
            case GLFW.GLFW_KEY_DELETE -> typed(127);
            case GLFW.GLFW_KEY_TAB -> typed('\t');
            default -> {
            }
        }
    }

    /** Java's key code of a GLFW key: the layout's letter, digit or sign when it writes one, else the key's place. */
    static int javaCode(int key, int scancode) {
        // The number row and the numeric pad keep their place: AWT gives 1 for the key that writes & on AZERTY,
        // Num + for the pad's +
        boolean byPlace = key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9
                || key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_EQUAL;
        if (!byPlace) {
            String name = GLFW.glfwGetKeyName(key, scancode);
            int byName = name != null && name.length() == 1 ? ofChar(Character.toLowerCase(name.charAt(0))) : 0;
            if (byName != 0) {
                return byName;
            }
        }
        return ofPlace(key);
    }

    private static final Map<Character, Integer> SIGNS = Map.ofEntries(
            entry(',', Keys.VK_COMMA), entry('-', Keys.VK_MINUS), entry('.', Keys.VK_PERIOD), entry('/', Keys.VK_SLASH),
            entry(';', Keys.VK_SEMICOLON), entry('=', Keys.VK_EQUALS), entry('[', Keys.VK_OPEN_BRACKET), entry('\\', Keys.VK_BACK_SLASH),
            entry(']', Keys.VK_CLOSE_BRACKET), entry('`', Keys.VK_BACK_QUOTE), entry('\'', Keys.VK_QUOTE), entry(':', Keys.VK_COLON),
            entry('!', Keys.VK_EXCLAMATION_MARK), entry('(', Keys.VK_LEFT_PARENTHESIS), entry(')', Keys.VK_RIGHT_PARENTHESIS), entry('$', Keys.VK_DOLLAR),
            entry('*', Keys.VK_ASTERISK), entry('<', Keys.VK_LESS), entry('>', Keys.VK_GREATER), entry('&', Keys.VK_AMPERSAND),
            entry('"', Keys.VK_QUOTEDBL), entry('#', Keys.VK_NUMBER_SIGN), entry('+', Keys.VK_PLUS), entry('_', Keys.VK_UNDERSCORE),
            entry('^', Keys.VK_CIRCUMFLEX), entry('@', Keys.VK_AT), entry('{', Keys.VK_BRACELEFT), entry('}', Keys.VK_BRACERIGHT));
    private static final Map<Integer, Integer> PLACES = Map.ofEntries(
            entry(GLFW.GLFW_KEY_SPACE, Keys.VK_SPACE), entry(GLFW.GLFW_KEY_APOSTROPHE, Keys.VK_QUOTE),
            entry(GLFW.GLFW_KEY_COMMA, Keys.VK_COMMA), entry(GLFW.GLFW_KEY_MINUS, Keys.VK_MINUS),
            entry(GLFW.GLFW_KEY_PERIOD, Keys.VK_PERIOD), entry(GLFW.GLFW_KEY_SLASH, Keys.VK_SLASH),
            entry(GLFW.GLFW_KEY_SEMICOLON, Keys.VK_SEMICOLON), entry(GLFW.GLFW_KEY_EQUAL, Keys.VK_EQUALS),
            entry(GLFW.GLFW_KEY_KP_EQUAL, Keys.VK_EQUALS), entry(GLFW.GLFW_KEY_LEFT_BRACKET, Keys.VK_OPEN_BRACKET),
            entry(GLFW.GLFW_KEY_BACKSLASH, Keys.VK_BACK_SLASH), entry(GLFW.GLFW_KEY_RIGHT_BRACKET, Keys.VK_CLOSE_BRACKET),
            entry(GLFW.GLFW_KEY_GRAVE_ACCENT, Keys.VK_BACK_QUOTE), entry(GLFW.GLFW_KEY_WORLD_1, Keys.VK_LESS),
            entry(GLFW.GLFW_KEY_ESCAPE, Keys.VK_ESCAPE), entry(GLFW.GLFW_KEY_ENTER, Keys.VK_ENTER),
            entry(GLFW.GLFW_KEY_KP_ENTER, Keys.VK_ENTER), entry(GLFW.GLFW_KEY_TAB, Keys.VK_TAB),
            entry(GLFW.GLFW_KEY_BACKSPACE, Keys.VK_BACK_SPACE), entry(GLFW.GLFW_KEY_INSERT, Keys.VK_INSERT),
            entry(GLFW.GLFW_KEY_DELETE, Keys.VK_DELETE), entry(GLFW.GLFW_KEY_RIGHT, Keys.VK_RIGHT),
            entry(GLFW.GLFW_KEY_LEFT, Keys.VK_LEFT), entry(GLFW.GLFW_KEY_DOWN, Keys.VK_DOWN),
            entry(GLFW.GLFW_KEY_UP, Keys.VK_UP), entry(GLFW.GLFW_KEY_PAGE_UP, Keys.VK_PAGE_UP),
            entry(GLFW.GLFW_KEY_PAGE_DOWN, Keys.VK_PAGE_DOWN), entry(GLFW.GLFW_KEY_HOME, Keys.VK_HOME),
            entry(GLFW.GLFW_KEY_END, Keys.VK_END), entry(GLFW.GLFW_KEY_CAPS_LOCK, Keys.VK_CAPS_LOCK),
            entry(GLFW.GLFW_KEY_SCROLL_LOCK, Keys.VK_SCROLL_LOCK), entry(GLFW.GLFW_KEY_NUM_LOCK, Keys.VK_NUM_LOCK),
            entry(GLFW.GLFW_KEY_PRINT_SCREEN, Keys.VK_PRINTSCREEN), entry(GLFW.GLFW_KEY_PAUSE, Keys.VK_PAUSE),
            entry(GLFW.GLFW_KEY_KP_DECIMAL, Keys.VK_DECIMAL), entry(GLFW.GLFW_KEY_KP_DIVIDE, Keys.VK_DIVIDE),
            entry(GLFW.GLFW_KEY_KP_MULTIPLY, Keys.VK_MULTIPLY), entry(GLFW.GLFW_KEY_KP_SUBTRACT, Keys.VK_SUBTRACT),
            entry(GLFW.GLFW_KEY_KP_ADD, Keys.VK_ADD), entry(GLFW.GLFW_KEY_LEFT_SHIFT, Keys.VK_SHIFT),
            entry(GLFW.GLFW_KEY_RIGHT_SHIFT, Keys.VK_SHIFT), entry(GLFW.GLFW_KEY_LEFT_CONTROL, Keys.VK_CONTROL),
            entry(GLFW.GLFW_KEY_RIGHT_CONTROL, Keys.VK_CONTROL), entry(GLFW.GLFW_KEY_LEFT_ALT, Keys.VK_ALT),
            entry(GLFW.GLFW_KEY_RIGHT_ALT, Keys.VK_ALT), entry(GLFW.GLFW_KEY_LEFT_SUPER, Keys.VK_WINDOWS),
            entry(GLFW.GLFW_KEY_RIGHT_SUPER, Keys.VK_WINDOWS), entry(GLFW.GLFW_KEY_MENU, Keys.VK_CONTEXT_MENU));

    /** Java's key code of a key that writes this character (AWT's, which names letters and signs as the layout does). */
    static int ofChar(char c) {
        if (c >= 'a' && c <= 'z') {
            return Keys.VK_A + (c - 'a');
        }
        if (c >= '0' && c <= '9') {
            return Keys.VK_0 + (c - '0');
        }
        return SIGNS.getOrDefault(c, 0);
    }

    /** Java's key code of a key by its place (the US layout's names, GLFW's), 0 for a key the game cannot use. */
    static int ofPlace(int key) {
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z || key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            return key;     // the same numbers
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F12) {
            return Keys.VK_F1 + (key - GLFW.GLFW_KEY_F1);
        }
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
            return Keys.VK_NUMPAD0 + (key - GLFW.GLFW_KEY_KP_0);
        }
        return PLACES.getOrDefault(key, 0);
    }

    /** The pointer, from the window's pixels to the view's (fullscreen: the frame scaled with black bars, 5.2.6). */
    private void move(int x, int y, boolean dragging) {
        int[] v = GdxGame.view(x, y);
        mouse.moveTo(v[0], v[1], dragging);
    }

    /** Called once at the start of every step, like the Swing game's handlers. */
    void beginStep() {
        beginFrame();
        mouse.beginFrame();
    }

    /** Gives the key events back to libGDX alone (the window closes). */
    void dispose() {
        if (keyCallback != null) {
            GLFW.glfwSetKeyCallback(window, libgdxCallback);
            keyCallback.free();
            keyCallback = null;
        }
    }
}
