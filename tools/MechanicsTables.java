import com.example.app.core.Text;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.HeroRoster;
import com.example.app.game.Item;
import com.example.app.game.Points;
import com.example.app.game.Progression;
import com.example.app.game.Stats;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.world.WorldBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes the tables of MECHANICS.md again from the game's own numbers, after a change of balance. In the project's folder, with
 * the game's jar: {@code java -cp TheDarkCultsHope-<version>.jar tools/MechanicsTables.java}. Each table stands between
 * {@code <!-- table: name -->} and {@code <!-- end -->}; the text around it is written by hand. The hand tuning (tuning.csv) of
 * the user's game folder is not read ({@code -Duser.home} moves it).
 */
public final class MechanicsTables {
    private static final Path DOC = Path.of("MECHANICS.md");
    private static final Pattern TABLE = Pattern.compile("(<!-- table: (\\w+) -->\n).*?(<!-- end -->)", Pattern.DOTALL);

    public static void main(String[] args) throws Exception {
        Map<String, List<String>> tables = new LinkedHashMap<>();
        tables.put("zones", zones());
        tables.put("packs", packs());
        tables.put("guards", guards());
        tables.put("health", health());
        tables.put("army", army());
        tables.put("heroes", heroes());
        tables.put("leveling", leveling());
        tables.put("camp", camp());
        tables.put("gear", gear());
        String doc = Files.readString(DOC).replace("\r\n", "\n");
        List<String> written = new ArrayList<>();
        String out = TABLE.matcher(doc).replaceAll(m -> {
            List<String> rows = tables.get(m.group(2));
            if (rows == null) {
                throw new IllegalArgumentException("No table named " + m.group(2) + ": " + tables.keySet());
            }
            written.add(m.group(2));
            return Matcher.quoteReplacement(m.group(1) + String.join("\n", rows) + "\n" + m.group(3));
        });
        if (written.size() != tables.size()) {
            throw new IllegalStateException("Tables of the text: " + written + ", of the tool: " + tables.keySet());
        }
        Files.writeString(DOC, out);
        System.out.println(DOC + (out.equals(doc) ? ": up to date" : ": tables written") + " (" + written.size() + ")");
    }

    private static List<String> table(String head) {
        List<String> rows = new ArrayList<>(List.of(head));
        rows.add(head.replaceAll("[^|]+", "---"));
        return rows;
    }

    private static String f(String format, Object... values) {
        return String.format(Locale.ROOT, format, values);
    }

    /** 1.6, 12, 340: two figures are enough to compare. */
    private static String times(double v) {
        return "x" + (v >= 100 ? Text.num(v) : v >= 10 ? f("%.0f", v) : f("%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", ""));
    }

    private static List<AnimalType> guardsOf(int zone, AnimalType.Kind kind) {
        return switch (kind) {
            case ELITE -> AnimalType.elitesOf(zone);
            case MINIBOSS -> AnimalType.miniBossesOf(zone);
            default -> List.of(AnimalType.bossOfZone(zone));
        };
    }

    private static double tamedPower(AnimalType t) {
        return Progression.power(t.tamedToughness, t.tamedForce / t.atk);
    }

    private static double heroPower(AnimalType t) {
        return Progression.power(t.heroToughness, t.heroForce / t.atk);
    }

    private static double wildPower(AnimalType t) {
        return t.power();
    }

    /** "839 hp, 38 def, 92 str, 38 pen". */
    private static String told(Stats s) {
        return Text.num(s.health()) + " hp, " + Points.told(s.defense()) + " def, " + hit(s) + " pen";
    }

    private static String hit(Stats s) {
        return Stats.told(s.strength()) + " str, " + Points.told(s.penetration());
    }

