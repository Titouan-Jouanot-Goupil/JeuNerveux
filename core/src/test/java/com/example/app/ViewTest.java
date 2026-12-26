package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.game.AnimalType;
import com.example.app.game.GraphicsOptions;
import com.example.app.game.GraphicsOptions.Option;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;

import java.util.HashSet;
import java.util.Set;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What moves on screen as the view follows the shaman. */
final class ViewTest {

    private static final int ROOM = 16;

    private final HeadlessApp app = HeadlessApp.adventure(alone());
    private final World w = app.world();
    private final Unit beside = new Unit(AnimalType.WOLF, Unit.TEAM_PLAYER, w.ts), standing = new Unit(AnimalType.BEAR, Unit.TEAM_WILD, w.ts);

    /** No rival: standing about, one would be taken for the player's shaman. */
    private static SaveData alone() {
        SaveData save = SaveData.create(5);
        save.bots.setProperty("bots.count", "0");
        return save;
    }

    @Check("as the shaman walks, who walks beside them does not shake, and who stands moves with the land")
    void steady() {
        w.addUnit(beside);
        w.addUnit(standing);
        steady(false, 1, 0);
    }

    @Check("nor when a finger leads them at any angle")
    void steadyAtAnyAngle() {
        w.addUnit(beside);
        w.addUnit(standing);
        steady(false, 1, 0.3);
        steady(false, 1, -0.07);
        steady(false, 0.6, 1);
    }

    @Check("nor with the coarse land and the thirty pictures a second of a slow computer")
    void steadyWhenCoarse() {
        w.addUnit(beside);
        w.addUnit(standing);
        GraphicsOptions.choose(Option.WORLD, true);
        try {
            steady(true, 1, 0);
        } finally {
            GraphicsOptions.choose(Option.WORLD, false);
        }
    }

    /** With a stick that leans that way. */
    private void steady(boolean coarse, double leanX, double leanY) {
        app.villageAway();      // no guard runs at the bear
        int steps = coarse ? 2 : 1;
        toOpenLand();
        double startX = w.player.x, startY = w.player.y, x = startX + 5 * w.ts + 0.6, y = startY - w.ts + 0.3;
        Set<String> shaman = new HashSet<>(), bear = new HashSet<>();
        Set<Integer> wolf = new HashSet<>();       // across only: it hops as it walks
        app.keyH.lean(leanX, leanY);
        for (int i = 0; i < 120; i += steps) {
            app.steps(steps);
            beside.setPosition(w.player.x - 61.3, w.player.y + 40.2);
            beside.moveX = 1;
            beside.moveY = 0;
            standing.setPosition(x, y);
            standing.moveX = 0;
            standing.moveY = 0;
            Drawn drawn = new Drawn();
            WorldRenderer.draw(w, drawn.gfx);
            String land = coarse ? "drawCoarse" : "drawTiles";
            int last = coarse ? 0 : 1;
            if (i >= 60) {       // the view has caught up with the shaman's pace
                shaman.add(drawn.number("drawImage shaman", 1) + " " + drawn.number("drawImage shaman", 0));
                wolf.add(drawn.number("drawImage animal wolf", 1));
                bear.add(drawn.number("drawImage animal bear", 1) + drawn.number(land, last + 1) + " "
                        + (drawn.number("drawImage animal bear", 0) + drawn.number(land, last)));
            }
        }
        app.keyH.lean(0, 0);
        isTrue("the shaman walked", Math.hypot(w.player.x - startX, w.player.y - startY) > 3 * w.ts);
        same("places of the shaman on screen: " + shaman, 1, shaman.size());
        same("places of the wolf on screen: " + wolf, 1, wolf.size());
        same("places of the bear on the land: " + bear, 1, bear.size());
    }

    /** The shaman where nothing stops them on their way to the right, nor down. */
    private void toOpenLand() {
        int col = (int) w.player.x / w.ts, row = (int) w.player.y / w.ts;
        for (int c = col; ; c++) {
            for (int r = row - 20; r <= row + 20; r++) {
                if (open(c, r)) {
                    w.player.setPosition(c * w.ts + 0.37, (r + 0.5) * w.ts);
                    w.camera.snapTo(w.player.x, w.player.y);
                    return;
                }
            }
        }
    }

    private boolean open(int col, int row) {
        for (int c = col - 1; c < col + ROOM; c++) {
            for (int r = row - 1; r <= row + ROOM / 2; r++) {
                if (app.tileM.isSolidTile(c, r)) {
                    return false;
                }
            }
        }
        return true;
    }
}
