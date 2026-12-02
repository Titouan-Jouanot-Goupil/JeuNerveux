package com.example.app.game;

import com.example.app.ui.Gui;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Bottom-right overview of the whole map (toggle with M). The terrain image is rendered once per
 * map change; only the dots are drawn every frame: shaman, army, heroes, elites and bosses.
 */
public final class Minimap {

    private static final int MAX_W = 200, MAX_H = 110;
    private static final Color ARMY = new Color(90, 255, 120);
    private static final Color HERO = new Color(255, 215, 60);
    private static final Color BOSS = new Color(255, 50, 50);
    private static final Color ELITE = new Color(255, 190, 40);
    private static final Color VIEW = new Color(255, 255, 255, 140);

    private BufferedImage terrain;
    private int version = -1;
    private int drawW, drawH;
    private double scale;
    public boolean visible = true;

    public void draw(Graphics2D g2, World w) {
        var tm = w.gc.tileM;
        if (!visible || tm.getMaxWorldCol() == 0) {
            return;
        }
        if (terrain == null || version != tm.getVersion()) {
            version = tm.getVersion();
            BufferedImage overview = tm.renderOverview();
            scale = Math.min(MAX_W / (double) overview.getWidth(), MAX_H / (double) overview.getHeight());
            drawW = (int) (overview.getWidth() * scale);
            drawH = (int) (overview.getHeight() * scale);
            terrain = Assets.scaled(overview, drawW, drawH);
            // Darken a bit so the dots stand out
            Graphics2D tg = terrain.createGraphics();
            tg.setColor(new Color(0, 0, 0, 70));
            tg.fillRect(0, 0, drawW, drawH);
            tg.dispose();
        }
        int x0 = w.gc.screenWidth - drawW - 12;
        int y0 = w.gc.screenHeight - drawH - 34;
        g2.setColor(Gui.PANEL);
        g2.fillRect(x0 - 4, y0 - 4, drawW + 8, drawH + 8);
        g2.drawImage(terrain, x0, y0, null);
        g2.setColor(Gui.PANEL_BORDER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRect(x0 - 4, y0 - 4, drawW + 8, drawH + 8);

        double k = scale / w.ts;
        for (Unit u : w.units) {
            if (u.dead || u.isPlayer) {
                continue;
            }
            int ux = x0 + (int) (u.x * k), uy = y0 + (int) (u.y * k);
            if (u.team == Unit.TEAM_PLAYER) {
                g2.setColor(u.hero ? HERO : ARMY);
                g2.fillRect(ux - 1, uy - 1, 2, 2);
            } else if (u.boss) {
                g2.setColor(BOSS);
                g2.fillOval(ux - 3, uy - 3, 7, 7);
                g2.setColor(Color.BLACK);
                g2.drawOval(ux - 3, uy - 3, 7, 7);
            } else if (u.elite) {
                g2.setColor(ELITE);
                g2.fillRect(ux - 1, uy - 1, 3, 3);
            }
        }

        // Camera view
        int camX = w.camera.getCameraWorldX(), camY = w.camera.getCameraWorldY();
        g2.setColor(VIEW);
        g2.drawRect(x0 + (int) (camX * k), y0 + (int) (camY * k),
                (int) (w.gc.screenWidth * k), (int) (w.gc.screenHeight * k));

        if (w.player != null && !w.player.dead) {
            int px = x0 + (int) (w.player.x * k), py = y0 + (int) (w.player.y * k);
            g2.setColor(Color.WHITE);
            g2.fillOval(px - 3, py - 3, 6, 6);
            g2.setColor(Color.BLACK);
            g2.drawOval(px - 3, py - 3, 6, 6);
        }
    }
}
