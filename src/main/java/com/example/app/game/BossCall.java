package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.core.Rgb;
import com.example.app.ui.Gui;
import com.example.app.world.WorldInfo;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Calling a beaten boss or mini boss back (4.20.42, the user, #42: "When we stay in the structure of a boss, it appears after 10
 * seconds (show the timer)"; mini bosses too): the player's shaman stays inside its ring of stones for SECONDS, without leaving
 * it, and it appears at its spot at once instead of 5 minutes after its death. Same creature, never stronger. Nothing happens
 * while it is alive (also when it is out hunting). Rival shamans do not call them.
 */
final class BossCall {

    static final double SECONDS = 10;
    private static final Rgb BOSS = Rgb.of(255, 70, 50), MINI = Rgb.of(255, 150, 60);

    /** A spot: a zone's boss (zone = index) or the mini boss of a side gate or lair (index in OpenWorldSpawner.sideGates). */
    private record Spot(boolean boss, int index, double x, double y, double radius) {
    }

    private final World w;
    private final AdventureMode adv;
    private final OpenWorldSpawner spawner;
    private final List<Spot> spots = new ArrayList<>();
    /** The structure the shaman stands in while its guard is away (null: none), and for how long. */
    private Spot at;
    private double time;

    BossCall(World w, AdventureMode adv, WorldInfo info, OpenWorldSpawner spawner) {
        this.w = w;
        this.adv = adv;
        this.spawner = spawner;
        for (int z = 0; z < info.zones; z++) {
            if (info.boss[z] != null) {
                add(true, z, info.boss[z], SpotShrines.BOSS);
            }
        }
        for (int k = 0; k < spawner.sideGates.size(); k++) {
            if (spawner.sideGates.get(k).guard != null) {
                add(false, k, spawner.sideGates.get(k).guard, SpotShrines.MINI);
            }
        }
    }

    private void add(boolean boss, int index, int[] tile, int tier) {
        spots.add(new Spot(boss, index, (tile[0] + 0.5) * w.ts, (tile[1] + 0.5) * w.ts, SpotShrines.radius(tier) * w.ts));
    }

    /** Seconds before the guard of a spot comes back by itself, 0 when it is there or about to appear. */
    private double wait(Spot s) {
        Unit u = s.boss() ? spawner.bosses[s.index()] : spawner.guards[s.index()];
        if (u != null && !u.dead) {
            return 0;
        }
        return s.boss() ? spawner.respawnLeft(s.index()) : spawner.guardRespawnLeft(s.index());
    }

    /** Inside the ring of stones (an ellipse, as it is drawn). */
    private boolean inside(Spot s) {
        return Math.hypot(w.player.x - s.x(), (w.player.y - s.y()) / SpotShrines.FLAT) <= s.radius();
    }

    void update(double dt) {
        Spot here = null;
        if (w.player != null && !w.player.dead && !w.ending) {
            for (Spot s : spots) {
                if (inside(s) && wait(s) > 0) {
                    here = s;
                    break;
                }
            }
        }
        if (here == null || here != at) {
            at = here;
            time = 0;
            return;
        }
        time += dt;
        if (time >= SECONDS) {
            System.out.printf("[CALL] %s called back after %.0f s in its structure, %.0f s early%n", type(here).id, time, wait(here));
            if (here.boss()) {
                spawner.callBoss(here.index());
            } else {
                spawner.callGuard(here.index());
            }
            w.effects.ring(here.x(), here.y(), 10, here.radius(), here.boss() ? BOSS : MINI, 0.8);
            at = null;
            time = 0;
        }
    }

    private AnimalType type(Spot s) {
        return s.boss() ? adv.bossOf(s.index()) : adv.miniOf(spawner.sideGates.get(s.index()));
    }

    /** Seconds left before it appears, or -1 when nothing is being called. */
    double left() {
        return at == null ? -1 : Math.max(0, Math.min(SECONDS - time, wait(at)));
    }

    /** On the ground: a circle that closes around the structure while the timer runs. */
    void drawGround(Graphics2D g2, int camX, int camY) {
        if (at == null) {
            return;
        }
        Color c = AwtColor.of(at.boss() ? BOSS : MINI);
        int rx = (int) at.radius(), ry = (int) (at.radius() * SpotShrines.FLAT), x = (int) at.x() - camX, y = (int) at.y() - camY;
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 28));
        g2.fillOval(x - rx, y - ry, 2 * rx, 2 * ry);
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 200));
        g2.setStroke(new BasicStroke(3f));
        g2.drawArc(x - rx, y - ry, 2 * rx, 2 * ry, 90, -(int) Math.round(360 * (1 - left() / SECONDS)));
        g2.setStroke(new BasicStroke(1f));
    }

    /** The timer, where the boss's health bar will be. */
    void drawHud(Graphics2D g2) {
        if (at == null) {
            return;
        }
        double left = left();
        int bx = 274, bw = w.gc.screenWidth - bx - 22, by = 18;
        Gui.panel(g2, bx - 10, by - 6, bw + 20, 44);
        Gui.textCentered(g2, w.nameOf(type(at)) + " appears in " + (int) Math.ceil(left) + " s", bx + bw / 2, by + 12, Gui.BODY_BOLD, at.boss() ? new Color(255, 140, 120) : AwtColor.of(MINI));
        Gui.bar(g2, bx, by + 18, bw, 12, 1 - left / SECONDS, AwtColor.of(at.boss() ? BOSS : MINI), new Color(50, 25, 15, 220));
    }
}
