package com.example.app.game.bots;

import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.GateKeys;
import com.example.app.game.Upgrade;
import com.example.app.game.World;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.Random;

/** A rival in the save, under "bot.its index.": what it is, what it has, and what it waits for. */
public final class RivalSave {

    private RivalSave() {
    }

    private static String key(int index) {
        return "bot." + index + ".";
    }

    // ------------------------------------------------------------------ writing

    public static void save(BotShaman b, Properties p) {
        String k = key(b.index);
        p.setProperty(k + "name", b.name);
        p.setProperty(k + "personality", b.personality.name());
        p.setProperty(k + "level", String.valueOf(b.level));
        p.setProperty(k + "home", String.valueOf(b.homeZone));
        p.setProperty(k + "reached", String.valueOf(b.reachedZone));
        p.setProperty(k + "xp", String.valueOf(b.xp));   // the full number (rounded to a long)
        p.setProperty(k + "essence", String.valueOf(Math.round(b.essence)));
        p.setProperty(k + "gold", String.valueOf(Math.round(b.gold)));
        b.equipment.save(p, k + "gear.");
        p.setProperty(k + "potions", String.valueOf(b.potions));
        p.setProperty(k + "x", String.valueOf(Math.round(b.x)));
        p.setProperty(k + "y", String.valueOf(Math.round(b.y)));
        p.setProperty(k + "zone", String.valueOf(b.zone));
        p.setProperty(k + "stats", b.kills + "," + b.deaths + "," + b.bossKills + "," + b.shamanKills);
        p.setProperty(k + "byYou", String.valueOf(b.beatenByYou));
        p.setProperty(k + "dead", b.dead ? String.valueOf(Math.round(b.respawnTimer)) : "-1");
        StringBuilder ranks = new StringBuilder(), bosses = new StringBuilder();
        for (Upgrade u : Upgrade.values()) {
            ranks.append(u.name()).append(':').append(b.rank(u)).append(',');
        }
        for (boolean beaten : b.bossBeaten) {
            bosses.append(beaten ? '1' : '0');
        }
        p.setProperty(k + "ranks", ranks.toString());
        p.setProperty(k + "bosses", bosses.toString());
        p.setProperty(k + "keys", GateKeys.write(b.keys));
        p.setProperty(k + "heroKills", bySpecies(b.heroKills, 0));
        p.setProperty(k + "army", ids(b.carried()));
        p.setProperty(k + "deployed", ids(b.deployed));
        saveProgress(b, p, k);
    }

    /** How long it has been in its zone and how its power grew there, and what it waits for, in seconds left. */
    private static void saveProgress(BotShaman b, Properties p, String k) {
        double now = b.w.time;
        p.setProperty(k + "pace", b.zoneTime + "," + b.peak + "," + b.peakTime + "," + b.powerBefore + "," + b.powerNow + ","
                + Math.min(300, now - b.powerAt));
        p.setProperty(k + "tooWeakFor", String.valueOf(b.tooWeakFor));
        p.setProperty(k + "waits", Math.max(0, b.bossAt - now) + "," + Math.max(0, b.bossAgainAt - now) + "," + Math.max(0, b.farGuardAt - now));
        p.setProperty(k + "guardsLater", bySpecies(b.guardAt, now));
        p.setProperty(k + "heroesDown", bySpecies(b.heroRespawn, 0));
    }

    /** The species with more than `from`, and how much more. */
    private static String bySpecies(double[] values, double from) {
        StringBuilder s = new StringBuilder();
        for (AnimalType t : AnimalType.values()) {
            if (values[t.ordinal()] > from) {
                s.append(t.id).append(':').append(values[t.ordinal()] - from).append(',');
            }
        }
        return s.toString();
    }

    private static String ids(List<AnimalType> list) {
        StringBuilder s = new StringBuilder();
        for (AnimalType t : list) {
            s.append(t.id).append(',');
        }
        return s.toString();
    }

