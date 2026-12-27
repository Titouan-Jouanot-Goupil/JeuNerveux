package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Input;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** What the player drinks, uses up or calls out, explained: potions, items, abilities, powers. The words are in {@link Story}. */
public final class Uses {

    private static final Action[] ITEM_KEYS = {Action.ITEM_1, Action.ITEM_2, Action.ITEM_3},
            ABILITY_KEYS = {Action.RALLY, Action.WAR_CRY, Action.SPIRIT_BOLT};
    private static final String[] ABILITIES = {"rally", "war_cry", "spirit_bolt"};
    private static final int CARD_W = 300, LINE = 15;

    /** How a thing is drawn, its middle there. */
    public interface Picture {
        void draw(Gfx g, int cx, int cy, Rgb color);
    }

    /** One of them: its name, what it does, and how one has it and calls it out. */
    public record Use(String name, String does, String how, Rgb color, Picture picture) {
    }

    private Uses() {
    }

    /** The potion, the items and the abilities, as the guide shows them. The keys are those of these controls. */
    public static List<Use> carried(Input in) {
        List<Use> all = new ArrayList<>();
        all.add(potion());
        IntStream.range(0, Item.SLOTS).forEach(slot -> all.add(item(in, slot)));
        IntStream.range(0, Abilities.COUNT).forEach(i -> all.add(ability(in, i)));
        return all;
    }

    /** Every power there is. */
    public static List<Use> powers(Input in) {
        return Arrays.stream(Power.values()).map(p -> power(in, p)).toList();
    }

    private static Use potion() {
        return new Use(Story.text("use.potion.name"), Story.text("use.potion.does", percent(Pickup.SELF_HEAL), whole(Pickup.LIFETIME)),
                Story.text("use.potion.how"), Rank.POTION.color(), (g, x, y, c) -> PickupRenderer.flask(g, x, y + 11));
    }

    /** The potion in a few words, for the first one there is. */
    static String potionShort() {
        return Story.text("use.potion.short", percent(Pickup.SELF_HEAL));
    }

    static Use item(Input in, int slot) {
        Item it = Item.ofSlot(slot);
        return new Use(it.displayName, it.description + ".", Story.text("use.item.how", key(in, ITEM_KEYS[slot]), whole(it.max)), Hud.ITEM_COLORS[slot],
                (g, x, y, c) -> Hud.itemIcon(g, slot, x, y, c));
    }

    static Use ability(Input in, int i) {
        String does = switch (i) {
            case Abilities.RALLY -> Story.text("use.rally.does", percent(Abilities.RALLY_ARMY_HEAL), percent(Abilities.RALLY_SELF_HEAL));
            case Abilities.WAR_CRY -> Story.text("use.war_cry.does", percent(Abilities.WAR_CRY_DMG - 1), percent(Abilities.WAR_CRY_SPEED - 1),
                    whole(Abilities.WAR_CRY_TIME));
            default -> Story.text("use.spirit_bolt.does", whole(Abilities.BOLT_RADIUS_TILES), percent(Abilities.BOLT_SHAMAN_HP_SHARE));
        };
        return new Use(Abilities.NAMES[i], does, Story.text("use." + ABILITIES[i] + ".how", key(in, ABILITY_KEYS[i]), whole(Abilities.COOLDOWN[i])),
                Ui.ABILITIES[i], (g, x, y, c) -> Hud.abilityIcon(g, i, x, y, c));
    }

    static Use power(Input in, Power p) {
        String teachers = IntStream.range(0, Power.TEACHERS).mapToObj(zone -> AnimalType.bossOfZone(zone).displayName).collect(Collectors.joining(", "));
        return new Use(p.displayName(), p.does(), Story.text("use.power.how", p.of.displayName, teachers, key(in, Action.POWER), whole(p.seconds()),
                whole(p.recharge())), p.color, (g, x, y, c) -> PowerIcon.draw(g, p, x, y, c));
    }

    /** The control of an action; on a touch screen a button that carries its picture. */
    private static String key(Input in, Action a) {
        return in.touch ? Story.text("use.touch") : Story.text("use.key", in.name(a));
    }

    private static String percent(double share) {
        return Math.round(100 * share) + "%";
    }

    private static String whole(double n) {
        return String.valueOf(Math.round(n));
    }

    /** What the slot under the mouse holds, in a card over it, that stays on the screen. */
    static void card(Gfx g, World w, Use use, int cx, int slotY) {
        List<String> does = Ui.wrap(g, use.does, TextStyle.SMALL, CARD_W - 24), how = Ui.wrap(g, use.how, TextStyle.SMALL, CARD_W - 24);
        int h = 42 + (does.size() + how.size()) * LINE;
        int x = Math.max(8, Math.min(w.host.screenWidth - CARD_W - 8, cx - CARD_W / 2)), y = slotY - h - 20;
        Ui.panel(g, x, y, CARD_W, h, Ui.PANEL);
        Ui.text(g, use.name, x + 12, y + 22, TextStyle.BODY_BOLD, use.color);
        int line = y + 40;
        for (String text : does) {
            Ui.text(g, text, x + 12, line, TextStyle.SMALL, Ui.TEXT);
            line += LINE;
        }
        for (String text : how) {
            Ui.text(g, text, x + 12, line, TextStyle.SMALL, Ui.MUTED);
            line += LINE;
        }
    }
}
