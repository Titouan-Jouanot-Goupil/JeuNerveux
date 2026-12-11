package com.example.app.handler;

import com.example.app.game.SaveData;

import java.awt.event.KeyEvent;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Key mapping: every action has up to {@link #SLOTS} keys, editable in the Controls screen and stored in the
 * saves folder (keys.properties). Escape always pauses / closes, whatever the mapping, so the game can never
 * be locked out of its menus.
 */
public final class Keybinds {

    public static final int SLOTS = 3;
    private static final String FILE = "keys.properties";

    public enum Action {
        UP("Move up", KeyEvent.VK_Z, KeyEvent.VK_W, KeyEvent.VK_UP),
        DOWN("Move down", KeyEvent.VK_S, KeyEvent.VK_DOWN),
        LEFT("Move left", KeyEvent.VK_Q, KeyEvent.VK_A, KeyEvent.VK_LEFT),
        RIGHT("Move right", KeyEvent.VK_D, KeyEvent.VK_RIGHT),
        DASH("Dash", KeyEvent.VK_SPACE),
        RALLY("Rally (ability 1)", KeyEvent.VK_1, KeyEvent.VK_NUMPAD1),
        WAR_CRY("War Cry (ability 2)", KeyEvent.VK_2, KeyEvent.VK_NUMPAD2),
        SPIRIT_BOLT("Spirit Bolt (ability 3)", KeyEvent.VK_3, KeyEvent.VK_NUMPAD3),
        ITEM_1("Healing Draught (item 4)", KeyEvent.VK_4, KeyEvent.VK_NUMPAD4),
        ITEM_2("Taming Bell (item 5)", KeyEvent.VK_5, KeyEvent.VK_NUMPAD5),
        ITEM_3("Calming Incense (item 6)", KeyEvent.VK_6, KeyEvent.VK_NUMPAD6),
        INTERACT("Trade with merchants", KeyEvent.VK_E, KeyEvent.VK_F),
        TALK("Talk to a rival shaman", KeyEvent.VK_T),
        RIVALS("Army: attack rival shamans or not", KeyEvent.VK_R),
        LEADERBOARD("Rival shamans leaderboard (debug)", KeyEvent.VK_L),
        HEROES("Hero panel", KeyEvent.VK_H),
        CAMP("Camp upgrades (at a camp hut)", KeyEvent.VK_U),
        BESTIARY("Bestiary (species stats)", KeyEvent.VK_B),
        MAP("Minimap / world map", KeyEvent.VK_M),
        MAP_ZOOM_IN("World map: zoom in", KeyEvent.VK_ADD, KeyEvent.VK_EQUALS, KeyEvent.VK_PAGE_UP),
        MAP_ZOOM_OUT("World map: zoom out", KeyEvent.VK_SUBTRACT, KeyEvent.VK_MINUS, KeyEvent.VK_PAGE_DOWN),
        PAUSE("Pause / back (Esc always works)", KeyEvent.VK_P),
        MUSIC("Music on / off", KeyEvent.VK_N),
        FULLSCREEN("Fullscreen on / off", KeyEvent.VK_F11);

        public final String label;
        final int[] defaults;

        Action(String label, int... defaults) {
            this.label = label;
            this.defaults = defaults;
        }
    }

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
            for (int s = 0; s < SLOTS; s++) {
                keys[a.ordinal()][s] = s < a.defaults.length ? a.defaults[s] : 0;
            }
        }
    }

    /** Key code in a slot, 0 when empty. */
    public static int key(Action a, int slot) {
        return keys[a.ordinal()][slot];
    }

    /**
     * Put a key in a slot (0 clears it). A key belongs to one action only: it is removed from any other slot.
     * Returns the action it was taken from, or null.
     */
    public static Action bind(Action a, int slot, int code) {
        Action stolen = null;
        if (code != 0) {
            for (Action o : Action.values()) {
                for (int s = 0; s < SLOTS; s++) {
                    if (keys[o.ordinal()][s] == code && (o != a || s != slot)) {
                        keys[o.ordinal()][s] = 0;
                        if (o != a) {
                            stolen = o;
                        }
                    }
                }
            }
        }
        keys[a.ordinal()][slot] = code;
        return stolen;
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
        for (int s = 0; s < SLOTS; s++) {
            if (keys[a.ordinal()][s] != 0) {
                return name(keys[a.ordinal()][s]);
            }
        }
        return "-";
    }

    /** Short English key name (Java names keys in the system language: "Pavé numérique-1"...). */
    public static String name(int code) {
        if (code == 0) {
            return "";
        }
        if (code >= KeyEvent.VK_NUMPAD0 && code <= KeyEvent.VK_NUMPAD9) {
            return "Num " + (code - KeyEvent.VK_NUMPAD0);
        }
        if (code >= KeyEvent.VK_F1 && code <= KeyEvent.VK_F12) {
            return "F" + (code - KeyEvent.VK_F1 + 1);
        }
        if ((code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) || (code >= KeyEvent.VK_0 && code <= KeyEvent.VK_9)) {
            return String.valueOf((char) code);
        }
        return switch (code) {
            case KeyEvent.VK_SPACE -> "Space";
            case KeyEvent.VK_UP -> "Up";
            case KeyEvent.VK_DOWN -> "Down";
            case KeyEvent.VK_LEFT -> "Left";
            case KeyEvent.VK_RIGHT -> "Right";
            case KeyEvent.VK_ENTER -> "Enter";
            case KeyEvent.VK_TAB -> "Tab";
            case KeyEvent.VK_SHIFT -> "Shift";
            case KeyEvent.VK_CONTROL -> "Ctrl";
            case KeyEvent.VK_ALT -> "Alt";
            case KeyEvent.VK_ESCAPE -> "Esc";
            case KeyEvent.VK_CAPS_LOCK -> "Caps Lock";
            case KeyEvent.VK_INSERT -> "Insert";
            case KeyEvent.VK_HOME -> "Home";
            case KeyEvent.VK_END -> "End";
            case KeyEvent.VK_PAGE_UP -> "Page Up";
            case KeyEvent.VK_PAGE_DOWN -> "Page Down";
            case KeyEvent.VK_ADD -> "Num +";
            case KeyEvent.VK_SUBTRACT -> "Num -";
            case KeyEvent.VK_MULTIPLY -> "Num *";
            case KeyEvent.VK_DIVIDE -> "Num /";
            case KeyEvent.VK_EQUALS -> "=";
            case KeyEvent.VK_MINUS -> "-";
            default -> {
                String s = KeyEvent.getKeyText(code);
                yield s.length() > 12 ? s.substring(0, 12) : s;
            }
        };
    }

    static boolean anyDown(KeyHandler h, Action a) {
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

    static boolean anyPressed(KeyHandler h, Action a) {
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

    private static Path file() throws java.io.IOException {
        return SaveData.dir().resolve(FILE);
    }

    private static void load() {
        try {
            Path p = file();
            if (!Files.exists(p)) {
                return;
            }
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(p)) {
                props.load(in);
            }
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
            Path p = file();
            Path tmp = p.resolveSibling(FILE + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                props.store(out, "JeuNerveux key mapping (Java key codes, 0 = none)");
            }
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("Could not write the key mapping: " + e);
        }
    }
}