    /**
     * A new cycle: of each rival the save keeps its name, its personality and whether the player beat it once; its level, army,
     * camp, gear, heroes and bosses are gone, and {@link #load} finds none.
     */
    public static void startAgain(Properties p) {
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("bot.") && !key.endsWith(".name") && !key.endsWith(".personality") && !key.endsWith(".byYou")) {
                p.remove(key);
            }
        }
    }

    // ------------------------------------------------------------------ reading

    /** Rival `index` of the cycle before, created anew: the same name and personality, from its start. Null when the save has none. */
    public static BotShaman again(World w, AdventureMode adv, int index, Properties p, Random rnd, int maxStartZone) {
        String k = key(index), name = p.getProperty(k + "name");
        if (name == null) {
            return null;
        }
        BotShaman b = BotShaman.create(w, adv, index, Personality.byName(p.getProperty(k + "personality"), Personality.HONORABLE), rnd, maxStartZone);
        b.name = name;
        b.beatenByYou = Boolean.parseBoolean(p.getProperty(k + "byYou", "false"));
        return b;
    }

    /** Loads rival `index` from the save (null when it has none, or only what a new cycle keeps). */
    public static BotShaman load(World w, AdventureMode adv, int index, Properties p) {
        String k = key(index);
        if (p.getProperty(k + "name") == null || p.getProperty(k + "level") == null) {
            return null;
        }
        BotShaman b = new BotShaman(w, adv, index);
        b.name = p.getProperty(k + "name");
        b.personality = Personality.byName(p.getProperty(k + "personality"), Personality.HONORABLE);
        b.level = Math.max(1, num(p, k + "level", 1));
        b.homeZone = num(p, k + "home", 0);
        b.reachedZone = num(p, k + "reached", 0);
        b.xp = Math.max(0, number(p.getProperty(k + "xp", "0")));
        b.essence = num(p, k + "essence", 0);
        b.gold = num(p, k + "gold", 0);
        b.equipment.load(p, k + "gear.");
        b.potions = num(p, k + "potions", 0);
        b.x = num(p, k + "x", 0);
        b.y = num(p, k + "y", 0);
        b.zone = num(p, k + "zone", 0);
        b.beatenByYou = Boolean.parseBoolean(p.getProperty(k + "byYou", "false"));
        double[] stats = numbers(p.getProperty(k + "stats", ""), 4);
        b.kills = Math.max(0, stats[0]);
        b.deaths = (int) stats[1];
        b.bossKills = (int) stats[2];
        b.shamanKills = (int) stats[3];
        loadRanks(b, p.getProperty(k + "ranks", ""));
        String bosses = p.getProperty(k + "bosses", "");
        for (int i = 0; i < Math.min(bosses.length(), b.bossBeaten.length); i++) {
            b.bossBeaten[i] = bosses.charAt(i) == '1';
        }
        GateKeys.read(p.getProperty(k + "keys", ""), b.keys);
        // A save from before the side gate fix may hold a bot in a zone it has not earned
        b.zone = Math.min(b.zone, b.earnedZone());
        bySpecies(p.getProperty(k + "heroKills", ""), b.heroKills, 0);
        species(p.getProperty(k + "army", ""), b.stored);
        species(p.getProperty(k + "deployed", ""), b.deployed);
        int deadLeft = num(p, k + "dead", -1);
        if (deadLeft >= 0) {
            b.dead = true;
            b.respawnTimer = deadLeft;
        }
        b.army.cap = b.armyCap();
        if (b.stored.size() > b.army.cap) { // a save from before the limit of 20 or 12: the strongest stay
            b.stored.sort(Comparator.comparingDouble(t -> -b.tamedPower(t)));
            b.stored.subList(b.army.cap, b.stored.size()).clear();
        }
        b.newsZone = b.zone;
        loadProgress(b, p, k);
        return b;
    }

    private static void loadRanks(BotShaman b, String saved) {
        for (String entry : saved.split(",")) {
            String[] rank = entry.split(":");
            for (Upgrade u : Upgrade.values()) {
                if (rank.length == 2 && u.name().equals(rank[0])) {
                    b.ranks[u.ordinal()] = Math.min(u.maxRank, (int) number(rank[1]));
                }
            }
        }
    }

    private static void loadProgress(BotShaman b, Properties p, String k) {
        double now = b.w.time;
        String saved = p.getProperty(k + "pace");
        if (saved != null) {
            double[] pace = numbers(saved, 6);
            b.zoneTime = pace[0];
            b.peak = pace[1];
            b.peakTime = pace[2];
            b.powerBefore = pace[3];
            b.powerNow = pace[4];
            b.powerAt = now - pace[5];
        }
        b.tooWeakFor = num(p, k + "tooWeakFor", -1);
        double[] waits = numbers(p.getProperty(k + "waits", ""), 3);
        b.bossAt = now + waits[0];
        b.bossAgainAt = now + waits[1];
        b.farGuardAt = now + waits[2];
        bySpecies(p.getProperty(k + "guardsLater", ""), b.guardAt, now);
        bySpecies(p.getProperty(k + "heroesDown", ""), b.heroRespawn, 0);
    }

    /** Reads what {@link #bySpecies(double[], double)} wrote; a species that is gone is left out. */
    private static void bySpecies(String saved, double[] into, double from) {
        for (String entry : saved.split(",")) {
            String[] one = entry.split(":");
            AnimalType t = AnimalType.find(one[0]);
            if (one.length == 2 && t != null) {
                into[t.ordinal()] = from + Math.max(0, number(one[1]));
            }
        }
    }

    private static void species(String ids, List<AnimalType> into) {
        Arrays.stream(ids.split(",")).map(AnimalType::find).filter(t -> t != null).forEach(into::add);
    }

    /** The first n numbers of a list; 0 for those that are not there. */
    private static double[] numbers(String saved, int n) {
        String[] parts = saved.split(",");
        double[] read = new double[n];
        for (int i = 0; i < Math.min(n, parts.length); i++) {
            read[i] = number(parts[i]);
        }
        return read;
    }

    /** A saved number kept whole (a rival's experience passes 10^9 in zone 3 and 10^38 in zone 10); 0 when it cannot be read. */
    private static double number(String s) {
        try {
            double v = Double.parseDouble(s.trim());
            return Double.isFinite(v) ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int num(Properties p, String key, int def) {
        String s = p.getProperty(key);
        try {
            return s == null ? def : (int) Math.round(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
