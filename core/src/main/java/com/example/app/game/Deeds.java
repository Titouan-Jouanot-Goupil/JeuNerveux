package com.example.app.game;

import com.example.app.core.Rgb;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** What the answers of a talk do, by the words between braces of {@link Story}'s file: the Smith's work, the Trainer's fights, quests and their rewards. */
final class Deeds {

    /** What an answer does, and whether it can be done now. */
    private record Deed(BooleanSupplier may, Runnable does) {
    }

    /** The Smith makes the gear of the first zones only; the merchants sell the rest. */
    private static final int SMITH_ZONES = 2;

    private final AdventureMode mode;
    private final World w;
    private final SaveData save = SaveData.get();
    private final Map<String, Deed> named;
    /** What the answer given now has brought so far. */
    private final List<Rank.Reward> received = new ArrayList<>();

    Deeds(AdventureMode mode) {
        this.mode = mode;
        w = mode.w;
        named = Map.of(
                "raise:staff", raise(Equipment.Kind.STAFF), "raise:armor", raise(Equipment.Kind.ARMOR),
                "make:staff", make(Equipment.Kind.STAFF), "make:armor", make(Equipment.Kind.ARMOR),
                "try:warrior", sure(() -> mode.village().tryClass(ShamanClass.WARRIOR)),
                "try:hunter", sure(() -> mode.village().tryClass(ShamanClass.HUNTER)),
                "class:warrior", first(ShamanClass.WARRIOR), "class:hunter", first(ShamanClass.HUNTER),
                "gift:staff", sure(() -> gift(Equipment.Kind.STAFF)), "gift:armor", sure(() -> gift(Equipment.Kind.ARMOR)));
    }

    private static Deed sure(Runnable does) {
        return new Deed(() -> true, does);
    }

    /** The shaman's first class, free as at a hut. */
    private Deed first(ShamanClass c) {
        return new Deed(() -> save.build.shamanClass() == null, () -> Camp.chooseFirst(w, c));
    }

    static Equipment.Kind kind(String name) {
        return name.equals("staff") ? Equipment.Kind.STAFF : Equipment.Kind.ARMOR;
    }

    /** Null: no deed is written so. */
    private Deed read(String written) {
        if (named.containsKey(written)) {
            return named.get(written);
        }
        int colon = written.indexOf(':');
        String what = colon < 0 ? "" : written.substring(0, colon), which = written.substring(colon + 1);
        return switch (what) {
            case "accept" -> Quests.all().contains(which) ? sure(() -> mode.quests().accept(which)) : null;
            case "finish" -> Quests.all().contains(which) ? sure(() -> mode.quests().finish(which)) : null;
            case "gold" -> which.matches("\\d+") ? sure(() -> earn(Integer.parseInt(which), 0)) : null;
            case "essence" -> which.matches("\\d+") ? sure(() -> earn(0, Integer.parseInt(which))) : null;
            case "give" -> AnimalType.byId(which) != null ? new Deed(() -> oneOf(AnimalType.byId(which)) != null, () -> w.removeUnit(oneOf(AnimalType.byId(which)))) : null;
            case "item" -> Item.named(which) != null ? sure(() -> receive(Item.named(which))) : null;
            default -> null;
        };
    }

    boolean knows(String deed) {
        return read(deed) != null || deed.matches("[+-][a-z_0-9]+");
    }

    boolean may(String deed) {
        Deed d = read(deed);
        return d == null || d.may.getAsBoolean();
    }

    /** +word: the village remembers it; -word: it forgets it; else one of the deeds. */
    void does(String deed) {
        if (deed.startsWith("+")) {
            save.remembered.add(deed.substring(1));
        } else if (deed.startsWith("-")) {
            save.remembered.remove(deed.substring(1));
        } else if (read(deed) != null) {
            read(deed).does.run();
        }
        mode.saveRunSoon();     // the quest and what it brought, never one without the other
    }

