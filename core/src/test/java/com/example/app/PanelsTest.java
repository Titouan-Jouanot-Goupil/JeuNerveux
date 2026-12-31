package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.screen.HeroPanel;
import com.example.app.screen.LeaderboardPanel;
import com.example.app.world.WorldInfo;

import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The panels over a run: everything they hold is on the screen, in the order they promise. */
final class PanelsTest {

    /** The lowest a card may reach in the heroes' panel, whose foot tells the keys. */
    private static final int FOOT = (576 + 560) / 2 - 30;

    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;

    PanelsTest() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.count", "2");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
    }

    @Check("every species of every zone has its card in the heroes' panel, whole and above the panel's foot")
    void heroCards() throws ReflectiveOperationException {
        for (AnimalType t : AnimalType.BY_ZONE) {
            w.discoverType(t);
        }
        for (int z = 0; z < Progression.ZONES; z++) {
            int zone = z;
            var page = HeroPanel.class.getDeclaredField("page");
            page.setAccessible(true);
            page.set(null, z);
            Drawn drawn = new Drawn();
            HeroPanel.draw(app, drawn.gfx, w);
            List<int[]> cards = drawn.calls.stream().filter(c -> c.startsWith("fillRoundRect ") && c.endsWith(" 10 10")).map(PanelsTest::numbers).filter(r -> r[3] > 60 && r[3] < 100).toList();
            same("cards of zone " + (z + 1), AnimalType.BY_ZONE.stream().filter(t -> t.zone == zone).count(), (long) cards.size());
            for (int[] card : cards) {
                isTrue("zone " + (zone + 1) + ", a card down to " + (card[1] + card[3]), card[1] + card[3] <= FOOT && card[0] >= 0 && card[0] + card[2] <= app.screenWidth);
            }
        }
    }

    private static int[] numbers(String call) {
        return java.util.Arrays.stream(call.substring(call.indexOf(' ') + 1).split(" ")).mapToInt(Integer::parseInt).toArray();
    }

    @Check("the leaderboard sorts the shamans by power alone, whatever their bosses and levels")
    void byPower() {
        w.bots.get(0).bossBeaten[0] = w.bots.get(0).bossBeaten[1] = true;
        w.addStartingMinion(AnimalType.BEAR);
        isTrue("the player is the strongest", w.diplomacy.fullPower(0) > w.bots.get(0).power());
        Drawn drawn = new Drawn();
        LeaderboardPanel.draw(app, drawn.gfx, w);
        List<String> said = drawn.calls.stream().filter(c -> c.startsWith("drawString ")).map(c -> c.substring(11)).toList();
        isTrue("it says so", said.stream().anyMatch(s -> s.startsWith("Ranked by power ")));
        String first = said.stream().filter(s -> s.startsWith("You ") || s.startsWith(w.bots.get(0).name + " ")).findFirst().orElseThrow();
        isTrue("the first is " + first, first.startsWith("You "));
    }

    @Check("the gate that the Old Grey Badger guards is an achievement for who opens it, not when a rival does")
    void badgerGate() {
        HeadlessApp.noAchievements();
        AnimalType badger = AnimalType.byId("old_badger");
        WorldInfo.Gate gate = mode.info().sideGates().get(mode.guardSpot(0, badger)[0]);
        mode.keys().open(mode.info().gates.get(0), null);
        isTrue("another gate", !Achievements.get().has(Achievements.Id.BADGER_GATE));
        mode.keys().open(gate, w.bots.get(0));
        isTrue("a rival", !Achievements.get().has(Achievements.Id.BADGER_GATE));
        mode.keys().open(gate, null);
        isTrue("the player", Achievements.get().has(Achievements.Id.BADGER_GATE));
    }
}
