package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.UiFile;

import java.util.Locale;

/** What something earned is worth, or what it is for: a colour for each, wherever its name is written. */
public enum Rank {
    NORMAL("rank_normal", Rgb.of(205, 210, 220)),
    RARE("rank_rare", Rgb.of(95, 165, 255)),
    EPIC("rank_epic", Rgb.of(190, 120, 255)),
    LEGENDARY("rank_legendary", Rgb.of(255, 150, 50)),
    /** Drunk or used up. */
    POTION("rank_potion", Rgb.of(255, 115, 150)),
    /** Called out in a fight. */
    POWER("rank_power", Rgb.of(70, 230, 190)),
    GOLD("gold", Palette.GOLD),
    ESSENCE("essence", Rgb.of(140, 220, 255));

    private final String key;
    private final Rgb usual;

    Rank(String key, Rgb usual) {
        this.key = "color." + key;
        this.usual = usual;
    }

    public Rgb color() {
        return UiFile.color(key, usual);
    }

    public String displayName() {
        return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
    }

    /** An armor's or a staff's, by the zone (0-based) it comes from: the farther, the rarer, the dragon's alone at the top. */
    public static Rank ofPiece(int zone) {
        return zone < 3 ? NORMAL : zone < 6 ? RARE : zone < Equipment.ZONES - 1 ? EPIC : LEGENDARY;
    }

    public static Rank of(Item it) {
        return switch (it) {
            case HEALING_DRAUGHT, TAMING_BELL, CALMING_INCENSE -> POTION;
            case ROOST_CHART -> NORMAL;
            case SPIRIT_LANTERN, SWIFT_SANDALS -> RARE;
            case WIND_FEATHERS -> EPIC;
        };
    }

    /** Something received, in words. */
    public record Reward(String text, Rank rank) {
    }
}
