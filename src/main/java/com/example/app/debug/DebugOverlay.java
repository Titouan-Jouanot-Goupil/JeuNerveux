package com.example.app.debug;

import com.example.app.ui.AwtColor;
import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.ui.Gui;
import com.example.app.world.WorldInfo;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Debug overlays drawn over the world (F10, chosen in the debug panel's Overlays tab). */
public final class DebugOverlay {

    public static final String[] NAMES = {"Stats line", "Active window", "AI targets", "Pack leashes", "Hit boxes",
            "Tile grid", "Tile under cursor", "Gate ids", "Unit labels", "Bot goals"};
    public static final boolean[] on = {true, true, true, false, false, false, true, true, false, true};
    private static final int STATS = 0, WINDOW = 1, TARGETS = 2, LEASH = 3, HITBOX = 4, GRID = 5, CURSOR = 6, GATES = 7, LABELS = 8, BOT_GOALS = 9;
    private static final BasicStroke THIN = new BasicStroke(1f);

    private DebugOverlay() {
    }

    /** The live numbers of the autopilot's [AP] line. */
    public static List<String> statsLines(GameCanvas gc, World w) {
        List<String> out = new ArrayList<>();
        int alive = 0, wild = 0;
        for (Unit u : w.units) {
            if (!u.dead) {
                alive++;
                if (u.team == Unit.TEAM_WILD) {
                    wild++;
                }
            }
        }
        long heap = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024);
        out.add(String.format(Locale.ROOT, "%d FPS, worst frame %.1f ms, heap %d MB", gc.getFps(), gc.getWorstFrameMs(), heap));
        out.add(String.format(Locale.ROOT, "units %d (wild %d), packs %d, regions %d", alive, wild, w.packs.size(),
                w.gc.tileM.isStreamed() ? w.gc.tileM.regions.loadedRegions() : 0));
        if (w.player != null) {
            int zone = w.mode instanceof AdventureMode adv ? adv.zoneAt(w.player.x, w.player.y) : -1;
            out.add(String.format(Locale.ROOT, "level %d, army %d/%d, heroes %d, hp %s/%s, kills %d, rival kills %d",
                    w.level, w.army.size(), w.army.cap, w.heroes.deployedCount(), com.example.app.ui.Gui.num(w.player.hp),
                    com.example.app.ui.Gui.num(w.player.maxHp), w.stats.kills, w.rivalKills));
            out.add(String.format(Locale.ROOT, "tile %d,%d, zone %d, time %.0f s, clock %02d:%02d",
                    (int) (w.player.x / w.ts), (int) (w.player.y / w.ts), zone + 1, w.stats.time,
                    (int) w.clockHours(), (int) (w.clockHours() * 60) % 60));
        }
        return out;
    }

    public static void draw(Graphics2D g, GameCanvas gc, World w) {
        if (!DevMode.overlays) {
            return;
        }
        int camX = w.camera.getCameraWorldX(), camY = w.camera.getCameraWorldY(), ts = w.ts;
        g.setStroke(THIN);
        if (on[GRID]) {
            g.setColor(new Color(255, 255, 255, 40));
            for (int x = -(camX % ts); x < gc.screenWidth; x += ts) {
                g.drawLine(x, 0, x, gc.screenHeight);
            }
            for (int y = -(camY % ts); y < gc.screenHeight; y += ts) {
                g.drawLine(0, y, gc.screenWidth, y);
            }
        }
        if (on[WINDOW] && w.player != null) {
            int win = World.ACTIVE_TILES * ts;
            int ox = (int) Math.max(0, Math.min(w.gc.tileM.getWorldWidth() - win, w.player.x - win / 2.0));
            int oy = (int) Math.max(0, Math.min(w.gc.tileM.getWorldHeight() - win, w.player.y - win / 2.0));
            g.setColor(new Color(255, 80, 200, 160));
            g.drawRect(ox - camX, oy - camY, win, win);
        }
        if (on[LEASH]) {
            for (WildPack p : w.packs) {
                int hx = (int) p.homeX - camX, hy = (int) p.homeY - camY, r = (int) p.leash;
                if (hx + r < 0 || hy + r < 0 || hx - r > gc.screenWidth || hy - r > gc.screenHeight) {
                    continue;
                }
                g.setColor(p.aggro ? new Color(255, 90, 60, 120) : new Color(120, 200, 255, 90));
                g.drawOval(hx - r, hy - r, r * 2, r * 2);
                if (p.hasRoamGoal) {
                    g.fillOval((int) p.roamX - camX - 3, (int) p.roamY - camY - 3, 6, 6);
                }
            }
        }
        for (Unit u : w.units) {
            if (u.dead || !w.isOnScreen(u.x, u.y, ts * 2)) {
                continue;
            }
            int sx = (int) u.x - camX, sy = (int) u.y - camY;
            if (on[TARGETS] && u.target != null && !u.target.dead) {
                g.setColor(u.team == Unit.TEAM_WILD ? new Color(255, 70, 70, 170) : new Color(90, 220, 120, 170));
                g.drawLine(sx, sy, (int) u.target.x - camX, (int) u.target.y - camY);
            }
            if (on[HITBOX]) {
                int r = (int) u.radius;
                g.setColor(new Color(255, 255, 0, 120));
                g.drawOval(sx - r, sy - r, r * 2, r * 2);
                int reach = (int) (u.reach + u.radius);
                g.setColor(new Color(255, 140, 0, 70));
                g.drawOval(sx - reach, sy - reach, reach * 2, reach * 2);
            }
            if (on[LABELS] && !u.isPlayer && u.type != null) {
                Gui.text(g, u.type.id + " " + Gui.num(u.hp), sx - 20, sy - u.px - 4, Gui.SMALL, Color.WHITE);
            }
        }
        if (on[GATES] && w.mode instanceof AdventureMode adv) {
            WorldInfo info = adv.info();
            for (WorldInfo.Gate gate : info.gates) {
                if (gate.center == null) {
                    continue;
                }
                int gx = (gate.center[0] * ts) - camX, gy = (gate.center[1] * ts) - camY;
                if (gx > -40 && gy > -40 && gx < gc.screenWidth + 40 && gy < gc.screenHeight + 40) {
                    Gui.text(g, "gate " + gate.id + " (" + (gate.a + 1) + "-" + (gate.b + 1) + ")", gx, gy, Gui.SMALL_BOLD, Color.MAGENTA);
                }
            }
        }
        if (on[BOT_GOALS]) {
            for (com.example.app.game.bots.BotShaman b : w.bots) {
                if (b.unit != null && !Double.isNaN(b.brain.goalX)) {
                    g.setColor(AwtColor.of(b.color));
                    g.drawLine((int) b.unit.x - camX, (int) b.unit.y - camY, (int) b.brain.goalX - camX, (int) b.brain.goalY - camY);
                    Gui.text(g, b.goal, (int) b.unit.x - camX + 14, (int) b.unit.y - camY + 14, Gui.SMALL, AwtColor.of(b.color));
                }
            }
        }
        if (on[CURSOR]) {
            int mx = gc.mouseMH.getScreenX(), my = gc.mouseMH.getScreenY();
            int col = (mx + camX) / ts, row = (my + camY) / ts;
            int zone = w.gc.tileM.zoneAt(col, row);
            String s = String.format(Locale.ROOT, "tile %d,%d zone %d%s", col, row, zone + 1, w.gc.tileM.isSolidTile(col, row) ? " solid" : "");
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRect(mx + 12, my + 6, 150, 18);
            Gui.text(g, s, mx + 16, my + 20, Gui.SMALL, Color.WHITE);
        }
        if (on[STATS]) {
            List<String> lines = statsLines(gc, w);
            // Bottom left: the heroes' rows hid their first line at the top left (4.20.45), and the shaman stays in view
            int y = gc.screenHeight - 118 - 16 * lines.size();
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRect(6, y - 14, 460, 16 * lines.size() + 8);
            for (String s : lines) {
                Gui.text(g, s, 12, y, Gui.SMALL, new Color(150, 255, 170));
                y += 16;
            }
        }
    }
}
