package com.example.app.game;

import com.example.app.game.bots.BotShaman;

import java.util.ArrayList;
import java.util.List;

/**
 * The Elder's riddle: one of the first zone's elites frightens the village. What it did tells which, once one has seen what each leaves around
 * its enclosure. The one quest that can be lost: after a while, a rival who beats it first has the feast, and the player a part of the reward.
 */
public final class Riddle {

    static final String QUEST = "riddle";
    private static final String SOLVED = "riddle_solved", RACE = "riddle_race", TRACE = "trace_";
    /** What an elite leaves lies this far around the middle of its enclosure (tiles): seen before it comes at the shaman. */
    static final double TRACE_TILES = 9;

    private final AdventureMode mode;
    private final World w;
    private final Quests quests;
    private final SaveData save = SaveData.get();
    private final List<AnimalType> elites = new ArrayList<>();
    private final List<int[]> enclosures = new ArrayList<>();

    Riddle(AdventureMode mode, Quests quests) {
        this.mode = mode;
        this.quests = quests;
        w = mode.w;
        int[][] spots = mode.info().eliteSpotsOf(0);
        for (int k = 0; k < spots.length; k++) {
            AnimalType elite = mode.spotEliteOf(0, k);
            if (elite != null && !elites.contains(elite) && Story.has("riddle." + elite.id + ".did")) {
                elites.add(elite);
                enclosures.add(spots[k]);
            }
        }
    }

    /** The one that did it: another in another save, the same all along one. */
    AnimalType culprit() {
        return elites.get((int) Math.floorMod(save.created / 1000, (long) elites.size()));
    }

    /** What it did in the village, in the Elder's words. */
    String did() {
        return Story.text("riddle." + culprit().id + ".did");
    }

    /** Minutes of play before a rival can be first, all of them while the quest is not accepted; 0: one can be from now on. */
    int minutesLeft() {
        double played = quests.stage(QUEST) == Quests.Stage.NEW ? 0 : (save.calendar - save.quests.since(QUEST)) / 60;
        return (int) Math.max(0, Math.ceil(Story.number("quest.riddle.minutes") - played));
    }

    /** That only the first shaman has it, and what the others do about it; empty when there is nobody else. */
    String once() {
        return w.bots.isEmpty() ? "" : Story.text(minutesLeft() > 0 ? "quest.riddle.once" : "quest.riddle.race");
    }

    private boolean goesOn() {
        return quests.stage(QUEST) == Quests.Stage.OPEN;
    }

    /** What lies around an enclosure is seen when the shaman comes near. */
    void update() {
        if (!goesOn() || w.player == null || w.player.dead) {
            return;
        }
        if (!w.bots.isEmpty() && minutesLeft() == 0 && quests.remember(RACE)) {
            mode.bannerAfter(Quests.name(QUEST), Story.text("quest.riddle.others"), 6);
        }
        for (int i = 0; i < enclosures.size(); i++) {
            int[] at = enclosures.get(i);
            boolean near = w.player.distanceTo((at[0] + 0.5) * w.ts, (at[1] + 0.5) * w.ts) < TRACE_TILES * w.ts;
            if (near && quests.remember(TRACE + elites.get(i).id)) {
                mode.bannerAfter("A trace", trace(i), 7);
            }
        }
    }

    private String trace(int i) {
        return Story.text("riddle." + elites.get(i).id + ".trace");
    }

    /** What the village tells, then what was seen around the enclosures. */
    List<String> notes() {
        List<String> notes = new ArrayList<>(List.of(did()));
        for (int i = 0; i < elites.size(); i++) {
            if (save.remembered.contains(TRACE + elites.get(i).id)) {
                notes.add(elites.get(i).displayName + ": " + trace(i));
            }
        }
        return notes;
    }

    /** The enclosures nobody looked at yet; all of them again once each was seen, to choose one. */
    List<double[]> enclosuresLeft() {
        List<double[]> left = new ArrayList<>(), all = new ArrayList<>();
        for (int i = 0; i < enclosures.size(); i++) {
            double[] at = {(enclosures.get(i)[0] + 0.5) * w.ts, (enclosures.get(i)[1] + 0.5) * w.ts};
            all.add(at);
            if (!save.remembered.contains(TRACE + elites.get(i).id)) {
                left.add(at);
            }
        }
        return left.isEmpty() ? all : left;
    }

    /** The player's side beat that one: the village can sleep, or it was not that one. */
    void beaten(AnimalType elite) {
        if (!goesOn() || !elites.contains(elite)) {
            return;
        }
        if (elite == culprit()) {
            quests.remember(SOLVED);
        } else {
            mode.bannerAfter("The " + elite.displayName + " falls", Story.text("riddle.wrong"), 5);
        }
    }

    /** A rival beat that one: an ally who beats the right one, wherever the player is, did it for both; another may take the quest. */
    void beatenBy(BotShaman rival, AnimalType elite) {
        if (w.diplomacy.allied(rival.team, Unit.TEAM_PLAYER)) {
            if (elite == culprit()) {
                beaten(elite);      // another one says nothing: the player was not there
            }
        } else if (goesOn() && elite == culprit() && minutesLeft() == 0) {
            quests.lose(QUEST, rival.name + " beat the " + elite.displayName + " first");
        }
    }
}
