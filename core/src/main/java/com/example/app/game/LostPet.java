package com.example.app.game;

import com.example.app.core.TextStyle;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The Keeper's rabbit that ran away: it waits somewhere in the first zone, follows whoever comes near, and goes back to its pen. The wild
 * leaves it in peace; brought down by a shaman, it is out there again the next morning.
 */
public final class LostPet {

    static final String QUEST = "button";
    private static final String FOUND = "button_found", HOME = "button_home", MET = "met_keeper";
    static final AnimalType TYPE = AnimalType.byId("rabbit");
    /** It hides this far from the village (tiles), sees a shaman from this near, and is home this near to its pen. */
    static final double AWAY_TILES = 24, SEES_TILES = 3, HOME_TILES = 4;
    /** It stays this far behind on the way (tiles), a step of that way each tenth of a tile; farther than that, it is brought along. */
    private static final double BEHIND_TILES = 1.4, STEP_TILES = 0.1, FAR_TILES = 20;
    /** Behind for good, it catches up this many times as fast as the shaman walks. */
    private static final double CATCH_UP = 1.3;
    /** It turns its head once it went this far the other way (tiles), and stands once it did not move for this long (seconds). */
    private static final double TURN_TILES = 0.15, STANDS_SECONDS = 0.15;

    private final AdventureMode mode;
    private final World w;
    private final SaveData save = SaveData.get();
    private double x, y;
    private boolean placed, left;
    /** Seconds since it last moved; how far it went the way it does not look, in pixels. */
    private double still = 99, turned;
    /** Where its feet show in the view, as for the creatures ({@link WorldRenderer#beside}). */
    int viewX, viewY;
    /** Where the shaman walked, the oldest first: it takes the same way, around the same rocks. */
    private final Deque<double[]> trail = new ArrayDeque<>();

    /** Its body in the world. */
    final Resident rabbit;

    LostPet(AdventureMode mode) {
        this.mode = mode;
        w = mode.w;
        rabbit = new Resident(0, 0, TYPE.size, false, false, w.ts) {
            @Override
            String name() {
                return Quests.name(QUEST);
            }
        };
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
                rabbit.body.setPosition(x, y);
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

    /** It is on the island: lost, or behind the shaman. */
    public boolean isOut() {
        return placed && isAway();
    }

    /** It rests from its wounds: it ran off again, and waits where it hid. */
    private void startOver() {
        save.remembered.remove(FOUND);
        save.saveSoon();
        trail.clear();
        placed = false;
        runAway();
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
        return still < STANDS_SECONDS;
    }

    void update(double dt) {
        still += dt;
        if (!isOut() || w.player == null || w.player.dead) {
            return;
        }
        rabbit.body.setPosition(x, y);
        if (!rabbit.isUp()) {
            if (isFound()) {
                startOver();
            }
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

    /** Along the way the shaman took, always as far behind on it: at its pace, not running and stopping. Beside it at once when it is far, after a rest or a flight. */
    private void follow(double dt, double away) {
        if (away > FAR_TILES * w.ts) {
            x = w.player.x;
            y = w.player.y;
            trail.clear();
            return;
        }
        double[] last = trail.peekLast();
        if (last == null || w.player.distanceTo(last[0], last[1]) > STEP_TILES * w.ts) {
            trail.add(new double[]{w.player.x, w.player.y});
        }
        walk(Math.min(wayLeft() - BEHIND_TILES * w.ts, CATCH_UP * w.player.speed * dt));
    }

    /** From it to the shaman along the way, in pixels. */
    private double wayLeft() {
        double way = 0, atX = x, atY = y;
        for (double[] p : trail) {
            way += Math.hypot(p[0] - atX, p[1] - atY);
            atX = p[0];
            atY = p[1];
        }
        return way + w.player.distanceTo(atX, atY);
    }

    /** That many pixels along the way. */
    private void walk(double go) {
        while (go > 0.01 && !trail.isEmpty()) {
            double[] to = trail.peekFirst();
            double d = Math.hypot(to[0] - x, to[1] - y);
            if (d <= go) {
                trail.pollFirst();
            }
            double part = d <= go || d == 0 ? 1 : go / d;
            look((to[0] - x) * part);
            x += (to[0] - x) * part;
            y += (to[1] - y) * part;
            still = 0;
            go -= Math.max(d, 0.01);
        }
    }

    /** It went that far to the right (below 0, to the left). */
    private void look(double dx) {
        turned = Math.max(0, turned + (left ? dx : -dx));
        if (turned > TURN_TILES * w.ts) {
            left = !left;
            turned = 0;
        }
    }
}
