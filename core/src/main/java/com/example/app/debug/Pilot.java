package com.example.app.debug;

import com.example.app.core.Action;
import com.example.app.game.AdventureMode;
import com.example.app.game.Phoenix;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.handler.Keyboard;
import com.example.app.world.WorldInfo;

/**
 * Drives the player's shaman with the keys, for the test runs and the debug panel. Its mode (-Djn.autopilot.mode): play (the whole
 * game as a rival plays it, {@link PilotPlay}), hunt ({@link PilotHunt}: a simple hunter, the same from version to version for the
 * benches), boss (hunt that waits at the zone's boss), travel ({@link PilotTravel}), merchant (walk to the flock -Djn.startRoost=N
 * and stop within trade reach), fly (straight to the islet of -Djn.feathers), phoenix (walk to the Ashborn Phoenix and fight it);
 * idle, camp, slots and title: it stands still.
 */
final class Pilot {
    private final Keyboard keys;
    private String mode;
    private PilotHunt hunt;
    private PilotTravel travel;
    private PilotPlay play;
    private boolean landed;
    /** True once: a capture of what it sees is wanted. */
    boolean shotWanted;
    private boolean flightJump;
    private int flightShots;
    private double flightShotTimer;

    Pilot(Keyboard keys, String mode) {
        this.keys = keys;
        setMode(mode);
    }

    void setMode(String m) {
        mode = m;
        hunt = new PilotHunt(this, m.equals("boss"));
        travel = new PilotTravel(this);
        play = new PilotPlay(this);
    }

    String mode() {
        return mode.isEmpty() ? "hunt" : mode;
    }

    void drive(World w, double t, double dt) {
        switch (mode) {
            case "play" -> play(w, dt);
            case "travel" -> travel.drive(w, t, dt);
            case "fly" -> fly(w, t);
            case "phoenix" -> huntPhoenix(w);
            case "merchant" -> toMerchant(w);
            case "idle" -> {
            }
            default -> hunt.drive(w, dt);
        }
    }

    /** Endless has no zones to play through: there it hunts. */
    private void play(World w, double dt) {
        if (w.mode instanceof AdventureMode adventure) {
            play.drive(w, adventure, dt);
        } else {
            hunt.drive(w, dt);
        }
    }

    String doing() {
        return mode.equals("play") ? play.doing() : "";
    }

    /** Where it is on its road (travel mode only). */
    void log(World w) {
        if (mode.equals("travel")) {
            travel.log(w);
        }
    }

    // ------------------------------------------------------------------ KEYS

    /** Holds the keys of this direction, -1 to 1 on each axis. */
    void walk(int dx, int dy) {
        press(Keybinds.firstKey(Action.RIGHT), dx > 0);
        press(Keybinds.firstKey(Action.LEFT), dx < 0);
        press(Keybinds.firstKey(Action.DOWN), dy > 0);
        press(Keybinds.firstKey(Action.UP), dy < 0);
    }

    void press(int key, boolean down) {
        keys.inject(key, down);
    }

    /** Releases every key it may hold. */
    void stop() {
        walk(0, 0);
        press(Keybinds.firstKey(Action.DASH), false);
    }

    /** Straight toward (x, y), or stand still. */
    private void steer(World w, double x, double y, boolean stop) {
        walk(stop ? 0 : direction(x - w.player.x, w.ts * 0.3), stop ? 0 : direction(y - w.player.y, w.ts * 0.3));
    }

    /** The sign of d, 0 within the dead zone. */
    static int direction(double d, double deadZone) {
        return Math.abs(d) > deadZone ? (int) Math.signum(d) : 0;
    }

    // ------------------------------------------------------------------ THE MAP

    static WorldInfo map(World w) {
        return w.mode instanceof AdventureMode am ? am.info() : null;
    }

    static int zoneOf(World w, double x, double y) {
        return w.mode instanceof AdventureMode am ? am.zoneAt(x, y) : 0;
    }

    // ------------------------------------------------------------------ SHORT TRIPS

    private void toMerchant(World w) {
        if (w.mode instanceof AdventureMode adv) {
            var m = adv.merchants();
            int flock = Integer.getInteger("jn.startRoost", 0);
            steer(w, m.x(flock), m.y(flock), m.tradeable() >= 0 || !m.isPlaced(flock));
        }
    }

    private void fly(World w, double t) {
        if (!(w.mode instanceof AdventureMode adv) || adv.flyIslet < 0) {
            return;
        }
        int[] s = adv.info().islands.get(adv.flyIslet);
        steer(w, s[0] * w.ts + w.ts / 2.0, s[1] * w.ts + w.ts / 2.0, landed);
        boolean onLand = !w.host.tileM.isWaterTile((int) (w.player.x / w.ts), (int) ((w.player.y - 2) / w.ts));
        if (!landed && onLand && Math.hypot(w.player.x / w.ts - s[0], w.player.y / w.ts - s[1]) < Math.max(3, s[2] * 0.5)) {
            landed = true;
            System.out.printf("[FLY] landed on islet %d at tile %d,%d (t=%.0f s), zone %d%n", adv.flyIslet, (int) (w.player.x / w.ts),
                    (int) (w.player.y / w.ts), t, adv.zoneAt(w.player.x, w.player.y));
        }
    }

    // ------------------------------------------------------------------ THE PHOENIX

    private void huntPhoenix(World w) {
        if (!(w.mode instanceof AdventureMode adv)) {
            return;
        }
        Phoenix ph = adv.phoenix();
        if (ph.state() == Phoenix.State.FLYING && "fly".equals(System.getProperty("jn.phoenix"))) {
            watchFlight(w, adv, ph);
            return;
        }
        // Walk right up to it (the shaman attacks what is in reach); stand still while it flies or is gone
        Unit u = ph.unit();
        boolean close = u != null && w.player.distanceTo(u) < u.radius + w.ts * 0.6;
        steer(w, ph.x(), ph.y(), close || ph.state() != Phoenix.State.PERCHED);
    }

    /** -Djn.phoenix=fly: wait on the main island under the phoenix's path, and capture it as it passes over. */
    private void watchFlight(World w, AdventureMode adv, Phoenix ph) {
        walk(0, 0);
        if (!flightJump) {
            jumpUnderPath(w, adv, ph);
            return;
        }
        flightShotTimer -= 1.0 / 60;
        double sx = ph.x() - w.camera.getCameraWorldX(), sy = ph.y() - ph.altitude() - w.camera.getCameraWorldY();
        boolean inView = sx > 40 && sx < w.host.screenWidth - 40 && sy > 40 && sy < w.host.screenHeight - 40;
        if (flightShots < 4 && flightShotTimer <= 0 && inView) {
            shotWanted = true;
            flightShots++;
            flightShotTimer = 0.35;
        }
    }

    private void jumpUnderPath(World w, AdventureMode adv, Phoenix ph) {
        for (double s = 8; s < 60 && !flightJump; s += 1) {
            double[] q = ph.pointAhead(s);
            int c = (int) (q[0] / w.ts), r = (int) (q[1] / w.ts);
            if (adv.zoneAt(q[0], q[1]) >= 0 && !w.host.tileM.isSolidTile(c, r) && !w.host.tileM.isSolidTile(c, r - 1)) {
                w.player.setPosition(q[0], q[1] + w.ts * 2);
                flightJump = true;
                System.out.printf("[AP] waiting under the phoenix's path at tile %d,%d, zone %d (it passes in about %.0f s)%n",
                        c, r, adv.zoneAt(q[0], q[1]), s);
            }
        }
    }
}
