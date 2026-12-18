package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.WorldRenderer;
import com.example.app.game.RunStats;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.List;

/** Summary shown when a run ends (death, victory or abandon). */
public class RunEndScreen implements Screen {

    private final App gc;
    public final World world;

    @Override
    public World world() {
        return world;
    }

    public RunEndScreen(App gc, World world) {
        this.gc = gc;
        this.world = world;
    }

    @Override
    public void update(double dt) {
        // The world stays frozen behind the summary
    }

    protected List<String[]> lines() {
        RunStats s = world.stats;
        List<String[]> lines = new ArrayList<>();
        lines.add(new String[]{"Time", RunStats.formatTime(s.time)});
        lines.add(new String[]{"Level reached", String.valueOf(s.level)});
        lines.add(new String[]{"Animals defeated", String.valueOf(s.kills)});
        lines.add(new String[]{"Animals tamed", String.valueOf(s.captures)});
        lines.add(new String[]{"Biggest army", String.valueOf(s.maxArmy)});
        if (s.heroesUnlocked > 0) {
            lines.add(new String[]{"Heroes unlocked", String.valueOf(s.heroesUnlocked)});
        }
        world.mode.addEndLines(lines);
        return lines;
    }

    @Override
    public void draw(Gfx g) {
        WorldRenderer.draw(world, g);

        int cx = gc.screenWidth / 2;
        int pw = 440, ph = 456, px = cx - pw / 2, py = 56;
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Rgb titleColor = world.victory ? Ui.GOLD : Rgb.of(235, 90, 80);
        Ui.textCentered(g, world.endTitle, cx, py + 55, TextStyle.H1, titleColor);
        Ui.textCentered(g, world.mode.name(), cx, py + 82, TextStyle.BODY, Ui.MUTED);

        int y = py + 125;
        for (String[] line : lines()) {
            Ui.text(g, line[0], px + 40, y, TextStyle.BODY, Ui.TEXT);
            Ui.textRight(g, line[1], px + pw - 40, y, TextStyle.BODY_BOLD, Ui.TEXT);
            y += 28;
        }

        boolean adventure = world.mode.banksEssence();
        if (adventure) {
            Ui.textCentered(g, "Spirit Essence +" + world.stats.essence, cx, py + ph - 92, TextStyle.H2, Ui.ESSENCE);
        }

        int buttons = adventure ? 3 : 2;
        int bw = 124, bh = 44, by = py + ph - 70, gap = 10;
        int bx = cx - (bw * buttons + gap * (buttons - 1)) / 2;
        if (Ui.button(g, gc.keyH, bx, by, bw, bh, "Play again", true)) {
            if (world.mode instanceof com.example.app.game.AdventureMode) {
                gc.startAdventure();
            } else {
                gc.startRun(world.mode.freshCopy());
            }
        }
        if (adventure && Ui.button(g, gc.keyH, bx + bw + gap, by, bw, bh, "Camp", true)) {
            gc.setScreen(new CampScreen(gc));
        }
        if (Ui.button(g, gc.keyH, bx + (bw + gap) * (buttons - 1), by, bw, bh, "Title", true)) {
            gc.showTitle();
        }
    }
}