    // ------------------------------------------------------------------ REWARDS

    private void earn(int gold, int essence) {
        w.addGold(gold);
        w.addEssence(essence);
        received(gold > 0 ? gold + " gold" : Math.round(essence * w.essenceMul) + " essence", gold > 0 ? Rank.GOLD : Rank.ESSENCE);
    }

    /** Told in the colour of what it is worth. */
    private void received(String what, Rank rank) {
        w.event("Received: " + what, rank.color());
        received.add(new Rank.Reward(what, rank));
    }

    /** All that an answer brought, once it did everything: shown together. */
    void showReceived() {
        if (!received.isEmpty()) {
            mode.showRewards(List.copyOf(received));
            received.clear();
        }
    }

    /** What that deed brings is worth, or null when it brings nothing. */
    Rank rank(String deed) {
        String what = deed.substring(0, Math.max(0, deed.indexOf(':'))), which = deed.substring(deed.indexOf(':') + 1);
        return switch (what) {
            case "gold" -> Rank.GOLD;
            case "essence" -> Rank.ESSENCE;
            case "item" -> Rank.of(Item.named(which));
            case "gift" -> Rank.ofPiece(save.equipment.zone(kind(which)));
            default -> null;
        };
    }

    private void receive(Item it) {
        if (save.items[it.ordinal()] < it.max) {
            save.items[it.ordinal()]++;
            received(it.displayName, Rank.of(it));
        } else {
            w.event("No room for more: " + it.displayName, Rgb.of(170, 175, 185));
        }
    }

    /** A level more, or the first zone's piece for who has none. */
    private void gift(Equipment.Kind k) {
        if (save.equipment.has(k) && save.equipment.nextLevelPrice(k) < 0) {
            w.event("Already at its best: " + Equipment.name(k, save.equipment.zone(k)), Rgb.of(170, 175, 185));
            return;
        }
        if (save.equipment.has(k)) {
            save.equipment.upgrade(k);
        } else {
            save.equipment.buy(k, 0);
        }
        w.applyGear(save.items);
        received(Equipment.name(k, save.equipment.zone(k)) + ", level " + save.equipment.level(k), Rank.ofPiece(save.equipment.zone(k)));
    }

    /** A living creature of that species that follows the shaman, or null. */
    Unit oneOf(AnimalType t) {
        return w.army.minions.stream().filter(u -> !u.dead && u.type == t).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ THE SMITH

    private Deed raise(Equipment.Kind k) {
        return new Deed(() -> raisePrice(k) >= 0 && save.gold >= raisePrice(k), () -> {
            save.gold -= raisePrice(k) - save.equipment.nextLevelPrice(k);
            Camp.upgradePiece(w, save, k);
        });
    }

    private Deed make(Equipment.Kind k) {
        return new Deed(() -> smithZone(k) >= 0 && save.gold >= asked(Equipment.buyPrice(smithZone(k))), () -> {
            int usual = Equipment.buyPrice(smithZone(k));
            save.gold -= asked(usual) - usual;
            Shop.buyPiece(w, save, k, smithZone(k));
        });
    }

    /** What she asks for something of that price: more from who is not trusted. */
    int asked(int usual) {
        return (int) Math.ceil(usual * mode.quests().stranger.distrust());
    }

    /** What a level more costs; -1: there is none. */
    int raisePrice(Equipment.Kind k) {
        int usual = save.equipment.nextLevelPrice(k);
        return usual < 0 ? usual : asked(usual);
    }

    /** The zone of the piece the Smith can make now: the last one the shaman has seen, if it is better than the one worn; -1, none. */
    int smithZone(Equipment.Kind k) {
        for (int z = SMITH_ZONES - 1; z >= 0; z--) {
            if (save.zoneSeen[z] && save.equipment.canBuy(k, z)) {
                return z;
            }
        }
        return -1;
    }
}
