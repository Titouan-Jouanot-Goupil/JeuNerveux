package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Camp;
import com.example.app.game.Equipment;
import com.example.app.game.Equipment.Kind;
import com.example.app.game.Item;
import com.example.app.game.Merchants;
import com.example.app.game.SaveData;
import com.example.app.game.Shop;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** What gold and Spirit Essence buy, and what it costs. */
final class GoldTest {

    private final SaveData save = SaveData.create(4);
    private final World w;

    GoldTest() {
        save.bots.setProperty("bots.count", "0");
        w = HeadlessApp.adventure(save).world();
    }

    @Check("everything the merchants sell is paid, once, up to the last one there is room for, and never without the gold")
    void items() {
        for (Item it : Item.values()) {
            int most = it.kind == Item.Kind.INSTANT ? 1 : it.max;
            for (int n = 0; n < most; n++) {
                int price = save.price(it);
                isTrue(it + " has a price", price > 0);
                save.gold = price - 1;
                isTrue(it + " one coin short", !Shop.buy(w, save, it));
                same(it + " nothing taken", (double) price - 1, save.gold);
                save.gold = price + 5;
                isTrue(it + " bought", Shop.buy(w, save, it));
                same(it + " paid", 5.0, save.gold);
                same(it + " owned", it.kind == Item.Kind.INSTANT ? 0 : n + 1, save.count(it));
            }
            save.gold = 1e9;
            isTrue(it + " no room for one more", !Shop.buy(w, save, it));
            same(it + " nothing taken", 1e9, save.gold);
        }
        same("the chart shows every roost", Merchants.ALL_SEEN, save.roostSeen);
    }

    @Check("99 of each potion are carried, and found again in the save")
    void ninetyNine() {
        for (int slot = 0; slot < Item.SLOTS; slot++) {
            Item it = Item.ofSlot(slot);
            save.items[it.ordinal()] = 98;
            save.gold = save.price(it);
            isTrue(it + " the last one bought", Shop.buy(w, save, it));
        }
        save.save();
        SaveData again = SaveData.select(4);
        for (int slot = 0; slot < Item.SLOTS; slot++) {
            same(Item.ofSlot(slot) + " kept", 99, again.count(Item.ofSlot(slot)));
        }
    }

    @Check("an armor or a staff is paid when bought and at each of its 20 levels, dearer each time")
    void pieces() {
        for (Kind k : Kind.values()) {
            save.gold = Equipment.buyPrice(2) - 1;
            isTrue(k + " one coin short", !Shop.buyPiece(w, save, k, 2) && !save.equipment.has(k));
            save.gold += 1;
            isTrue(k + " bought", Shop.buyPiece(w, save, k, 2));
            same(k + " paid", 0.0, save.gold);
            int before = 0;
            for (int level = 1; level <= Equipment.MAX_LEVEL; level++) {
                int price = save.equipment.nextLevelPrice(k);
                isTrue(k + " level " + level + " dearer than the one before", price > before);
                before = price;
                save.gold = price - 1;
                isTrue("one coin short", !Camp.upgradePiece(w, save, k));
                save.gold = price;
                isTrue("raised", Camp.upgradePiece(w, save, k));
                same("paid", 0.0, save.gold);
                same("level", level, save.equipment.level(k));
            }
            save.gold = 1e9;
            isTrue(k + " no level above the last", !Camp.upgradePiece(w, save, k));
            isTrue(k + " of an earlier zone is not for sale", !Shop.buyPiece(w, save, k, 1));
            same("nothing taken", 1e9, save.gold);
        }
    }

    @Check("a zone's piece is a bit better new than the one of the zone before at its last level, up to twice as strong an army")
    void betterEachZone() {
        for (int z = 1; z < Equipment.ZONES; z++) {
            isTrue("army, zone " + (z + 1), Equipment.armyBonus(z, 0) > Equipment.armyBonus(z - 1, Equipment.MAX_LEVEL));
            isTrue("staff, zone " + (z + 1), Equipment.staffForce(z, 0) > Equipment.staffForce(z - 1, Equipment.MAX_LEVEL));
        }
        near("the last", 1, Equipment.armyBonus(Equipment.ZONES - 1, Equipment.MAX_LEVEL), 1e-9);
    }

    @Check("a piece is worn as soon as it is bought: the armor for the army's health and twice that for the shaman's, the staff for their blows")
    void worn() {
        Unit m = w.addStartingMinion(AnimalType.WOLF);
        double army = m.maxToughness(), blow = m.force(), shaman = w.player.maxToughness();
        save.gold = 1e9;
        isTrue("armor", Shop.buyPiece(w, save, Kind.ARMOR, 1));
        near("the army", army * 1.12, m.maxToughness(), army * 1e-9);
        near("the shaman", shaman * 1.24, w.player.maxToughness(), shaman * 1e-9);
        near("blows as before", blow, m.force(), blow * 1e-9);
        isTrue("staff", Shop.buyPiece(w, save, Kind.STAFF, 1));
        near("the army's blows", blow * 1.12, m.force(), blow * 1e-9);
        near("the shaman's", AdventureMode.SHAMAN_DMG + Equipment.staffForce(1, 0), w.player.force(), 1e-6);
    }

    @Check("a rank of the camp is paid with Spirit Essence, dearer each time, and never without enough")
    void ranks() {
        for (Upgrade u : Upgrade.values()) {
            int before = 0;
            for (int rank = 0; rank < u.maxRank; rank++) {
                int cost = u.cost(rank);
                isTrue(u + " rank " + (rank + 1) + " no cheaper", cost >= before && cost > 0);
                before = cost;
                save.essence = cost - 1;
                isTrue(u + " one short", !Camp.buyRank(save, u, null));
                save.essence = cost;
                isTrue(u + " bought", Camp.buyRank(save, u, null));
                same(u + " paid", 0, save.essence);
                same(u + " rank", rank + 1, save.rank(u));
            }
            save.essence = 1_000_000_000;
            isTrue(u + " has a last rank", !Camp.buyRank(save, u, null));
        }
    }
}
