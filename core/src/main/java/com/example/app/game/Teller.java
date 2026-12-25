package com.example.app.game;

import com.example.app.core.Action;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the words between brackets and braces of the story's file mean in the game: conditions ("beat:1"), what an answer does
 * ("raise:staff"), and what fills a text in ("{staff}"). A word alone is one the people remember.
 */
final class Teller {

    /** What an answer does, and whether it can be done now. */
    private record Deed(BooleanSupplier may, Runnable does) {
    }

    private static final Pattern HOLE = Pattern.compile("\\{([^}]*)\\}"), WORD = Pattern.compile("[a-z_0-9]+");
    /** The Smith makes the gear of the first zones only; the merchants sell the rest. */
    private static final int SMITH_ZONES = 2;

    private final AdventureMode mode;
    private final World w;
    private final SaveData save = SaveData.get();
    private final Map<String, Deed> deeds;
    private final Map<String, Supplier<String>> holes;

    Teller(AdventureMode mode) {
        this.mode = mode;
        w = mode.w;
        deeds = Map.of(
                "raise:staff", raise(Equipment.Kind.STAFF), "raise:armor", raise(Equipment.Kind.ARMOR),
                "make:staff", make(Equipment.Kind.STAFF), "make:armor", make(Equipment.Kind.ARMOR),
                "try:warrior", new Deed(() -> true, () -> mode.village().tryClass(ShamanClass.WARRIOR)),
                "try:hunter", new Deed(() -> true, () -> mode.village().tryClass(ShamanClass.HUNTER)));
        holes = Map.of(
                "staff", () -> worn(Equipment.Kind.STAFF), "armor", () -> worn(Equipment.Kind.ARMOR),
                "raise:staff", () -> price(save.equipment.nextLevelPrice(Equipment.Kind.STAFF)),
                "raise:armor", () -> price(save.equipment.nextLevelPrice(Equipment.Kind.ARMOR)),
                "make:staff", () -> made(Equipment.Kind.STAFF), "make:armor", () -> made(Equipment.Kind.ARMOR));
    }

    // ------------------------------------------------------------------ CONDITIONS

    boolean hold(List<String> conditions) {
        return conditions.stream().allMatch(this::holds);
    }

    /** One condition; a ! before it turns it round. */
    private boolean holds(String condition) {
        if (condition.startsWith("!")) {
            return !holds(condition.substring(1));
        }
        int colon = condition.indexOf(':');
        String what = colon < 0 ? "" : condition.substring(0, colon), which = condition.substring(colon + 1);
        return switch (what) {
            case "beat" -> save.bossDefeated[Integer.parseInt(which) - 1];
            case "class" -> which.equals("none") ? save.build.shamanClass() == null : save.build.shamanClass() == ShamanClass.named(which.toUpperCase(Locale.ROOT));
            case "worn" -> save.equipment.has(kind(which));
            case "made" -> smithZone(kind(which)) >= 0;
            default -> which.equals("rivals") ? !w.bots.isEmpty() : save.remembered.contains(which);
        };
    }

    boolean knowsCondition(String condition) {
        String c = condition.startsWith("!") ? condition.substring(1) : condition;
        return WORD.matcher(c).matches() || c.matches("beat:([1-9]|10)|class:(none|warrior|hunter)|(worn|made):(staff|armor)");
    }

    // ------------------------------------------------------------------ DEEDS

    boolean may(String deed) {
        return !deeds.containsKey(deed) || deeds.get(deed).may.getAsBoolean();
    }

    /** +word: they remember it; -word: they forget it; else one of the deeds. */
    void does(String deed) {
        if (deed.startsWith("+")) {
            save.remembered.add(deed.substring(1));
        } else if (deed.startsWith("-")) {
            save.remembered.remove(deed.substring(1));
        } else {
            deeds.get(deed).does.run();
        }
        save.saveSoon();
    }

    boolean knowsDeed(String deed) {
        return deeds.containsKey(deed) || deed.matches("[+-][a-z_0-9]+");
    }

    // ------------------------------------------------------------------ THE SMITH

    private static Equipment.Kind kind(String name) {
        return name.equals("staff") ? Equipment.Kind.STAFF : Equipment.Kind.ARMOR;
    }

    private Deed raise(Equipment.Kind k) {
        return new Deed(() -> {
            int price = save.equipment.nextLevelPrice(k);
            return price >= 0 && save.gold >= price;
        }, () -> Camp.upgradePiece(w, save, k));
    }

    private Deed make(Equipment.Kind k) {
        return new Deed(() -> smithZone(k) >= 0 && save.gold >= Equipment.buyPrice(smithZone(k)), () -> Shop.buyPiece(w, save, k, smithZone(k)));
    }

    /** The zone of the piece the Smith can make now: the last one the shaman has seen, if it is better than the one worn; -1, none. */
    private int smithZone(Equipment.Kind k) {
        for (int z = SMITH_ZONES - 1; z >= 0; z--) {
            if (save.zoneSeen[z] && save.equipment.canBuy(k, z)) {
                return z;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ WHAT FILLS A TEXT IN

    /** The text with its holes filled in: {staff}, {raise:staff}, {key:TALK}... An unknown one stays as it is written. */
    String fill(String text) {
        Matcher m = HOLE.matcher(text);
        return m.replaceAll(found -> Matcher.quoteReplacement(filled(found.group(1), found.group())));
    }

    private String filled(String hole, String written) {
        if (hole.startsWith("key:")) {
            return w.host.input.name(Action.valueOf(hole.substring(4)));
        }
        if (hole.startsWith("boss:")) {
            return AnimalType.bossOfZone(Integer.parseInt(hole.substring(5)) - 1).displayName;
        }
        return holes.containsKey(hole) ? holes.get(hole).get() : written;
    }

    private String worn(Equipment.Kind k) {
        Equipment e = save.equipment;
        return e.has(k) ? Equipment.name(k, e.zone(k)) + ", level " + e.level(k) : "none";
    }

    private static String price(int gold) {
        return gold < 0 ? "as good as it gets" : gold + " gold";
    }

    private String made(Equipment.Kind k) {
        int z = smithZone(k);
        return z < 0 ? "nothing better from me" : Equipment.name(k, z) + ", " + price(Equipment.buyPrice(z));
    }
}
