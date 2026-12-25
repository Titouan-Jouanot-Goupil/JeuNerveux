package com.example.app.game;

import com.example.app.utils.GameVersion;
import com.example.app.utils.SafeFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * What the player chose to draw lighter on a slow computer. Only the picture changes: the rules never read these. Kept in the saves
 * folder (graphics.properties), the same for every save.
 */
public final class GraphicsOptions {

    /** What can be drawn lighter: its name, its two choices and what the lighter one does. */
    public enum Option {
        PICTURES("Pictures a second", "60", "30", "30: half the work, less smooth"),
        WORLD("Land", "Fine", "Coarse", "Coarse: bigger squares, less to draw"),
        WEATHER("Weather", "On", "Off", "Off: no petals, leaves nor snow");

        public final String label, full, light, hint;

        Option(String label, String full, String light, String hint) {
            this.label = label;
            this.full = full;
            this.light = light;
            this.hint = hint;
        }
    }

    private static final String FILE = "graphics.properties", LIGHT = "light", FULL = "full";
    private static final Set<Option> chosen = EnumSet.noneOf(Option.class);

    static {
        load();
    }

    private GraphicsOptions() {
    }

    /** Whether this is drawn the lighter way. */
    public static boolean light(Option o) {
        return chosen.contains(o);
    }

    /** One choice, kept at once; false when it could not be written. */
    public static boolean choose(Option o, boolean lighter) {
        if (lighter) {
            chosen.add(o);
        } else {
            chosen.remove(o);
        }
        return save();
    }

    /** Every choice at once: the best look, or the lightest; false when it could not be written. */
    public static boolean chooseAll(boolean lighter) {
        chosen.clear();
        if (lighter) {
            chosen.addAll(EnumSet.allOf(Option.class));
        }
        return save();
    }

    private static Path file() throws IOException {
        return SaveData.dir().resolve(FILE);
    }

    private static String key(Option o) {
        return o.name().toLowerCase(Locale.ROOT);
    }

    /** The choices kept: one missing or written wrong has the best look. */
    public static void load() {
        chosen.clear();
        try {
            Properties p = SafeFile.properties(file());
            for (Option o : Option.values()) {
                if (LIGHT.equals(p.getProperty(key(o)))) {
                    chosen.add(o);
                }
            }
        } catch (IOException e) {
            System.err.println("Could not read the graphics options, the best look is used: " + e);
        }
    }

    private static boolean save() {
        Properties p = new Properties();
        for (Option o : Option.values()) {
            p.setProperty(key(o), light(o) ? LIGHT : FULL);
        }
        try {
            SafeFile.write(file(), false, out -> p.store(out, GameVersion.NAME + " graphics (" + FULL + " or " + LIGHT + ")"));
            return true;
        } catch (IOException e) {
            System.err.println("Could not write the graphics options: " + e);
            return false;
        }
    }
}