    private static List<String> zones() {
        List<String> rows = table("| Zone | Species | Step | Shaman's level | Weakest | Strongest | Its stats in your army | Guards' pace |");
        for (int z = 0; z < Progression.ZONES; z++) {
            List<AnimalType> n = AnimalType.natives(z);
            AnimalType top = AnimalType.strongestOf(z);
            rows.add(f("| %d %s | %d | %s | %d - %d | %s | %s | %s | %s |", z + 1, WorldBuilder.BIOME_NAMES[z], n.size(),
                    times(Progression.zoneStep(z)), Progression.entryLevel(z), Progression.entryLevel(z + 1) - 1, n.get(0).displayName,
                    top.displayName, told(top.tamedStats()), times(AnimalType.GUARD_POWER[z])));
        }
        return rows;
    }

    private static List<String> packs() {
        List<String> rows = table("| Zone | Packs (creatures, each size as likely) |");
        for (int z = 0; z < Progression.ZONES; z++) {
            Map<String, List<String>> bySize = new LinkedHashMap<>();
            for (AnimalType t : AnimalType.natives(z)) {
                bySize.computeIfAbsent(t.packMin + "-" + t.packMax, k -> new ArrayList<>()).add(t.displayName);
            }
            List<String> cells = new ArrayList<>();
            bySize.forEach((size, names) -> cells.add("**" + size + "** " + (bySize.size() == 1 ? "all" : String.join(", ", names))));
            rows.add("| " + (z + 1) + " | " + String.join("; ", cells) + " |");
        }
        return rows;
    }

    private static List<String> guards() {
        List<String> rows = table("| Zone | Guard | Kind | Wild stats | Health in your army | Wild power | Army copy's power | Hero's power | First win before the pace |");
        for (int z = 0; z < Progression.ZONES; z++) {
            double top = tamedPower(AnimalType.strongestOf(z));
            for (AnimalType.Kind k : new AnimalType.Kind[]{AnimalType.Kind.ELITE, AnimalType.Kind.MINIBOSS, AnimalType.Kind.BOSS}) {
                for (AnimalType t : guardsOf(z, k)) {
                    rows.add(f("| %d | %s | %s | %s | %s | %s | %s | %s | %s |", z + 1, t.displayName,
                            k == AnimalType.Kind.ELITE ? "elite" : k == AnimalType.Kind.MINIBOSS ? "mini boss" : "**boss**", told(t.wildStats()),
                            Text.num(t.tamedStats().health()), times(wildPower(t) / top), times(tamedPower(t) / top), times(heroPower(t) / top), t.win > 0
                                    ? f("%.0f%%", t.win * 100) : "-"));
                }
            }
        }
        return rows;
    }

    private static List<String> health() {
        List<String> rows = table("| Level | Shaman's health, defense | Species of that level | Hits of one of them to kill him |");
        for (int level = 1; level <= Progression.ZONES * Progression.LEVELS_PER_ZONE; level++) {
            double hp = 100 * Progression.shamanToughness(level);
            Stats shaman = Stats.of(hp, 0, new Equipment().shamanPoints(level));
            List<AnimalType> same = new ArrayList<>();
            for (AnimalType t : AnimalType.ladder()) {
                if ((int) Math.floor(Progression.levelAtRung(t.rung) + 1e-6) == level) {
                    same.add(t);
                }
            }
            if (same.isEmpty() || level > 8 && level % 4 != 1) {
                continue;
            }
            AnimalType a = same.get(0), b = same.get(same.size() - 1);
            int most = same.stream().mapToInt(t -> (int) Math.ceil(hp / t.force)).max().orElse(0);
            int least = same.stream().mapToInt(t -> (int) Math.ceil(hp / t.force)).min().orElse(0);
            rows.add(f("| %d | %s | %s | %s |", level, Text.num(shaman.health()) + ", " + Points.told(shaman.defense()), a == b ? a.displayName : a.displayName + " - " + b.displayName,
                    least == most ? "" + least : least + " to " + most));
        }
        return rows;
    }

