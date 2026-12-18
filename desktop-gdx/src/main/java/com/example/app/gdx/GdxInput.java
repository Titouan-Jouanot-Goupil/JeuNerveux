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

    /** Java's key code of a key that writes this character (AWT's, which names letters and signs as the layout does). */
    static int ofChar(char c) {
        if (c >= 'a' && c <= 'z') {
            return Keys.VK_A + (c - 'a');
        }
        if (c >= '0' && c <= '9') {
            return Keys.VK_0 + (c - '0');
        }
        return switch (c) {
            case ',' -> Keys.VK_COMMA;
            case '-' -> Keys.VK_MINUS;
            case '.' -> Keys.VK_PERIOD;
            case '/' -> Keys.VK_SLASH;
            case ';' -> Keys.VK_SEMICOLON;
            case '=' -> Keys.VK_EQUALS;
            case '[' -> Keys.VK_OPEN_BRACKET;
            case '\\' -> Keys.VK_BACK_SLASH;
            case ']' -> Keys.VK_CLOSE_BRACKET;
            case '`' -> Keys.VK_BACK_QUOTE;
            case '\'' -> Keys.VK_QUOTE;
            case ':' -> Keys.VK_COLON;
            case '!' -> Keys.VK_EXCLAMATION_MARK;
            case '(' -> Keys.VK_LEFT_PARENTHESIS;
            case ')' -> Keys.VK_RIGHT_PARENTHESIS;
            case '$' -> Keys.VK_DOLLAR;
            case '*' -> Keys.VK_ASTERISK;
            case '<' -> Keys.VK_LESS;
            case '>' -> Keys.VK_GREATER;
            case '&' -> Keys.VK_AMPERSAND;
            case '"' -> Keys.VK_QUOTEDBL;
            case '#' -> Keys.VK_NUMBER_SIGN;
            case '+' -> Keys.VK_PLUS;
            case '_' -> Keys.VK_UNDERSCORE;
            case '^' -> Keys.VK_CIRCUMFLEX;
            case '@' -> Keys.VK_AT;
            case '{' -> Keys.VK_BRACELEFT;
            case '}' -> Keys.VK_BRACERIGHT;
            default -> 0;
        };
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
        return switch (key) {
            case GLFW.GLFW_KEY_SPACE -> Keys.VK_SPACE;
            case GLFW.GLFW_KEY_APOSTROPHE -> Keys.VK_QUOTE;
            case GLFW.GLFW_KEY_COMMA -> Keys.VK_COMMA;
            case GLFW.GLFW_KEY_MINUS -> Keys.VK_MINUS;
            case GLFW.GLFW_KEY_PERIOD -> Keys.VK_PERIOD;
            case GLFW.GLFW_KEY_SLASH -> Keys.VK_SLASH;
            case GLFW.GLFW_KEY_SEMICOLON -> Keys.VK_SEMICOLON;
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_EQUAL -> Keys.VK_EQUALS;
            case GLFW.GLFW_KEY_LEFT_BRACKET -> Keys.VK_OPEN_BRACKET;
            case GLFW.GLFW_KEY_BACKSLASH -> Keys.VK_BACK_SLASH;
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> Keys.VK_CLOSE_BRACKET;
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> Keys.VK_BACK_QUOTE;
            case GLFW.GLFW_KEY_WORLD_1 -> Keys.VK_LESS;
            case GLFW.GLFW_KEY_ESCAPE -> Keys.VK_ESCAPE;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Keys.VK_ENTER;
            case GLFW.GLFW_KEY_TAB -> Keys.VK_TAB;
            case GLFW.GLFW_KEY_BACKSPACE -> Keys.VK_BACK_SPACE;
            case GLFW.GLFW_KEY_INSERT -> Keys.VK_INSERT;
            case GLFW.GLFW_KEY_DELETE -> Keys.VK_DELETE;
            case GLFW.GLFW_KEY_RIGHT -> Keys.VK_RIGHT;
            case GLFW.GLFW_KEY_LEFT -> Keys.VK_LEFT;
            case GLFW.GLFW_KEY_DOWN -> Keys.VK_DOWN;
            case GLFW.GLFW_KEY_UP -> Keys.VK_UP;
            case GLFW.GLFW_KEY_PAGE_UP -> Keys.VK_PAGE_UP;
            case GLFW.GLFW_KEY_PAGE_DOWN -> Keys.VK_PAGE_DOWN;
            case GLFW.GLFW_KEY_HOME -> Keys.VK_HOME;
            case GLFW.GLFW_KEY_END -> Keys.VK_END;
            case GLFW.GLFW_KEY_CAPS_LOCK -> Keys.VK_CAPS_LOCK;
            case GLFW.GLFW_KEY_SCROLL_LOCK -> Keys.VK_SCROLL_LOCK;
            case GLFW.GLFW_KEY_NUM_LOCK -> Keys.VK_NUM_LOCK;
            case GLFW.GLFW_KEY_PRINT_SCREEN -> Keys.VK_PRINTSCREEN;
            case GLFW.GLFW_KEY_PAUSE -> Keys.VK_PAUSE;
            case GLFW.GLFW_KEY_KP_DECIMAL -> Keys.VK_DECIMAL;
            case GLFW.GLFW_KEY_KP_DIVIDE -> Keys.VK_DIVIDE;
            case GLFW.GLFW_KEY_KP_MULTIPLY -> Keys.VK_MULTIPLY;
            case GLFW.GLFW_KEY_KP_SUBTRACT -> Keys.VK_SUBTRACT;
            case GLFW.GLFW_KEY_KP_ADD -> Keys.VK_ADD;
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> Keys.VK_SHIFT;
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> Keys.VK_CONTROL;
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> Keys.VK_ALT;
            case GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER -> Keys.VK_WINDOWS;
            case GLFW.GLFW_KEY_MENU -> Keys.VK_CONTEXT_MENU;
            default -> 0;
        };
    }

    /** The pointer, from the window's pixels to the view's (the window may be shown at another size). */
    private void move(int x, int y, boolean dragging) {
        mouse.moveTo(x * GdxGame.WIDTH / Math.max(1, Gdx.graphics.getWidth()),
                y * GdxGame.HEIGHT / Math.max(1, Gdx.graphics.getHeight()), dragging);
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
