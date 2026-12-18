package com.example.app.screen;

import com.example.app.game.WorldRenderer;
import com.example.app.GameCanvas;
import com.example.app.game.RunStats;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** Summary shown when a run ends (death, victory or abandon). */
public class RunEndScreen implements Screen {

    private final GameCanvas gc;
    public final World world;

    public RunEndScreen(GameCanvas gc, World world) {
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
    public void draw(Graphics2D g2) {
        WorldRenderer.draw(world, new com.example.app.ui.AwtGfx(g2));

        int cx = gc.screenWidth / 2;
        int pw = 440, ph = 456, px = cx - pw / 2, py = 56;
        Gui.panel(g2, px, py, pw, ph, Gui.PANEL_SEE);
        Color titleColor = world.victory ? Gui.GOLD : new Color(235, 90, 80);
        Gui.textCentered(g2, world.endTitle, cx, py + 55, Gui.H1, titleColor);
        Gui.textCentered(g2, world.mode.name(), cx, py + 82, Gui.BODY, Gui.MUTED);

        int y = py + 125;
        for (String[] line : lines()) {
            Gui.text(g2, line[0], px + 40, y, Gui.BODY, Gui.TEXT);
            Gui.textRight(g2, line[1], px + pw - 40, y, Gui.BODY_BOLD, Gui.TEXT);
            y += 28;
        }

        boolean adventure = world.mode.banksEssence();
        if (adventure) {
            Gui.textCentered(g2, "Spirit Essence +" + world.stats.essence, cx, py + ph - 92, Gui.H2, Gui.ESSENCE);
        }

        int buttons = adventure ? 3 : 2;
        int bw = 124, bh = 44, by = py + ph - 70, gap = 10;
        int bx = cx - (bw * buttons + gap * (buttons - 1)) / 2;
        if (Gui.button(gc, g2, bx, by, bw, bh, "Play again", true)) {
            if (world.mode instanceof com.example.app.game.AdventureMode) {
                gc.startAdventure();
            } else {
                gc.startRun(world.mode.freshCopy());
            }
        }
        if (adventure && Gui.button(gc, g2, bx + bw + gap, by, bw, bh, "Camp", true)) {
            gc.setScreen(new CampScreen(gc));
        }
        if (Gui.button(gc, g2, bx + (bw + gap) * (buttons - 1), by, bw, bh, "Title", true)) {
            gc.showTitle();
        }
    }
}