    private static List<String> army() {
        List<String> rows = table("| Zone | Level at its entrance | Most creatures | Leadership ranks for it | Ranks 20 minutes of the zone before buy |");
        for (int z = 2; z < Progression.ZONES; z++) {     // from level 9 on: before, a rank counts for half a creature
            int level = Progression.entryLevel(z), most = World.armyCap(level, Upgrade.LEADERSHIP.maxRank), ranks = 0;
            while (World.armyCap(level, ranks) < most) {
                ranks++;
            }
            rows.add(f("| %d | %d | %d | %d | %d |", z + 1, level, most, ranks, Progression.campRank(Upgrade.LEADERSHIP, z - 1)));
        }
        return rows;
    }

    private static List<String> heroes() {
        List<String> rows = table("| Hero level | Power | Health and hit, each | Kills, regular species | Kills, mini boss, boss or phoenix | Kills, elite |");
        AnimalType regular = AnimalType.strongestOf(0), boss = AnimalType.bossOfZone(0), elite = AnimalType.elitesOf(0).get(0);
        for (int level : new int[]{0, 1, 2, 3, 5, 7, 10, 15, 20}) {
            double p = HeroRoster.strength(level);
            rows.add(f("| %s | %s | %s | %d | %d | %d |", level == 0 ? "0 (unlocked)" : "" + level, times(p),
                    times(Progression.statMulOfPower(p)), HeroRoster.killsForLevel(regular, level),
                    HeroRoster.killsForLevel(boss, level), HeroRoster.killsForLevel(elite, level)));
        }
        return rows;
    }

    /** Packs of a species that fill level n, creatures below the shaman's level giving less. */
    private static double packsFor(int level, double rung) {
        int of = (int) Math.floor(Progression.levelAtRung(rung) + 1e-6);
        return World.xpToNext(level) / (AnimalType.PACK_XP * Progression.rungMul(rung) * World.xpLevelMul(of, level));
    }

    private static List<String> leveling() {
        List<String> rows = table("| To leave level | Packs of a species of that level | One level below | Two levels below |");
        for (int level : new int[]{1, 3, 5, 7, 9, 13, 21, 37}) {
            StringBuilder row = new StringBuilder("| " + level + " |");
            for (int below = 0; below < 3; below++) {
                row.append(level - below < 1 ? " - |"
                        : f(" %s |", Text.num(Math.ceil(packsFor(level, Progression.rungAtLevel(level - below)) - 1e-6))));
            }
            rows.add(row.toString());
        }
        return rows;
    }

    private static List<String> camp() {
        List<String> rows = table("| Upgrade | Per rank | Ranks | First rank | All ranks | Ranks from 20 minutes in zone 1 / 5 / 10 |");
        for (Upgrade u : Upgrade.values()) {
            rows.add(f("| %s | %s | %d | %d | %s | %d / %d / %d |", u.displayName, u.description, u.maxRank, u.cost(0),
                    Text.num(u.totalCost(u.maxRank)),
                    Progression.campRank(u, 0), Progression.campRank(u, 4), Progression.campRank(u, 9)));
        }
        return rows;
    }

    private static List<String> gear() {
        List<String> rows = table("| Zone | Armor, staff | Each costs | Its 20 levels | Army health or strength, level 0 to 20 | Army defense or penetration | Shaman's strength, penetration with the staff |");
        for (int z = 0; z < Equipment.ZONES; z++) {
            long levels = 0;
            for (int l = 1; l <= Equipment.MAX_LEVEL; l++) {
                levels += Equipment.levelPrice(z, l);
            }
            double low = Equipment.armyBonus(z, 0), high = Equipment.armyBonus(z, Equipment.MAX_LEVEL);
            rows.add(f("| %d | %s, %s | %s gold | %s gold | +%.0f%% to +%.0f%% | +%s to +%s | %s to %s |", z + 1, Equipment.ARMOR_NAMES[z],
                    Equipment.STAFF_NAMES[z],
                    Text.num(Equipment.buyPrice(z)), Text.num(levels), 100 * Equipment.shareOf(low), 100 * Equipment.shareOf(high),
                    Points.told(Equipment.pointsOf(low)), Points.told(Equipment.pointsOf(high)), hit(Equipment.staffStats(z, 0)), hit(Equipment.staffStats(z, Equipment.MAX_LEVEL))));
        }
        return rows;
    }
}
