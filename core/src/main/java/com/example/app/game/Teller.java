package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Lang;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the words of the story's file mean in the game: the conditions between brackets ("beat:1") and what fills a text in ("{staff}"). A
 * word alone is one the people remember. What an answer does is in {@link Deeds}.
 */
final class Teller {

    private static final Pattern HOLE = Pattern.compile("\\{([^}]*)\\}"), WORD = Pattern.compile("[a-z_0-9]+");

    private final AdventureMode mode;
    private final World w;
    private final SaveData save = SaveData.get();
    final Deeds deeds;
    private final Map<String, Supplier<String>> holes;

    Teller(AdventureMode mode) {
        this.mode = mode;
        w = mode.w;
        deeds = new Deeds(mode);
        holes = Map.of(
                "stranger", () -> mode.quests().stranger.name(), "stranger_says", () -> mode.quests().stranger.says(),
                "staff", () -> worn(Equipment.Kind.STAFF), "armor", () -> worn(Equipment.Kind.ARMOR),
                "raise:staff", () -> level(Equipment.Kind.STAFF),
                "raise:armor", () -> level(Equipment.Kind.ARMOR),
                "make:staff", () -> made(Equipment.Kind.STAFF), "make:armor", () -> made(Equipment.Kind.ARMOR),
                "riddle", () -> mode.quests().riddle.did(), "minutes", () -> String.valueOf(mode.quests().riddle.minutesLeft()));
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
            case "worn" -> save.equipment.has(Deeds.kind(which));
            case "made" -> deeds.smithZone(Deeds.kind(which)) >= 0;
            case "with" -> deeds.oneOf(AnimalType.byId(which)) != null;
            case "quest" -> mode.quests().stage(which.substring(0, which.indexOf(':'))).name().equalsIgnoreCase(which.substring(which.indexOf(':') + 1));
            case "over" -> List.of(Quests.Stage.DONE, Quests.Stage.LOST).contains(mode.quests().stage(which));
            default -> switch (which) {
                case "rivals" -> !w.bots.isEmpty();
                case "merciless" -> mode.quests().stranger.merciless();
                default -> save.remembered.contains(which);
            };
        };
    }

    boolean knowsCondition(String condition) {
        String c = condition.startsWith("!") ? condition.substring(1) : condition;
        return WORD.matcher(c).matches() || c.startsWith("with:") && AnimalType.byId(c.substring(5)) != null || c.matches("beat:([1-9]|10)|class:(none|warrior|hunter)|(worn|made):(staff|armor)|quest:(" + String.join("|", Quests.all())
                + "):(new|open|ready|done|lost)|over:(" + String.join("|", Quests.all()) + ")");
    }

    // ------------------------------------------------------------------ WHAT FILLS A TEXT IN

    /** The text with its holes filled in: {staff}, {raise:staff}, {key:TALK}... An unknown one stays as it is written. */
    String fill(String text) {
        Matcher m = HOLE.matcher(text);
        StringBuffer told = new StringBuffer();       // the only way Android before 14 has
        while (m.find()) {
            m.appendReplacement(told, Matcher.quoteReplacement(Lang.tell(filled(m.group(1), m.group()))));
        }
        return Lang.asIs(m.appendTail(told).toString());
    }

    private String filled(String hole, String written) {
        if (hole.startsWith("key:")) {
            return w.host.input.name(Action.valueOf(hole.substring(4)));
        }
        if (hole.startsWith("boss:")) {
            return AnimalType.bossOfZone(Integer.parseInt(hole.substring(5)) - 1).displayName;
        }
        if (hole.startsWith("count:")) {
            return mode.quests().counted(hole.substring(6));
        }
        return holes.containsKey(hole) ? holes.get(hole).get() : written;
    }

    private String worn(Equipment.Kind k) {
        Equipment e = save.equipment;
        return e.has(k) ? Equipment.name(k, e.zone(k)) + ", level " + e.level(k) : "none";
    }

    /** What a level more of it costs. */
    private String level(Equipment.Kind k) {
        int gold = deeds.raisePrice(k);
        return !save.equipment.has(k) ? "once you have one" : gold < 0 ? "as good as it gets" : gold + " gold";
    }

    private String made(Equipment.Kind k) {
        int z = deeds.smithZone(k);
        return z < 0 ? "nothing better from me" : Equipment.name(k, z) + ", " + deeds.asked(Equipment.buyPrice(z)) + " gold";
    }
}
