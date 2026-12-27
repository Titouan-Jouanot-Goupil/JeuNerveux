package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.core.UiFile;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Item;
import com.example.app.game.Power;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.Uses;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What one drinks, uses up or calls out is explained: in the guide, over its place on the screen, and a potion the first time. */
final class UsesTest {

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app;
    private final World w;

    UsesTest() {
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        app.villageAway();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
    }

    @Check("the guide explains the potion, every item and ability called out, and every power: what it does, how one has it, its key")
    void allExplained() {
        app.press(Keys.VK_ESCAPE);
        app.clickOn("Guide");
        app.clickOn("Potions");       // it opens on the page read last
        String guide = app.texts();
        app.clickOn("Powers");
        guide = (guide + app.texts()).replaceAll(" -?\\d+ -?\\d+\n", " ");
        List<Uses.Use> all = new ArrayList<>(Uses.carried(app.keyH));
        all.addAll(Uses.powers(app.keyH));
        same("a potion, three items, three abilities, the powers", 1 + Item.SLOTS + 3 + Power.values().length, all.size());
        for (Uses.Use use : all) {
            for (String told : List.of(use.name(), use.does(), use.how())) {
                isTrue(told, guide.contains(told));
                isTrue("no hole: " + told, !told.contains("{") && !told.startsWith("use."));
            }
        }
        isTrue("the key of a power", guide.contains("Key X."));
        isTrue("in numbers: " + all.get(0).does(), all.get(0).does().contains("25%") && all.get(0).does().contains("30 seconds"));
    }

    @Check("the mouse over an item or an ability says what it does, unless its rule says never; a finger does not")
    void overItsPlace() {
        String bell = Item.TAMING_BELL.description, cry = "strike 50% harder";
        app.mouseH.moveTo(384, 536);
        isTrue("the second ability", app.texts().contains(cry) && !app.texts().contains(bell));
        app.mouseH.moveTo(214, 540);
        isTrue("the second item", app.texts().contains(bell) && !app.texts().contains(cry));
        try {
            UiFile.apply(Map.of("show.hud_explain", "never"));
            isTrue("never", !app.texts().contains(bell));
        } finally {
            UiFile.apply(Map.of());
        }
        app.keyH.touch = true;
        isTrue("a finger left there", !app.texts().contains(bell));
    }

    /** A boss falls beside the player: it leaves potions. */
    private String potionsFall() {
        Unit boss = new Unit(AnimalType.bossOfZone(0), Unit.TEAM_WILD, w.ts);
        boss.setPosition(w.player.x + 6 * w.ts, w.player.y);
        w.addUnit(boss);
        app.steps(1);
        w.pickups.clear();
        w.damage(boss, 2 * boss.maxToughness(), w.player);
        app.steps(1);
        isTrue("potions", !w.pickups.isEmpty());
        StringBuilder told = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            app.steps(30);
            told.append(app.texts());
        }
        return told.toString();
    }

    @Check("the first potion of a save is explained on the screen, the next ones are not, nor after the game is left")
    void theFirstPotion() {
        String how = "Walk over it: +25% health";
        isTrue("the first", potionsFall().contains(how));
        isTrue("not twice", !potionsFall().contains(how));
        ((AdventureMode) w.mode).saveRun();
        isTrue("kept in the save", SaveData.peek(3).toldOfPotions);
    }
}
