package com.example.app.tools;

import com.example.app.core.Text;
import com.example.app.game.AnimalType;
import com.example.app.game.Points;
import com.example.app.game.Stats;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Every species as the game loads it (the creature designer's Check): its rung, level, wild and army stats, pack and spawn weight,
 * then what looks wrong (escort or summon ids that do not exist). Reads another species file with {@code
 * -Djn.creatures=<file>}; a file the game cannot read prints why and exits with 1.
 * <pre>
 *   java -Djn.creatures=my.csv -cp TheDarkCultsHope-x.y.z.jar com.example.app.tools.SpeciesReport
 * </pre>
 */
public final class SpeciesReport {

    private SpeciesReport() {
    }

    public static void main(String[] args) {
        AnimalType[] all;
        try {
            all = AnimalType.values();
        } catch (Throwable e) {
            Throwable c = e;
            while (c.getCause() != null) {
                c = c.getCause();
            }
            System.out.println("WARNING: the game cannot read the species file: " + c);
            System.exit(1);
            return;
        }
        System.out.printf(Locale.ROOT, "%-18s %-8s %-6s %5s %5s  %-23s  %-23s %6s %4s%n",
                "id", "kind", "zones", "rung", "level", "wild hp  def  str  pen", "army hp  def  str  pen", "pack", "wt");
        Set<String> ids = new HashSet<>();
        int warnings = 0;
        for (AnimalType t : all) {
            ids.add(t.id);
        }
        for (AnimalType t : all) {
            StringBuilder z = new StringBuilder();
            for (int k : t.zones) {
                z.append(z.length() == 0 ? "" : "|").append(k);
            }
            System.out.printf(Locale.ROOT, "%-18s %-8s %-6s %5.1f %5d  %-23s  %-23s %6s %4d%n",
                    t.id, t.kind.name().toLowerCase(Locale.ROOT), z, t.rung, t.level(), told(t.wildStats()), told(t.tamedStats()),
                    t.packMin + "-" + t.packMax, t.weight);
        }
        for (AnimalType t : all) {
            for (String ref : new String[]{t.baseId, t.summonId}) {
                if (ref != null && !ref.isBlank() && !ids.contains(ref)) {
                    System.out.println("WARNING: " + t.id + " names " + ref + ", which is no species");
                    warnings++;
                }
            }
            if (t.toughness <= 0 || t.force <= 0 || Double.isNaN(t.toughness) || Double.isNaN(t.force)) {
                System.out.println("WARNING: " + t.id + " has no health or damage");
                warnings++;
            }
        }
        if (ids.size() != all.length) {
            System.out.println("WARNING: " + (all.length - ids.size()) + " species share an id with another");
            warnings++;
        }
        System.out.println(all.length + " species, " + warnings + " warnings");
    }

    private static String told(Stats s) {
        return String.format(Locale.ROOT, "%7s %4s %4s %4s", Text.num(s.health()), Points.told(s.defense()), Stats.told(s.strength()), Points.told(s.penetration()));
    }
}
