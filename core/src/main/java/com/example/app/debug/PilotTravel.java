package com.example.app.debug;

import com.example.app.game.NearPath;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.world.WorldInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The travelling autopilot: an invulnerable shaman that follows the road through every zone (is every zone reachable?). */
final class PilotTravel {
    private final Pilot pilot;
    private final NearPath path = new NearPath();
    private List<int[]> waypoints;
    private int next, watched = -1, zone = -2, jumps;
    private double zoneEntered;
    /** Seconds spent heading for the current waypoint. */
    private double heading;
    private double lastX, lastY, stuck, sideStep;

    PilotTravel(Pilot pilot) {
        this.pilot = pilot;
    }

    void log(World w) {
        System.out.printf("[AP] pos=%d,%d wp=%d/%d%n", (int) (w.player.x / w.ts), (int) (w.player.y / w.ts), next,
                waypoints == null ? 0 : waypoints.size());
    }

    void drive(World w, double t, double dt) {
        Unit p = w.player;
        p.hp = p.maxHp;
        if (waypoints == null) {
            waypoints = loadWaypoints(w);
            System.out.println("[TRAVEL] " + waypoints.size() + " waypoints");
        }
        noteZone(Pilot.zoneOf(w, p.x, p.y), t);
        if (next >= waypoints.size()) {
            pilot.walk(0, 0);
            return;
        }
        int[] wp = waypoints.get(next);
        double[] to = {wp[0] * w.ts + w.ts / 2.0, wp[1] * w.ts + w.ts / 2.0};
        if (caught(w, wp, to[0], dt) || arrived(w, to, t)) {
            return;
        }
        // Follow a walkable path to the waypoint (roads bend around cliffs and lakes)
        if (p.distanceTo(to[0], to[1]) > w.ts * 2.5) {
            to = path.next(w, p, to[0], to[1], w.host.tileM::isSolidTile);
        }
        walkTo(w, to, dt);
    }

    private void noteZone(int now, double t) {
        if (now >= 0 && now != zone) {
            if (zone >= 0) {
                System.out.printf("[TRAVEL] zone %d -> %d after %.0f s%n", zone, now, t - zoneEntered);
            }
            zone = now;
            zoneEntered = t;
        }
    }

    /** Caught on an obstacle for 15 s (its steering is simple): logs the spot and jumps to the waypoint. */
    private boolean caught(World w, int[] wp, double x, double dt) {
        if (next != watched) {
            watched = next;
            heading = 0;
        }
        heading += dt;
        if (heading <= 15) {
            return false;
        }
        jumps++;
        System.out.printf("[TRAVEL] stuck 15 s at tile %d,%d before waypoint %d (%d,%d): jump %d%n", (int) (w.player.x / w.ts),
                (int) (w.player.y / w.ts),
                next, wp[0], wp[1], jumps);
        w.player.setPosition(x, wp[1] * w.ts + w.ts * 0.8);
        heading = 0;
        return true;
    }

    private boolean arrived(World w, double[] to, double t) {
        if (w.player.distanceTo(to[0], to[1]) >= w.ts * 1.5) {
            return false;
        }
        next++;
        if (next == waypoints.size()) {
            System.out.printf("[TRAVEL] end of road at t=%.0f s (zone %d, %.0f s in it), %d jumps%n", t, zone, t - zoneEntered, jumps);
        }
        return true;
    }

    private void walkTo(World w, double[] to, double dt) {
        Unit p = w.player;
        stuck = Math.hypot(p.x - lastX, p.y - lastY) < 1 ? stuck + dt : 0;
        lastX = p.x;
        lastY = p.y;
        if (sideStep > 0) {
            sideStep -= dt;     // keep the side-step keys pressed for a moment
            return;
        }
        // Small dead zone: the feet must reach the path cell, not just come near it
        int dx = Pilot.direction(to[0] - p.x, w.ts * 0.1), dy = Pilot.direction(to[1] - p.y, w.ts * 0.1);
        if (stuck > 0.5) {
            // Stuck: walk sideways (perpendicular to the wanted direction) for a moment
            sideStep = 0.6;
            stuck = 0;
            int s = Math.random() < 0.5 ? 1 : -1;
            if (dx != 0 && dy != 0) {
                dx = -dx;
                dy = 0;
            } else {
                boolean alongX = dx != 0;
                dx = alongX ? 0 : s;
                dy = alongX ? s : 0;
            }
        }
        pilot.walk(dx, dy);
    }

    /** road.txt of the world (col,row per line), else the gates' centers then the last boss. */
    private static List<int[]> loadWaypoints(World w) {
        WorldInfo info = Pilot.map(w);
        List<int[]> list = new ArrayList<>();
        if (info == null) {
            return list;
        }
        Path road = info.dir.resolve("road.txt");
        if (Files.exists(road)) {
            try {
                for (String line : Files.readAllLines(road)) {
                    String[] p = line.split(",");
                    if (p.length == 2) {
                        list.add(new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())});
                    }
                }
                return list;
            } catch (IOException | NumberFormatException e) {
                System.out.println("[TRAVEL] no road: " + e);
                list.clear();
            }
        }
        for (int z = 0; z < info.zones; z++) {
            int[] at = info.gate[z] != null ? info.gate[z] : info.boss[z];
            if (at != null) {
                list.add(at);
            }
        }
        return list;
    }
}
