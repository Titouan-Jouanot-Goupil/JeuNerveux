package com.example.app.core;

import java.util.Map;
import java.util.function.IntFunction;

import static java.util.Map.entry;

/**
 * Key codes of the keyboard (5.2.2, phone port step 2): the numbers of Java's java.awt.event.KeyEvent, so the key mapping
 * file (keys.properties) and the autopilot's scripts keep their meaning on every platform. The desktop's Swing game gets
 * them from AWT; the libGDX build turns its keys into them (letters and signs as the keyboard's layout writes them).
 */
public final class Keys {
    public static final int VK_BACK_SPACE = 8, VK_TAB = 9, VK_ENTER = 10, VK_SHIFT = 16, VK_CONTROL = 17, VK_ALT = 18,
            VK_PAUSE = 19, VK_CAPS_LOCK = 20, VK_ESCAPE = 27, VK_SPACE = 32, VK_PAGE_UP = 33, VK_PAGE_DOWN = 34,
            VK_END = 35, VK_HOME = 36, VK_LEFT = 37, VK_UP = 38, VK_RIGHT = 39, VK_DOWN = 40, VK_COMMA = 44,
            VK_MINUS = 45, VK_PERIOD = 46, VK_SLASH = 47, VK_SEMICOLON = 59, VK_EQUALS = 61, VK_OPEN_BRACKET = 91,
            VK_BACK_SLASH = 92, VK_CLOSE_BRACKET = 93, VK_MULTIPLY = 106, VK_ADD = 107, VK_SEPARATOR = 108,
            VK_SUBTRACT = 109, VK_DECIMAL = 110, VK_DIVIDE = 111, VK_DELETE = 127, VK_NUM_LOCK = 144,
            VK_SCROLL_LOCK = 145, VK_AMPERSAND = 150, VK_ASTERISK = 151, VK_QUOTEDBL = 152, VK_LESS = 153,
            VK_PRINTSCREEN = 154, VK_INSERT = 155, VK_GREATER = 160, VK_BRACELEFT = 161, VK_BRACERIGHT = 162,
            VK_BACK_QUOTE = 192, VK_QUOTE = 222, VK_AT = 512, VK_COLON = 513, VK_CIRCUMFLEX = 514, VK_DOLLAR = 515,
            VK_EXCLAMATION_MARK = 517, VK_LEFT_PARENTHESIS = 519, VK_NUMBER_SIGN = 520, VK_PLUS = 521,
            VK_RIGHT_PARENTHESIS = 522, VK_UNDERSCORE = 523, VK_WINDOWS = 524, VK_CONTEXT_MENU = 525;
    public static final int VK_0 = 48, VK_1 = 49, VK_2 = 50, VK_3 = 51, VK_4 = 52, VK_5 = 53, VK_6 = 54, VK_7 = 55,
            VK_8 = 56, VK_9 = 57;
    public static final int VK_A = 65, VK_B = 66, VK_C = 67, VK_D = 68, VK_E = 69, VK_F = 70, VK_G = 71, VK_H = 72,
            VK_I = 73, VK_J = 74, VK_K = 75, VK_L = 76, VK_M = 77, VK_N = 78, VK_O = 79, VK_P = 80, VK_Q = 81, VK_R = 82,
            VK_S = 83, VK_T = 84, VK_U = 85, VK_V = 86, VK_W = 87, VK_X = 88, VK_Y = 89, VK_Z = 90;
    public static final int VK_NUMPAD0 = 96, VK_NUMPAD1 = 97, VK_NUMPAD2 = 98, VK_NUMPAD3 = 99, VK_NUMPAD4 = 100,
            VK_NUMPAD5 = 101, VK_NUMPAD6 = 102, VK_NUMPAD7 = 103, VK_NUMPAD8 = 104, VK_NUMPAD9 = 105;
    public static final int VK_F1 = 112, VK_F2 = 113, VK_F3 = 114, VK_F4 = 115, VK_F5 = 116, VK_F6 = 117, VK_F7 = 118,
            VK_F8 = 119, VK_F9 = 120, VK_F10 = 121, VK_F11 = 122, VK_F12 = 123;

