package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.WorldRenderer;
import com.example.app.game.RunStats;
import com.example.app.game.SaveData;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.List;

/** Summary shown when a run ends (death, victory or abandon). */
public class RunEndScreen implements Screen {

    private final App app;
    public final World world;

    @Override
    public World world() {
        return world;
    }

    public RunEndScreen(App app, World world) {
        this.app = app;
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
        lines.add(new String[]{"Animals defeated", String.valueOf(Text.whole(s.kills))});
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

        int cx = app.screenWidth / 2;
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

        if (adventure && SaveData.writeFailed()) {
            Ui.textCenteredFit(g, "The game could not be saved. Is the disk full?", cx, py + ph + 24, pw, TextStyle.BODY_BOLD, Rgb.of(235, 90, 80));
        }

        int buttons = adventure ? 3 : 2;
        int bw = 124, bh = 44, by = py + ph - 70, gap = 10;
        int bx = cx - (bw * buttons + gap * (buttons - 1)) / 2;
        Ui.button(g, app.keyH, bx, by, bw, bh, "Play again", true, () -> {
            if (adventure) {
                app.startAdventure();
            } else {
                app.startRun(world.mode.freshCopy());
            }
        });
        if (adventure) {
            Ui.button(g, app.keyH, bx + bw + gap, by, bw, bh, "Camp", true, () -> app.setScreen(new CampScreen(app)));
        }
        Ui.button(g, app.keyH, bx + (bw + gap) * (buttons - 1), by, bw, bh, "Title", true, app::showTitle);
    }
}
