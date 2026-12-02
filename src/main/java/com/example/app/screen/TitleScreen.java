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

        int bw = 280, bh = 48, x = cx - bw / 2, y = 220;
        if (Gui.button(gc, g2, x, y, bw, bh, "Adventure", true)) {
            gc.startRun(new AdventureMode());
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
