package com.example.app.game;

import com.example.app.core.DevMode;
import com.example.app.core.UiFile;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * When each panel part, HUD part or number shows: a rule per key in ui.properties ({@link UiFile}, the UI editor), made of the
 * words {@code always}, {@code hut} (the player at a camp hut), {@code f10} (the debug overlays), {@code f12} (the debug panel)
 * joined by {@code |} (any of them), or {@code never}. F10 and F12 count only while the debug mode is available. A key missing
 * from the file keeps the rule in {@link #DEFAULTS}, the game's behaviour before the file.
 * <p>
 * The keys in {@code map.} say on what ground the maps mark the interest points of a kind ({@link Landmarks}): {@code explored},
 * {@code glimpsed} (under the see-through fog), {@code entered} (a question mark in the dark, in the zones entered) and
 * {@code anywhere} (a question mark in the dark, in every zone).
 */
public final class Shown {

    private static final int ALWAYS = 1, HUT = 2, F10 = 4, F12 = 8;
    private static final Map<String, Integer> MOMENTS = Map.of("always", ALWAYS, "hut", HUT, "f10", F10, "f12", F12);
    private static final Map<String, Integer> GROUNDS = Map.of("explored", 1, "glimpsed", 2, "entered", 4, "anywhere", 8);

    /** Every rule the game reads, with its default (the same in ui.properties, where the UI editor shows them). */
    public static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

    static {
        // A menu each: when it opens, where that is not the game's own affair (a hut, a merchant, a rival), then its parts
        put("hut|f10|f12", "leaderboard");
        put("always", "leaderboard_personality", "leaderboard_level", "leaderboard_zone", "leaderboard_bosses", "leaderboard_kills",
                "leaderboard_rivals", "leaderboard_deaths", "leaderboard_relation");
        put("f10", "leaderboard_power");
        put("always", "bestiary_menu", "bestiary_class", "bestiary_level", "bestiary_killed", "bestiary_tamed");
        put("hut|f10", "bestiary_army");
        put("f10", "bestiary_wild", "bestiary_details");
        put("f10|f12", "bestiary_strength");
        put("always", "heroes_menu", "hero_level", "hero_kills", "hero_state", "hero_kind", "hero_class", "hero_locked", "hero_hint");
        put("f10", "hero_stats");
        put("always", "shop_gold", "shop_effects", "shop_owned", "shop_hint");
        put("f10", "shop_staff_damage");
        put("always", "camp_essence", "camp_gold", "camp_effects", "camp_hint");
        put("always", "class_menu", "class_essence", "class_hint", "class_family", "class_training", "class_species", "class_powers");
        put("always", "talk_level", "talk_personality", "talk_power", "talk_relation", "talk_hint");
        put("always", "people_names", "people_role", "people_hint");
        put("always", "journal", "journal_notes", "journal_hint", "hud_quest", "map_quest");
        put("always", "achievements", "achievements_locked", "achievements_date", "achievements_how");
        put("always", "words");
        put("always", "graphics", "graphics_speed");
        put("always", "pause_leaderboard", "pause_time", "pause_keys");
        // The maps: the world map's key, and what both mark; every creature whatever the fog for debugging (UI-06)
        put("always", "world_map", "map_army", "map_rivals", "map_bosses", "map_mini_bosses", "map_elites", "map_beaten", "map_gates", "map_huts", "map_merchants", "map_zone_names",
                "map_hint");
        put("f10", "map_all_creatures");
        for (String kind : new String[]{"bosses", "mini_bosses", "elites", "gates"}) {
            DEFAULTS.put("map." + kind, "explored|glimpsed|entered");
        }
        // Over the creatures and the rival shamans
        put("always", "creature_bars", "rival_names", "rival_bubbles", "rival_relation");
        put("f10", "damage_numbers", "heal_numbers");
        // The HUD's parts (when no menu is open), the stats panel's lines among them
        put("always", "hud_stats", "hud_level", "hud_class", "hud_army", "hud_kills", "hud_day", "hud_gold", "hud_heroes", "hud_gate_keys",
                "hud_cycle", "hud_abilities", "hud_power", "hud_items", "hud_dash", "hud_rivals_button", "hud_wild_button", "hud_village_button", "hud_minimap", "hud_news", "hud_keys", "hud_prompts", "hud_banners",
                "hud_boss_bar", "hud_boss_timer", "hud_wave");
        put("f10", "health_numbers");
    }

    private static void put(String rule, String... parts) {
        for (String part : parts) {
            DEFAULTS.put("show." + part, rule);
        }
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

    /** Whether a rule of the maps (`map.<kind>`) has this word. */
    static boolean has(String key, String ground) {
        return (mask(key) & GROUNDS.get(ground)) != 0;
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
        Map<String, Integer> words = key.startsWith("map.") ? GROUNDS : MOMENTS;
        int m = 0;
        for (String word : rule.toLowerCase(Locale.ROOT).split("[|, ]+")) {
            Integer bit = words.get(word);
            if (bit != null) {
                m |= bit;
            } else if (!word.isEmpty() && !word.equals("never")) {
                System.out.println("[UI] " + key + " = " + rule + ": unknown word " + word + " (" + String.join(", ", new TreeSet<>(words.keySet()))
                        + ", never), kept " + def);
                return parse(key, def, def);
            }
        }
        return m;
    }
}
