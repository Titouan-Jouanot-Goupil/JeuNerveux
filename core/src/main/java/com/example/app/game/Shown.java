package com.example.app.game;

import com.example.app.core.UiFile;
import com.example.app.debug.DevMode;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * When each panel part, HUD part or number shows (5.3.1, the user: "the ui (style, what is shown and when)"): a rule
 * per key in ui.properties ({@link UiFile}, the UI editor), made of the words {@code always}, {@code hut} (the player
 * at a camp hut), {@code f10} (the debug overlays), {@code f12} (the debug panel) joined by {@code |} (any of them), or
 * {@code never}. F10 and F12 count only while the debug mode is available. A key missing from the file keeps the rule
 * in {@link #DEFAULTS}, the game's behaviour before the file.
 */
public final class Shown {

    private static final int ALWAYS = 1, HUT = 2, F10 = 4, F12 = 8;

    /** Every rule the game reads, with its default (the same in ui.properties, where the UI editor shows them). */
    public static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

    static {
        // Numbers in play: only with F10 (4.20.41, #43; 4.20.45)
        DEFAULTS.put("show.damage_numbers", "f10");
        DEFAULTS.put("show.heal_numbers", "f10");
        DEFAULTS.put("show.health_numbers", "f10");
        // Hero tab: each hero's health and attack numbers, a health bar otherwise (5.4.11, the user: "in true game never show stats, only bars")
        DEFAULTS.put("show.hero_stats", "f10");
        // Bestiary: army stats at a hut or with F10 (5.2.7, #48 #49), wild stats with F10, strength with F12 or F10 (4.20.2, #13)
        DEFAULTS.put("show.bestiary_army", "hut|f10");
        DEFAULTS.put("show.bestiary_wild", "f10");
        DEFAULTS.put("show.bestiary_strength", "f10|f12");
        // Leaderboard: at a hut, or with F12 or F10 (5.2.7, #47); its power column with F10 (4.20.50)
        DEFAULTS.put("show.leaderboard", "hut|f10|f12");
        DEFAULTS.put("show.leaderboard_power", "f10");
        DEFAULTS.put("show.shop_staff_damage", "f10");
        // Every creature on the maps whatever the fog (debug, UI-06)
        DEFAULTS.put("show.map_all_creatures", "f10");
        // The HUD's parts (when no menu is open)
        DEFAULTS.put("show.hud_stats", "always");
        DEFAULTS.put("show.hud_heroes", "always");
        DEFAULTS.put("show.hud_rivals_button", "always");
        DEFAULTS.put("show.hud_abilities", "always");
        DEFAULTS.put("show.hud_minimap", "always");
        DEFAULTS.put("show.hud_news", "always");
        DEFAULTS.put("show.hud_keys", "always");
        DEFAULTS.put("show.hud_boss_bar", "always");
    }

    private static final Map<String, Integer> masks = new HashMap<>();
    private static int readAt = -1;

    private Shown() {
    }

    /** Whether the part of this key shows now; w may be null (no camp hut then). */
    public static boolean is(String key, World w) {
        int m = mask(key);
        if ((m & ALWAYS) != 0) {
            return true;
        }
        if ((m & F10) != 0 && DevMode.available() && DevMode.overlays || (m & F12) != 0 && DevMode.available() && DevMode.panel) {
            return true;
        }
        return (m & HUT) != 0 && w != null && w.mode instanceof AdventureMode adv && adv.atCampHut();
    }

    private static synchronized int mask(String key) {
        if (readAt != UiFile.version()) {
            masks.clear();
            readAt = UiFile.version();
        }
        Integer m = masks.get(key);
        if (m == null) {
            String def = DEFAULTS.get(key);
            if (def == null) {
                throw new IllegalArgumentException("No rule " + key + " in Shown.DEFAULTS");
            }
            m = parse(key, UiFile.get(key, def), def);
            masks.put(key, m);
        }
        return m;
    }

    private static int parse(String key, String rule, String def) {
        int m = 0;
        for (String word : rule.toLowerCase(java.util.Locale.ROOT).split("[|, ]+")) {
            switch (word) {
                case "always" -> m |= ALWAYS;
                case "hut" -> m |= HUT;
                case "f10" -> m |= F10;
                case "f12" -> m |= F12;
                case "never", "" -> {
                }
                default -> {
                    System.out.println("[UI] " + key + " = " + rule + ": unknown word " + word + " (always, hut, f10, f12, never), kept " + def);
                    return parse(key, def, def);
                }
            }
        }
        return m;
    }
}
