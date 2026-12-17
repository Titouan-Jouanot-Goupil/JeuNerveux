package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;

import java.awt.*;
import java.util.ArrayList;

/** Desktop drawing of {@link World} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class WorldRenderer {
    private WorldRenderer() {
    }

    // Visible units of the frame (cleared at every draw)
    private static final ArrayList<Unit> drawList = new ArrayList<>();

    /** A speech bubble whose tail points down at (x, bottom). */
    private static void drawBubble(Graphics2D g2, String text, int x, int bottom, Color edge) {
        g2.setFont(Gui.SMALL_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text), bw = tw + 16, bh = 22, bx = x - bw / 2, by = bottom - bh - 6;
        g2.setColor(new Color(250, 248, 240, 235));
        g2.fillRoundRect(bx, by, bw, bh, 12, 12);
        g2.fillPolygon(new int[]{x - 5, x + 5, x}, new int[]{by + bh - 1, by + bh - 1, by + bh + 6}, 3);
        g2.setColor(edge);
        g2.drawRoundRect(bx, by, bw, bh, 12, 12);
        g2.setColor(new Color(30, 30, 40));
        g2.drawString(text, bx + 8, by + 15);
    }

    private static final Color NIGHT = new Color(10, 14, 40);

    /** Night: the screen darkens, except for a light around the shaman. */
    private static void drawNight(World self, Graphics2D g2, int camX, int camY) {
        double dark = self.darkness();
        if (dark <= 0.01) {
            return;
        }
        int a = (int) Math.round(World.NIGHT_ALPHA * dark);
        Color full = new Color(NIGHT.getRed(), NIGHT.getGreen(), NIGHT.getBlue(), a);
        Paint old = g2.getPaint();
        if (self.player != null && !self.player.dead) {
            float cx = (float) (self.player.x - camX), cy = (float) (self.player.y - camY - self.ts * 0.3);
            g2.setPaint(new RadialGradientPaint(cx, cy, (float) (self.ts * 4.2 * self.lanternMul), new float[]{0f, 0.5f, 1f}, new Color[]{
                    new Color(NIGHT.getRed(), NIGHT.getGreen(), NIGHT.getBlue(), 0),
                    new Color(NIGHT.getRed(), NIGHT.getGreen(), NIGHT.getBlue(), a * 2 / 5), full}));
        } else {
            g2.setColor(full);
        }
        g2.fillRect(0, 0, self.gc.screenWidth, self.gc.screenHeight);
        g2.setPaint(old);
    }

    public static void draw(World self, Graphics2D g2) {
        int camX = self.camera.getCameraWorldX();
        int camY = self.camera.getCameraWorldY();

        com.example.app.tile.TileRenderer.of(self.gc.tileM).draw(g2, camX, camY);
        EffectsRenderer.drawGround(self.effects, g2, camX, camY);
        for (Pickup pk : self.pickups) {
            if (self.isOnScreen(pk.x, pk.y, self.ts)) {
                PickupRenderer.draw(pk, g2, camX, camY, self.time);
            }
        }
        GameModeRenderer.drawGround(self.mode, g2, camX, camY);

        // Visible units sorted by feet position (insertion sort: the list is almost sorted every frame)
        drawList.clear();
        int margin = self.ts * 4;
        for (Unit u : self.units) {
            if (!u.dead && self.isOnScreen(u.x, u.y, margin)) {
                drawList.add(u);
            }
        }
        for (int i = 1; i < drawList.size(); i++) {
            Unit key = drawList.get(i);
            int j = i - 1;
            while (j >= 0 && drawList.get(j).y > key.y) {
                drawList.set(j + 1, drawList.get(j));
                j--;
            }
            drawList.set(j + 1, key);
        }
        for (Unit u : drawList) {
            u.drawScale = World.drawScale(u);
            UnitRenderer.draw(u, g2, camX, camY);
        }
        GameModeRenderer.drawWeather(self.mode, g2, camX, camY);
        drawNight(self, g2, camX, camY);
        GameModeRenderer.drawSky(self.mode, g2, camX, camY);
        for (Unit u : drawList) {
            UnitRenderer.drawHealthBar(u, g2, camX, camY, u.isPlayer || (u.boss && u.team == Unit.TEAM_WILD));
        }
        // Bot shamans: name, level and personality above the health bar
        for (com.example.app.game.bots.BotShaman b : self.bots) {
            Unit s = b.unit;
            if (s != null && !s.dead && self.isOnScreen(s.x, s.y, self.ts * 2)) {
                int nx = (int) s.x - camX, ny = (int) s.y - camY - (int) (s.drawPx() * 0.95) - 14;
                String tag = b.name + "  Lv " + b.level;
                Gui.textCentered(g2, tag, nx + 1, ny + 1, Gui.SMALL_BOLD, new Color(0, 0, 0, 160));
                Gui.textCentered(g2, tag, nx, ny, Gui.SMALL_BOLD, AwtColor.of(b.color));
                if (b.bubble != null && self.time < b.bubbleUntil) {
                    drawBubble(g2, b.bubble, nx, ny - 28, AwtColor.of(b.color));
                }
                String rel = self.diplomacy.relationWithPlayer(b.team);
                if (!rel.equals("neutral")) {
                    boolean friend = rel.startsWith("ally") || rel.startsWith("hired") || rel.startsWith("offers");
                    Gui.textCentered(g2, rel, nx, ny - 13, Gui.SMALL, friend ? new Color(130, 230, 140) : new Color(255, 110, 90));
                }
                if (self.player != null && !self.player.dead && s.distanceTo(self.player) < com.example.app.screen.TalkPanel.REACH_TILES * self.ts) {
                    Gui.textCentered(g2, "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.TALK) + "] Talk", nx, ny + 44 + (int) (s.drawPx() * 0.95), Gui.SMALL_BOLD, Color.WHITE);
                }
            }
        }
        BehaviorsRenderer.draw(self.behaviors, g2, camX, camY);
        EffectsRenderer.drawTop(self.effects, g2, camX, camY);
    }
}
