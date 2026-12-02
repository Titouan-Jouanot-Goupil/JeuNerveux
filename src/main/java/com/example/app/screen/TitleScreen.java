package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.TitleMode;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import java.awt.*;

public class TitleScreen implements Screen {

    private final GameCanvas gc;
    private final World world;

    public TitleScreen(GameCanvas gc) {
        this.gc = gc;
        world = new World(gc, new TitleMode());
        world.start();
    }

    @Override
    public void update(double dt) {
        world.update(dt);
    }

    @Override
    public void draw(Graphics2D g2) {
        world.draw(g2);
        Gui.dim(g2, gc.screenWidth, gc.screenHeight, 110);

        int cx = gc.screenWidth / 2;
        Gui.textCentered(g2, "JeuNerveux", cx, 120, Gui.TITLE, Gui.GOLD);
        Gui.textCentered(g2, "Tame the wild. Lead the pack.", cx, 158, Gui.BODY, Gui.TEXT);
        com.example.app.game.SaveData save = com.example.app.game.SaveData.get();
        if (!gc.editorMode) Gui.textCentered(g2, "Move ZQSD / WASD   Dash Space   Abilities 1-3   Heroes H   Map M   Music N", cx, gc.screenHeight - 44, Gui.SMALL, Gui.MUTED);
        Gui.textRight(g2, "Spirit Essence " + save.essence, gc.screenWidth - 16, gc.screenHeight - 16, Gui.BODY_BOLD, Gui.ESSENCE);
        if (save.runs > 0) {
            Gui.text(g2, "Runs " + save.runs + "   Victories " + save.victories + "   Endless best " + save.endlessBestScore + " (wave " + save.endlessBestWave + ")", 16, gc.screenHeight - 16, Gui.SMALL, Gui.MUTED);
        }

        int bw = 280, bh = 46, x = cx - bw / 2, y = 200;
        if (Gui.button(gc, g2, x, y, bw, bh, "Adventure", true)) {
            gc.startRun(new AdventureMode());
        }
        y += bh + 14;
        if (Gui.button(gc, g2, x, y, bw, bh, "Endless Survival", true)) {
            gc.startRun(new com.example.app.game.EndlessMode());
        }
        y += bh + 14;
        if (Gui.button(gc, g2, x, y, bw, bh, "Shaman Camp", true)) {
            gc.setScreen(new CampScreen(gc));
        }
        y += bh + 14;
        if (gc.editorMode) {
            if (Gui.button(gc, g2, x, y, bw, 36, "Editor : draw the map", true)) {
                gc.openMapDrawer();
            }
            y += 44;
            if (Gui.button(gc, g2, x, y, bw, 36, "Editor : load a map", true)) {
                gc.openMapLoader();
            }
            y += 44;
            if (Gui.button(gc, g2, x, y, bw, 36, "Editor : create a map", true)) {
                gc.openMapCreator();
            }
            y += 50;
        }
        if (Gui.button(gc, g2, x, y, bw, bh, "Quit", true)) {
            System.exit(0);
        }
    }
}
