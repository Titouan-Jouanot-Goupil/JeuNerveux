package com.example.app.game;

import com.example.app.core.TextStyle;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The Keeper's rabbit that ran away: it waits somewhere in the first zone, follows whoever comes near, and goes back to its pen. Nobody can
 * hurt it: it is no creature of the fights.
 */
public final class LostPet {

    static final String QUEST = "button";
    private static final String FOUND = "button_found", HOME = "button_home", MET = "met_keeper";
    static final AnimalType TYPE = AnimalType.byId("rabbit");
    /** It hides this far from the village (tiles), sees a shaman from this near, and is home this near to its pen. */
    static final double AWAY_TILES = 24, SEES_TILES = 3, HOME_TILES = 4;
    /** It stays this far behind (tiles), a step of its way each tenth of a tile; farther than that, it is brought along. */
    private static final double BEHIND_TILES = 1.4, STEP_TILES = 0.1, FAR_TILES = 20;

    private final AdventureMode mode;
    private final World w;
    private final SaveData save = SaveData.get();
    private double x, y;
    private boolean placed, left, moves;
    /** Where the shaman walked, the oldest first: it takes the same way, around the same rocks. */
    private final Deque<double[]> trail = new ArrayDeque<>();

    LostPet(AdventureMode mode) {
        this.mode = mode;
        w = mode.w;
        if (save.quests.state(QUEST) == QuestLog.State.OPEN) {
            runAway();
        }
    }

    /** Somewhere in the first zone, the same place all along a save. */
    void runAway() {
        long dice = save.created / 1000;
        for (int turn = 0; turn < 16 && !placed; turn++) {
            double way = Math.PI * 2 * Math.floorMod(dice * 7 + turn, 16L) / 16;
            int[] at = mode.walkableNear((int) (mode.info().startCol + Math.cos(way) * AWAY_TILES), (int) (mode.info().startRow + Math.sin(way) * AWAY_TILES), 0, 0);
            if (at != null && Math.hypot(at[0] - mode.info().startCol, at[1] - mode.info().startRow) > AWAY_TILES / 2) {
                x = (at[0] + 0.5) * w.ts;
                y = (at[1] + 0.8) * w.ts;
                placed = true;
            }
        }
    }

    /** It is not in its pen: gone since the shaman first met its keeper. */
    boolean isAway() {
        return save.remembered.contains(MET) && !save.remembered.contains(HOME);
    }

    private boolean isFound() {
        return save.remembered.contains(FOUND);
    }

    /** It waits for somebody. */
    boolean isLost() {
        return placed && isAway() && !isFound();
    }

    /** It is on the island, to be drawn: lost, or behind the shaman. */
    public boolean isOut() {
        return placed && isAway();
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    boolean looksLeft() {
        return left;
    }

    boolean moves() {
        return moves;
    }

    void update(double dt) {
        moves = false;
        if (!isOut() || w.player == null || w.player.dead) {
            return;
        }
        double away = w.player.distanceTo(x, y);
        if (!isFound()) {
            if (away < SEES_TILES * w.ts) {
                save.remembered.add(FOUND);
                save.saveSoon();
                w.effects.text(x, y - w.ts, Story.text("quest.button.found"), Village.KIND, TextStyle.BODY_BOLD, 2.5);
            }
            return;
        }
        follow(dt, away);
        Village.Place pen = mode.village().place(Building.PEN);
        if (pen != null && Math.hypot(x - pen.x(), y - pen.y()) < HOME_TILES * w.ts) {
            save.remembered.add(HOME);
            save.saveSoon();
            w.effects.text(x, y - w.ts, Story.text("quest.button.home"), Village.KIND, TextStyle.BODY_BOLD, 2.5);
        }
    }

    /** Along the way the shaman took, until it is near again; beside it at once when it is far, after a rest or a flight. */
    private void follow(double dt, double away) {
        if (away > FAR_TILES * w.ts) {
            x = w.player.x;
            y = w.player.y;
        }
        if (away > FAR_TILES * w.ts || away < BEHIND_TILES * w.ts) {
            trail.clear();
            return;
        }
        double[] last = trail.peekLast();
        if (last == null || w.player.distanceTo(last[0], last[1]) > STEP_TILES * w.ts) {
            trail.add(new double[]{w.player.x, w.player.y});
        }
        double go = 1.3 * w.player.speed * dt;
        while (go > 0 && !trail.isEmpty()) {
            double[] to = trail.peekFirst();
            double d = Math.hypot(to[0] - x, to[1] - y);
            if (d <= go) {
                trail.pollFirst();
            }
            double part = d <= go || d == 0 ? 1 : go / d;
            left = Math.abs(to[0] - x) > 0.5 ? to[0] < x : left;
            x += (to[0] - x) * part;
            y += (to[1] - y) * part;
            moves = true;
            go -= Math.max(d, 0.01);
        }
    }
}
