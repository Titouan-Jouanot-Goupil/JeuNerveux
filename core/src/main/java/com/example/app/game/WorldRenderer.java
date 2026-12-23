package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Diplomacy;

import java.util.ArrayList;

/** Drawing of {@link World} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md). */
public final class WorldRenderer {
    private WorldRenderer() {
    }

    // Visible units of the frame (cleared at every draw)
    private static final ArrayList<Unit> drawList = new ArrayList<>();

    /** A speech bubble whose tail points down at (x, bottom). */
    private static void drawBubble(Gfx g2, String text, int x, int bottom, Rgb edge) {
        g2.setFont(TextStyle.SMALL_BOLD);
        int tw = g2.stringWidth(text), bw = tw + 16, bh = 22, bx = x - bw / 2, by = bottom - bh - 6;
        g2.setColor(250, 248, 240, 235);
        g2.fillRoundRect(bx, by, bw, bh, 12, 12);
        g2.fillPolygon(new int[]{x - 5, x + 5, x}, new int[]{by + bh - 1, by + bh - 1, by + bh + 6}, 3);
        g2.setColor(edge);
        g2.drawRoundRect(bx, by, bw, bh, 12, 12);
        g2.setColor(30, 30, 40);
        g2.drawString(text, bx + 8, by + 15);
    }

    private static final Rgb NIGHT = Rgb.of(10, 14, 40);

    /** Night: the screen darkens, except for a light around the shaman. */
    private static void drawNight(World self, Gfx g2, int camX, int camY) {
        double dark = self.darkness();
        if (dark <= 0.01) {
            return;
        }
        int a = (int) Math.round(World.NIGHT_ALPHA * dark);
        Rgb full = Rgb.of(NIGHT.red(), NIGHT.green(), NIGHT.blue(), a);
        Object old = g2.getPaint();
        if (self.player != null && !self.player.dead) {
            float cx = (float) (self.player.x - camX), cy = (float) (self.player.y - camY - self.ts * 0.3);
            g2.setRadial(cx, cy, (float) (self.ts * 4.2 * self.lanternMul), new float[]{0f, 0.5f, 1f}, new Rgb[]{
                    Rgb.of(NIGHT.red(), NIGHT.green(), NIGHT.blue(), 0),
                    Rgb.of(NIGHT.red(), NIGHT.green(), NIGHT.blue(), a * 2 / 5), full});
        } else {
            g2.setColor(full);
        }
        g2.fillRect(0, 0, self.host.screenWidth, self.host.screenHeight);
        g2.setPaint(old);
    }

    public static void draw(World self, Gfx g2) {
        int camX = self.camera.getCameraWorldX();
        int camY = self.camera.getCameraWorldY();
        findVisible(self);
        if (GraphicsOptions.light(GraphicsOptions.Option.WORLD)) {
            // From an even pixel: the land falls on whole pixels of the half-size picture, and does not shimmer as the view moves
            g2.drawCoarse(() -> drawScene(self, g2, camX & ~1, camY & ~1));
        } else {
            drawScene(self, g2, camX, camY);
        }
        if (Shown.is("show.creature_bars", self)) {
            for (Unit u : drawList) {
                UnitRenderer.drawHealthBar(u, g2, camX, camY, u.isPlayer || (u.boss && u.team == Unit.TEAM_WILD));
            }
        }
        drawRivals(self, g2, camX, camY);
        BehaviorsRenderer.draw(self.behaviors, g2, camX, camY);
        EffectsRenderer.drawTop(self.effects, g2, camX, camY);
    }

    /** The land and all that lives on it, the weather and the night; what is read (bars, names, numbers) comes over it. */
    private static void drawScene(World self, Gfx g2, int camX, int camY) {
        g2.drawTiles(self.host.tileM, camX, camY, self.time);
        EffectsRenderer.drawGround(self.effects, g2, camX, camY);
        for (Pickup pk : self.pickups) {
            if (self.isOnScreen(pk.x, pk.y, self.ts)) {
                PickupRenderer.draw(pk, g2, camX, camY, self.time);
            }
        }
        GameModeRenderer.drawGround(self.mode, g2, camX, camY);
        EffectsRenderer.drawFallen(self.effects, g2, camX, camY);
        for (Unit u : drawList) {
            u.drawScale = World.drawScale(u);
            UnitRenderer.draw(u, g2, camX, camY, self.time);
        }
        GameModeRenderer.drawWeather(self.mode, g2, camX, camY);
        drawNight(self, g2, camX, camY);
        GameModeRenderer.drawSky(self.mode, g2, camX, camY);
    }

    /** The visible units, sorted by feet position (insertion sort: the list is almost sorted every frame). */
    private static void findVisible(World self) {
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
    }

    /** Over a rival shaman's health bar: its name and level, what it says, its relation with the player; under it, the key to talk. */
    private static void drawRivals(World self, Gfx g2, int camX, int camY) {
        boolean names = Shown.is("show.rival_names", self), bubbles = Shown.is("show.rival_bubbles", self);
        boolean relations = Shown.is("show.rival_relation", self), prompts = Shown.is("show.hud_prompts", self);
        for (BotShaman b : self.bots) {
            Unit s = b.unit;
            if (s == null || s.dead || !self.isOnScreen(s.x, s.y, self.ts * 2)) {
                continue;
            }
            int nx = (int) s.x - camX, ny = (int) s.y - camY - (int) (s.drawPx() * 0.95) - 14;
            if (names) {
                String tag = b.name + "  Lv " + b.level;
                Ui.textCentered(g2, tag, nx + 1, ny + 1, TextStyle.SMALL_BOLD, Rgb.of(0, 0, 0, 160));
                Ui.textCentered(g2, tag, nx, ny, TextStyle.SMALL_BOLD, b.color);
            }
            if (bubbles && b.bubble != null && self.time < b.bubbleUntil) {
                drawBubble(g2, b.bubble, nx, ny - 28, b.color);
            }
            String rel = self.diplomacy.relationWithPlayer(b.team);
            if (relations && !rel.equals("neutral")) {
                boolean friend = rel.startsWith("ally") || rel.startsWith("hired") || rel.startsWith("offers");
                Ui.textCentered(g2, rel, nx, ny - 13, TextStyle.SMALL, friend ? Rgb.of(130, 230, 140) : Rgb.of(255, 110, 90));
            }
            if (prompts && self.player != null && !self.player.dead && s.distanceTo(self.player) < Diplomacy.TALK_TILES * self.ts) {
                Ui.textCentered(g2, "[" + self.host.input.name(Action.TALK) + "] Talk", nx,
                        ny + 44 + (int) (s.drawPx() * 0.95), TextStyle.SMALL_BOLD, Palette.WHITE);
            }
        }
    }
}
