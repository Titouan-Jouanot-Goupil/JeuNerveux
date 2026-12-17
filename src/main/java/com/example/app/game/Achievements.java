package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.game.bots.BotShaman;
import com.example.app.ui.Gui;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Achievements (4.8.0): earned once for the whole game, across every save slot, and kept in the saves folder as
 * achievements.properties (the time each one was earned). State achievements (bosses, zones, tamed, species, heroes,
 * gold, level) are checked once a second in Adventure ({@link #check}); event achievements unlock where they happen
 * (alliances, hires, betrayals, rival defeats, boss kills).
 */
public final class Achievements {

    public enum Id {
        // Rival shamans
        TRAITOR_ALLY("Dangerous friends", "Ally with a Traitor."),
        BETRAYED("Saw it coming", "A Traitor ally breaks your alliance and attacks you."),
        HIRED("Sword for hire", "Hire a Mercenary."),
        RIVAL_DOWN("Rival down", "Defeat a rival shaman."),
        LAST_STANDING("Last shaman standing", "Defeat every rival shaman of a save at least once."),
        HONOUR("Honour satisfied", "Beat an Honorable shaman in its own challenge."),
        // Progress
        FIRST_BOSS("First blood", "Beat your first zone boss."),
        ALL_BOSSES("Lord of the ten lands", "Beat every zone boss of a save."),
        ZONE_5("Halfway there", "Reach zone 5."),
        ZONE_10("The far end", "Reach zone 10."),
        TAMED_100("Beast tamer", "Tame 100 creatures in a save."),
        ALL_SPECIES("Naturalist", "Discover every species."),
        HEROES_10("Hall of heroes", "Unlock 10 heroes in a save."),
        // 4.20.59 (the user: "Reaching level 100 for a specie should be an achievement")
        HERO_100("Legend of its kind", "Raise a hero to level 100, its last."),
        PHOENIX("Ashes to ashes", "Defeat the Ashborn Phoenix."),
        DRAGON("Dragonslayer", "Defeat the Ember Dragon."),
        // Feats
        FIRST_TO_BOSS("First to the boss", "Beat a zone boss before any rival shaman does."),
        NO_HEROES("No heroes needed", "Beat a zone boss with no hero in your army."),
        LONE_SHAMAN("Lone shaman", "Reach level 10 in a save with no rivals."),
        RICH("Golden paws", "Own 10 000 gold at once."),
        RACE("Race against the clock", "Beat the Dragon first; a rival began in zone 5+.");

        public final String title, description;

        Id(String title, String description) {
            this.title = title;
            this.description = description;
        }
    }

    private static final String FILE = "achievements.properties";
    private static Achievements instance;
    private final Properties earned = new Properties();
    private double checkTimer;

    private Achievements() {
    }

    public static Achievements get() {
        if (instance == null) {
            instance = new Achievements();
            instance.load();
        }
        return instance;
    }

    public boolean has(Id a) {
        return earned.containsKey(a.name());
    }

    /** When it was earned (epoch ms), or 0. */
    public long earnedAt(Id a) {
        try {
            return Long.parseLong(earned.getProperty(a.name(), "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public int count() {
        int n = 0;
        for (Id a : Id.values()) {
            n += has(a) ? 1 : 0;
        }
        return n;
    }

    /** Unlocks a, once: a gold news line, a banner over the screen, the file saved. */
    public static void unlock(World w, Id a) {
        Achievements s = get();
        if (s.has(a)) {
            return;
        }
        s.earned.setProperty(a.name(), String.valueOf(System.currentTimeMillis()));
        s.save();
        System.out.printf("[ACHIEVEMENT] %s: %s%n", a.title, a.description);
        if (w != null) {
            w.event("Achievement: " + a.title, Palette.GOLD);
            if (w.mode instanceof AdventureMode adv) {
                adv.banner("Achievement unlocked: " + a.title, a.description, 4);
            }
        }
    }

    /** The state achievements, once a second (Adventure). */
    public static void check(World w, AdventureMode adv, double dt) {
        Achievements s = get();
        if ((s.checkTimer -= dt) > 0) {
            return;
        }
        s.checkTimer = 1;
        SaveData save = SaveData.get();
        int zones = adv.info().zones;
        int bosses = save.bossesDefeated();
        if (bosses >= 1) {
            unlock(w, Id.FIRST_BOSS);
        }
        if (bosses >= zones) {
            unlock(w, Id.ALL_BOSSES);
        }
        int furthest = save.furthestZone(zones);
        if (w.player != null && !w.player.dead) {
            furthest = Math.max(furthest, adv.zoneAt(w.player.x, w.player.y));
        }
        if (furthest >= Math.min(4, zones - 1)) {
            unlock(w, Id.ZONE_5);
        }
        if (furthest >= Math.min(9, zones - 1)) {
            unlock(w, Id.ZONE_10);
        }
        int tamed = 0;
        for (int n : save.tamed) {
            tamed += n;
        }
        if (tamed >= 100) {
            unlock(w, Id.TAMED_100);
        }
        int species = 0, found = 0;
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone >= 0 && t.zone < Progression.ZONES) {
                species++;
                found += w.isDiscovered(t) ? 1 : 0;
            }
        }
        if (species > 0 && found >= species) {
            unlock(w, Id.ALL_SPECIES);
        }
        if (w.heroes.unlockedCount() >= 10) {
            unlock(w, Id.HEROES_10);
        }
        for (AnimalType t : AnimalType.values()) {
            if (w.heroes.level(t) >= HeroRoster.MAX_LEVEL) {
                unlock(w, Id.HERO_100);
                break;
            }
        }
        if (save.gold >= 10_000) {
            unlock(w, Id.RICH);
        }
        if (w.level >= 10 && w.bots.isEmpty() && com.example.app.debug.DebugFlags.bots) {
            unlock(w, Id.LONE_SHAMAN);
        }
    }

    /** The player beat the boss of zone z (any time): first to it, no heroes, the dragon. */
    public static void onPlayerBoss(World w, AdventureMode adv, int z) {
        boolean botFirst = false;
        for (BotShaman b : w.bots) {
            botFirst |= z < b.bossBeaten.length && b.bossBeaten[z];
        }
        SaveData save = SaveData.get();
        boolean worldFirst = !botFirst && z < save.bossDefeated.length && !save.bossDefeated[z];
        if (worldFirst && !w.bots.isEmpty()) {
            unlock(w, Id.FIRST_TO_BOSS);
        }
        boolean heroes = false;
        for (Unit h : w.army.heroes) {
            heroes |= !h.dead;
        }
        if (!heroes) {
            unlock(w, Id.NO_HEROES);
        }
        if (z == adv.info().zones - 1) {
            unlock(w, Id.DRAGON);
            // A rival that first appeared in zone 5 or further (4.9.0) and has not beaten the dragon yet
            boolean lateRival = false;
            for (BotShaman b : w.bots) {
                lateRival |= b.homeZone >= Math.min(4, adv.info().zones - 1) && b.homeZone > 0;
            }
            if (lateRival && !botFirst) {
                unlock(w, Id.RACE);
            }
        }
    }

    /** The player defeated rival bot b: rival down, the Honorable challenge, every rival of the save. */
    public static void onRivalDefeated(World w, BotShaman b, boolean challengedYou) {
        unlock(w, Id.RIVAL_DOWN);
        if (challengedYou && b.personality == com.example.app.game.bots.Personality.HONORABLE) {
            unlock(w, Id.HONOUR);
        }
        b.beatenByYou = true;
        boolean all = !w.bots.isEmpty();
        for (BotShaman o : w.bots) {
            all &= o.beatenByYou;
        }
        if (all) {
            unlock(w, Id.LAST_STANDING);
        }
    }

    private void load() {
        try {
            Path p = SaveData.dir().resolve(FILE);
            if (Files.exists(p)) {
                try (InputStream in = Files.newInputStream(p)) {
                    earned.load(in);
                }
            }
        } catch (Exception e) {
            System.err.println("Could not read the achievements: " + e);
        }
    }

    private void save() {
        try {
            Path p = SaveData.dir().resolve(FILE);
            Path tmp = p.resolveSibling(FILE + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                earned.store(out, "JeuNerveux achievements (earned once for every save)");
            }
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("Could not write the achievements: " + e);
        }
    }
}