    private Keys() {
    }

    /**
     * Name of a key, for the keys handler.Keybinds does not name itself: Java's English names. The desktop sets its own
     * (KeyEvent.getKeyText, in the system's language as before).
     */
    public static IntFunction<String> text = Keys::english;

    private static final Map<Integer, String> NAMES = Map.ofEntries(
            entry(VK_BACK_SPACE, "Backspace"), entry(VK_TAB, "Tab"), entry(VK_ENTER, "Enter"), entry(VK_SHIFT, "Shift"),
            entry(VK_CONTROL, "Ctrl"), entry(VK_ALT, "Alt"), entry(VK_PAUSE, "Pause"), entry(VK_CAPS_LOCK, "Caps Lock"),
            entry(VK_ESCAPE, "Escape"), entry(VK_SPACE, "Space"), entry(VK_PAGE_UP, "Page Up"), entry(VK_PAGE_DOWN, "Page Down"),
            entry(VK_END, "End"), entry(VK_HOME, "Home"), entry(VK_LEFT, "Left"), entry(VK_UP, "Up"),
            entry(VK_RIGHT, "Right"), entry(VK_DOWN, "Down"), entry(VK_COMMA, "Comma"), entry(VK_MINUS, "Minus"),
            entry(VK_PERIOD, "Period"), entry(VK_SLASH, "Slash"), entry(VK_SEMICOLON, "Semicolon"), entry(VK_EQUALS, "Equals"),
            entry(VK_OPEN_BRACKET, "Open Bracket"), entry(VK_BACK_SLASH, "Back Slash"), entry(VK_CLOSE_BRACKET, "Close Bracket"), entry(VK_MULTIPLY, "NumPad *"),
            entry(VK_ADD, "NumPad +"), entry(VK_SEPARATOR, "NumPad ,"), entry(VK_SUBTRACT, "NumPad -"), entry(VK_DECIMAL, "NumPad ."),
            entry(VK_DIVIDE, "NumPad /"), entry(VK_DELETE, "Delete"), entry(VK_NUM_LOCK, "Num Lock"), entry(VK_SCROLL_LOCK, "Scroll Lock"),
            entry(VK_AMPERSAND, "Ampersand"), entry(VK_ASTERISK, "Asterisk"), entry(VK_QUOTEDBL, "Double Quote"), entry(VK_LESS, "Less"),
            entry(VK_PRINTSCREEN, "Print Screen"), entry(VK_INSERT, "Insert"), entry(VK_GREATER, "Greater"), entry(VK_BRACELEFT, "Left Brace"),
            entry(VK_BRACERIGHT, "Right Brace"), entry(VK_BACK_QUOTE, "Back Quote"), entry(VK_QUOTE, "Quote"), entry(VK_AT, "At"),
            entry(VK_COLON, "Colon"), entry(VK_CIRCUMFLEX, "Circumflex"), entry(VK_DOLLAR, "Dollar"), entry(VK_EXCLAMATION_MARK, "Exclamation Mark"),
            entry(VK_LEFT_PARENTHESIS, "Left Parenthesis"), entry(VK_NUMBER_SIGN, "Number Sign"), entry(VK_PLUS, "Plus"), entry(VK_RIGHT_PARENTHESIS, "Right Parenthesis"),
            entry(VK_UNDERSCORE, "Underscore"), entry(VK_WINDOWS, "Windows"), entry(VK_CONTEXT_MENU, "Context Menu"));

    /** Java's English key names (KeyEvent.getKeyText on an English system) of the keys the platforms give. */
    public static String english(int code) {
        if (code >= VK_A && code <= VK_Z || code >= VK_0 && code <= VK_9) {
            return String.valueOf((char) code);
        }
        if (code >= VK_NUMPAD0 && code <= VK_NUMPAD9) {
            return "NumPad-" + (code - VK_NUMPAD0);
        }
        if (code >= VK_F1 && code <= VK_F12) {
            return "F" + (code - VK_F1 + 1);
        }
        String name = NAMES.get(code);
        return name != null ? name : "Unknown keyCode: 0x" + Integer.toHexString(code);
    }
}
