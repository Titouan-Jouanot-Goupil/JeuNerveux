package com.example.app.handler;

import com.example.app.core.Action;
import com.example.app.core.Keys;
import com.example.app.game.SaveData;
import com.example.app.utils.GameVersion;
import com.example.app.utils.SafeFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static java.util.Map.entry;

/**
 * Key mapping: every action has up to {@link #SLOTS} keys, editable in the Controls screen and stored in the
 * saves folder (keys.properties). Escape always pauses / closes, whatever the mapping, so the game can never
 * be locked out of its menus.
 */
public final class Keybinds {

    public static final int SLOTS = 3;
    private static final String FILE = "keys.properties";
    /** Key names shorter than the display's own ("Pavé numérique-1"...). */
    private static final Map<Integer, String> SHORT_NAMES = Map.ofEntries(
            entry(Keys.VK_SPACE, "Space"), entry(Keys.VK_UP, "Up"), entry(Keys.VK_DOWN, "Down"), entry(Keys.VK_LEFT, "Left"),
            entry(Keys.VK_RIGHT, "Right"), entry(Keys.VK_ENTER, "Enter"), entry(Keys.VK_TAB, "Tab"), entry(Keys.VK_SHIFT, "Shift"),
            entry(Keys.VK_CONTROL, "Ctrl"), entry(Keys.VK_ALT, "Alt"), entry(Keys.VK_ESCAPE, "Esc"), entry(Keys.VK_CAPS_LOCK, "Caps Lock"),
            entry(Keys.VK_INSERT, "Insert"), entry(Keys.VK_HOME, "Home"), entry(Keys.VK_END, "End"), entry(Keys.VK_PAGE_UP, "Page Up"),
            entry(Keys.VK_PAGE_DOWN, "Page Down"), entry(Keys.VK_ADD, "Num +"), entry(Keys.VK_SUBTRACT, "Num -"),
            entry(Keys.VK_MULTIPLY, "Num *"), entry(Keys.VK_DIVIDE, "Num /"), entry(Keys.VK_EQUALS, "="), entry(Keys.VK_MINUS, "-"));

    /** Default keys of each action (the actions themselves are core.Action). */
    private static final Map<Action, int[]> DEFAULTS = Map.ofEntries(
            entry(Action.UP, new int[]{Keys.VK_Z, Keys.VK_W, Keys.VK_UP}),
            entry(Action.DOWN, new int[]{Keys.VK_S, Keys.VK_DOWN}),
            entry(Action.LEFT, new int[]{Keys.VK_Q, Keys.VK_A, Keys.VK_LEFT}),
            entry(Action.RIGHT, new int[]{Keys.VK_D, Keys.VK_RIGHT}),
            entry(Action.DASH, new int[]{Keys.VK_SPACE}),
            entry(Action.RALLY, new int[]{Keys.VK_1, Keys.VK_NUMPAD1}),
            entry(Action.WAR_CRY, new int[]{Keys.VK_2, Keys.VK_NUMPAD2}),
            entry(Action.SPIRIT_BOLT, new int[]{Keys.VK_3, Keys.VK_NUMPAD3}),
            entry(Action.ITEM_1, new int[]{Keys.VK_4, Keys.VK_NUMPAD4}),
            entry(Action.ITEM_2, new int[]{Keys.VK_5, Keys.VK_NUMPAD5}),
            entry(Action.ITEM_3, new int[]{Keys.VK_6, Keys.VK_NUMPAD6}),
            entry(Action.INTERACT, new int[]{Keys.VK_E, Keys.VK_F}),
            entry(Action.TALK, new int[]{Keys.VK_T}),
            entry(Action.RIVALS, new int[]{Keys.VK_R}),
            entry(Action.LEADERBOARD, new int[]{Keys.VK_L}),
            entry(Action.HEROES, new int[]{Keys.VK_H}),
            entry(Action.CAMP, new int[]{Keys.VK_U}),
            entry(Action.BESTIARY, new int[]{Keys.VK_B}),
            entry(Action.MAP, new int[]{Keys.VK_M}),
            entry(Action.MAP_ZOOM_IN, new int[]{Keys.VK_ADD, Keys.VK_EQUALS, Keys.VK_PAGE_UP}),
            entry(Action.MAP_ZOOM_OUT, new int[]{Keys.VK_SUBTRACT, Keys.VK_MINUS, Keys.VK_PAGE_DOWN}),
            entry(Action.PAUSE, new int[]{Keys.VK_P}),
            entry(Action.MUSIC, new int[]{Keys.VK_N}),
            entry(Action.FULLSCREEN, new int[]{Keys.VK_F11}),
            entry(Action.CLASS, new int[]{Keys.VK_C}),
            entry(Action.POWER, new int[]{Keys.VK_X, Keys.VK_NUMPAD0}),
            entry(Action.JOURNAL, new int[]{Keys.VK_J}),
            entry(Action.NEXT_QUEST, new int[]{Keys.VK_V}),
            entry(Action.WILD, new int[]{Keys.VK_G}),
            entry(Action.VILLAGE, new int[]{Keys.VK_K}));

