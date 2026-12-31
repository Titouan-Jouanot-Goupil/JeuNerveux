package com.example.app.debug;

import com.example.app.core.DevMode;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.screen.App;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Debug overlays drawn over the world (F10, chosen in the debug panel's Overlays tab). */
public final class DebugOverlay {

    public static final String[] NAMES = {"Stats line", "Active window", "AI targets", "Pack leashes", "Hit boxes",
            "Tile grid", "Tile under cursor", "Gate ids", "Unit labels", "Bot goals"};
    public static final boolean[] on = {true, true, true, false, false, false, true, true, false, true};
    private static final int STATS = 0, WINDOW = 1, TARGETS = 2, LEASH = 3, HITBOX = 4, GRID = 5, CURSOR = 6, GATES = 7,
            LABELS = 8, BOT_GOALS = 9;

    private DebugOverlay() {
    }

    /** The live numbers of the autopilot's [AP] line. */
    public static List<String> statsLines(App app, World w) {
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
        out.add(String.format(Locale.ROOT, "%d FPS, worst frame %.1f ms, heap %d MB", app.getFps(), app.getWorstFrameMs(), heap));
        out.add("music: " + (app.playing() == null ? "none" : app.playing().name()));
        out.add(String.format(Locale.ROOT, "units %d (wild %d), packs %d, regions %d", alive, wild, w.packs.size(),
                w.host.tileM.isStreamed() ? w.host.tileM.regions.loadedRegions() : 0));
        if (w.player != null) {
            int zone = w.mode instanceof AdventureMode adv ? adv.zoneAt(w.player.x, w.player.y) : -1;
            out.add(String.format(Locale.ROOT, "level %d, army %d/%d, heroes %d, hp %s/%s, kills %d, rival kills %d",
                    w.level, w.army.size(), w.army.cap, w.heroes.deployedCount(), Text.num(w.player.hp),
                    Text.num(w.player.maxHp), Text.whole(w.stats.kills), w.rivalKills));
            out.add(String.format(Locale.ROOT, "tile %d,%d, zone %d, time %.0f s, clock %02d:%02d",
                    (int) (w.player.x / w.ts), (int) (w.player.y / w.ts), zone + 1, w.stats.time,
                    (int) w.clockHours(), (int) (w.clockHours() * 60) % 60));
        }
        return out;
    }

    public static void draw(Gfx g, App app, World w) {
        if (!DevMode.overlays) {
            return;
        }
        int camX = w.camera.getCameraWorldX(), camY = w.camera.getCameraWorldY();
        g.setStroke(1f);
        if (on[GRID]) {
            grid(g, app, w.ts, camX, camY);
        }
        if (on[WINDOW] && w.player != null) {
            activeWindow(g, w, camX, camY);
        }
        if (on[LEASH]) {
            leashes(g, app, w, camX, camY);
        }
        for (Unit u : w.units) {
            if (!u.dead && w.isOnScreen(u.x, u.y, w.ts * 2)) {
                unit(g, u, camX, camY);
            }
        }
        if (on[GATES] && w.mode instanceof AdventureMode adv) {
            gates(g, app, adv.info(), w.ts, camX, camY);
        }
        if (on[BOT_GOALS]) {
            botGoals(g, w, camX, camY);
        }
        if (on[CURSOR]) {
            cursor(g, app, w, camX, camY);
        }
        if (on[STATS]) {
            stats(g, app, w);
        }
    }

    private static void grid(Gfx g, App app, int ts, int camX, int camY) {
        g.setColor(255, 255, 255, 40);
        for (int x = -(camX % ts); x < app.screenWidth; x += ts) {
            g.drawLine(x, 0, x, app.screenHeight);
        }
        for (int y = -(camY % ts); y < app.screenHeight; y += ts) {
            g.drawLine(0, y, app.screenWidth, y);
        }
    }

    /** The part of the world whose creatures are simulated. */
    private static void activeWindow(Gfx g, World w, int camX, int camY) {
        int win = World.ACTIVE_TILES * w.ts;
        int ox = (int) Math.max(0, Math.min(w.host.tileM.getWorldWidth() - win, w.player.x - win / 2.0));
        int oy = (int) Math.max(0, Math.min(w.host.tileM.getWorldHeight() - win, w.player.y - win / 2.0));
        g.setColor(255, 80, 200, 160);
        g.drawRect(ox - camX, oy - camY, win, win);
    }

    private static void leashes(Gfx g, App app, World w, int camX, int camY) {
        for (WildPack p : w.packs) {
            int hx = (int) p.homeX - camX, hy = (int) p.homeY - camY, r = (int) p.leash;
            if (hx + r < 0 || hy + r < 0 || hx - r > app.screenWidth || hy - r > app.screenHeight) {
                continue;
            }
            g.setColor(p.aggro ? Rgb.of(255, 90, 60, 120) : Rgb.of(120, 200, 255, 90));
            g.drawOval(hx - r, hy - r, r * 2, r * 2);
            if (p.hasRoamGoal) {
                g.fillOval((int) p.roamX - camX - 3, (int) p.roamY - camY - 3, 6, 6);
            }
        }
    }

    private static void unit(Gfx g, Unit u, int camX, int camY) {
        int sx = (int) u.x - camX, sy = (int) u.y - camY;
        if (on[TARGETS] && u.target != null && !u.target.dead) {
            g.setColor(u.team == Unit.TEAM_WILD ? Rgb.of(255, 70, 70, 170) : Rgb.of(90, 220, 120, 170));
            g.drawLine(sx, sy, (int) u.target.x - camX, (int) u.target.y - camY);
        }
        if (on[HITBOX]) {
            int r = (int) u.radius, reach = (int) (u.reach + u.radius);
            g.setColor(255, 255, 0, 120);
            g.drawOval(sx - r, sy - r, r * 2, r * 2);
            g.setColor(255, 140, 0, 70);
            g.drawOval(sx - reach, sy - reach, reach * 2, reach * 2);
        }
        if (on[LABELS] && !u.isPlayer && u.type != null) {
            Ui.text(g, u.type.id + " " + Text.num(u.hp), sx - 20, sy - u.px - 4, TextStyle.SMALL, Ui.WHITE);
        }
    }

    private static void gates(Gfx g, App app, WorldInfo info, int ts, int camX, int camY) {
        for (WorldInfo.Gate gate : info.gates) {
            if (gate.center == null) {
                continue;
            }
            int gx = (gate.center[0] * ts) - camX, gy = (gate.center[1] * ts) - camY;
            if (gx > -40 && gy > -40 && gx < app.screenWidth + 40 && gy < app.screenHeight + 40) {
                Ui.text(g, "gate " + gate.id + " (" + (gate.a + 1) + "-" + (gate.b + 1) + ")", gx, gy, TextStyle.SMALL_BOLD,
                        Rgb.of(255, 0, 255));
            }
        }
    }

    private static void botGoals(Gfx g, World w, int camX, int camY) {
        for (BotShaman b : w.bots) {
            if (b.unit != null && !Double.isNaN(b.brain.goalX())) {
                g.setColor(b.color);
                g.drawLine((int) b.unit.x - camX, (int) b.unit.y - camY, (int) b.brain.goalX() - camX, (int) b.brain.goalY() - camY);
                Ui.text(g, b.goal, (int) b.unit.x - camX + 14, (int) b.unit.y - camY + 14, TextStyle.SMALL, b.color);
            }
        }
    }

    private static void cursor(Gfx g, App app, World w, int camX, int camY) {
        int mx = app.mouseH.getScreenX(), my = app.mouseH.getScreenY();
        int col = (mx + camX) / w.ts, row = (my + camY) / w.ts;
        String s = String.format(Locale.ROOT, "tile %d,%d zone %d%s", col, row, w.host.tileM.zoneAt(col, row) + 1,
                w.host.tileM.isSolidTile(col, row) ? " solid" : "");
        g.setColor(0, 0, 0, 150);
        g.fillRect(mx + 12, my + 6, 150, 18);
        Ui.text(g, s, mx + 16, my + 20, TextStyle.SMALL, Ui.WHITE);
    }

    private static void stats(Gfx g, App app, World w) {
        List<String> lines = statsLines(app, w);
        // Bottom left: the heroes' rows hid their first line at the top left, and the shaman stays in view
        int y = app.screenHeight - 118 - 16 * lines.size();
        g.setColor(0, 0, 0, 150);
        g.fillRect(6, y - 14, 460, 16 * lines.size() + 8);
        for (String s : lines) {
            Ui.text(g, s, 12, y, TextStyle.SMALL, Rgb.of(150, 255, 170));
            y += 16;
        }
    }
}
