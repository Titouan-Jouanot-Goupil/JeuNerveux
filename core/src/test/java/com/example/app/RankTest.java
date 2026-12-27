package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Rgb;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.Item;
import com.example.app.game.Person;
import com.example.app.game.Rank;
import com.example.app.game.SaveData;
import com.example.app.game.World;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What things are worth: a colour for each rank, the same wherever the thing is named. */
final class RankTest {

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app = HeadlessApp.adventure(save);
    private final World w = app.world();
    private final AdventureMode mode = (AdventureMode) w.mode;

    @Check("each rank has a colour of its own; a piece of gear from farther away is never worth less, and the last zone's alone is legendary")
    void ranks() {
        Set<Rgb> colours = new HashSet<>();
        for (Rank r : Rank.values()) {
            isTrue(r + " like no other", colours.add(r.color()));
        }
        for (int z = 1; z < Equipment.ZONES; z++) {
            isTrue("zone " + (z + 1), Rank.ofPiece(z).compareTo(Rank.ofPiece(z - 1)) >= 0);
            same("legendary", z == Equipment.ZONES - 1, Rank.ofPiece(z) == Rank.LEGENDARY);
        }
        for (Item it : Item.values()) {
            same(it.displayName, it.kind == Item.Kind.CONSUMABLE, Rank.of(it) == Rank.POTION);
        }
    }

    @Check("what a quest brings is told in the colours of its ranks: in the answers one chooses from, in the news, and all together on the screen")
    void rewards() {
        isTrue("accepted", Talking.ask(mode, Person.TRAINER, "accept:trials"));
        save.remembered.addAll(List.of("won_warrior", "won_hunter"));
        app.steps(2);
        var talk = Talking.leadTo(mode, Person.TRAINER, "finish:trials");
        same("the answers", List.of(Rank.NORMAL, Rank.NORMAL, Rank.GOLD), talk.answers().stream().map(a -> a.worth()).toList());
        talk.answer(Talking.at(talk, "gold:200"));
        isTrue("the news", w.events.stream().anyMatch(e -> e.text().equals("Received: 200 gold") && e.color().equals(Rank.GOLD.color())));
        app.steps(1);
        isTrue("on the screen: " + app.texts(), app.texts().contains("200 gold"));
        w.events.clear();
        isTrue("the friends", Talking.ask(mode, Person.ELDER, "accept:friends"));
        w.army.cap = 30;
        for (int i = 0; i < 3; i++) {
            w.addStartingMinion(AnimalType.byId("mole"));
        }
        app.steps(1);
        isTrue("handed in", Talking.ask(mode, Person.ELDER, "finish:friends"));
        isTrue("two rewards, two colours", Arrays.asList(Rank.GOLD, Rank.ESSENCE).stream().allMatch(r -> w.events.stream().anyMatch(e -> e.color().equals(r.color()))));
    }
}