    private static final int[][] keys = new int[Action.values().length][SLOTS];

    static {
        reset();
        load();
    }

    private Keybinds() {
    }

    /** Back to the default keys (not saved). */
    public static void reset() {
        for (Action a : Action.values()) {
            int[] d = DEFAULTS.get(a);
            for (int s = 0; s < SLOTS; s++) {
                keys[a.ordinal()][s] = s < d.length ? d[s] : 0;
            }
        }
    }

    /** Key code in a slot, 0 when empty. */
    public static int key(Action a, int slot) {
        return keys[a.ordinal()][slot];
    }

    /** Put a key in a slot (0 clears it). Other actions that have it keep it ({@link #sharing}); the same action has it once. */
    public static void bind(Action a, int slot, int code) {
        int[] own = keys[a.ordinal()];
        for (int s = 0; s < SLOTS; s++) {
            own[s] = own[s] == code ? 0 : own[s];
        }
        own[slot] = code;
    }

    /** The other actions that have that key too: pressed, it does them all. */
    public static List<Action> sharing(Action a, int code) {
        return code == 0 ? List.of() : Arrays.stream(Action.values()).filter(o -> o != a && has(o, code)).toList();
    }

    private static boolean has(Action a, int code) {
        return Arrays.stream(keys[a.ordinal()]).anyMatch(k -> k == code);
    }

    /** Keys of an action for help texts: "Z / W / Up". */
    public static String describe(Action a) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s < SLOTS; s++) {
            int k = keys[a.ordinal()][s];
            if (k != 0) {
                sb.append(sb.length() > 0 ? " / " : "").append(name(k));
            }
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }

    /** First key of an action: "H". */
    public static String first(Action a) {
        int key = firstKey(a);
        return key == 0 ? "-" : name(key);
    }

    /** The code of an action's first key, 0 with none. */
    public static int firstKey(Action a) {
        for (int s = 0; s < SLOTS; s++) {
            if (keys[a.ordinal()][s] != 0) {
                return keys[a.ordinal()][s];
            }
        }
        return 0;
    }

    /** Short English key name (Java names keys in the system language: "Pavé numérique-1"...). */
    public static String name(int code) {
        if (code == 0) {
            return "";
        }
        if (code >= Keys.VK_NUMPAD0 && code <= Keys.VK_NUMPAD9) {
            return "Num " + (code - Keys.VK_NUMPAD0);
        }
        if (code >= Keys.VK_F1 && code <= Keys.VK_F12) {
            return "F" + (code - Keys.VK_F1 + 1);
        }
        if ((code >= Keys.VK_A && code <= Keys.VK_Z) || (code >= Keys.VK_0 && code <= Keys.VK_9)) {
            return String.valueOf((char) code);
        }
        String known = SHORT_NAMES.get(code);
        if (known != null) {
            return known;
        }
        String s = Keys.text.apply(code);
        return s.length() > 12 ? s.substring(0, 12) : s;
    }

    static boolean anyDown(Keyboard h, Action a) {
        if (h.capturing) {
            return false;
        }
        for (int k : keys[a.ordinal()]) {
            if (k != 0 && h.isDown(k)) {
                return true;
            }
        }
        return false;
    }

    static boolean anyPressed(Keyboard h, Action a) {
        if (h.capturing) {
            return false;
        }
        for (int k : keys[a.ordinal()]) {
            if (k != 0 && h.isPressed(k)) {
                return true;
            }
        }
        return false;
    }

    private static Path file() throws IOException {
        return SaveData.dir().resolve(FILE);
    }

    private static void load() {
        try {
            Properties props = SafeFile.properties(file());
            for (Action a : Action.values()) {
                String v = props.getProperty(a.name());
                if (v == null) {
                    continue;
                }
                String[] f = v.split(",", -1);
                for (int s = 0; s < SLOTS; s++) {
                    keys[a.ordinal()][s] = s < f.length && !f[s].isBlank() ? Integer.parseInt(f[s].trim()) : 0;
                }
            }
        } catch (Exception e) {
            System.err.println("Could not read the key mapping, using the default keys: " + e);
            reset();
        }
    }

    public static void save() {
        Properties props = new Properties();
        for (Action a : Action.values()) {
            int[] k = keys[a.ordinal()];
            props.setProperty(a.name(), k[0] + "," + k[1] + "," + k[2]);
        }
        try {
            SafeFile.write(file(), false, out -> props.store(out, GameVersion.NAME + " key mapping (Java key codes, 0 = none)"));
        } catch (Exception e) {
            System.err.println("Could not write the key mapping: " + e);
        }
    }
}
