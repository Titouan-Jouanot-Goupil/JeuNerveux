package com.example.app.debug;

import com.example.app.core.Keys;
import com.example.app.core.Text;
import com.example.app.game.AdventureMode;
import com.example.app.game.EndlessMode;
import com.example.app.game.GameMode;
import com.example.app.game.SaveData;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.screen.App;
import com.example.app.screen.CampScreen;
import com.example.app.screen.PlayScreen;
import com.example.app.screen.RunEndScreen;
import com.example.app.screen.SaveSlotsScreen;

import java.io.File;

/**
 * Debug-only scripted player, enabled with -Djn.autopilot=seconds (and -Djn.shots=folder for frame captures): it starts an
 * adventure, drives the shaman ({@link Pilot}), plays the click script ({@link ClickScript}), logs every 2 seconds
 * ({@link PilotLog}), captures frames and quits at the end. Used to test the game without a human at the keyboard. The debug
 * panel starts one during a run too: it then only drives, clicks and captures.
 */
public class AutoPilot {
    private static final double SHOT_EVERY = 6, LOG_EVERY = 2, LIVE_LOG_EVERY = 10;
    /** Playing the whole game: seconds on the end screen before the shaman comes back, as a rival does. */
    private static final double BACK_AFTER = 3;
    /** When it opens the world map (M: minimap, world map, hidden), then goes back to the minimap. */
    private static final double[] MAP_KEYS = {64, 65.5, 66.5};

    private final App app;
    private final double duration;
    /** Started from the debug panel during a run. */
    private final boolean live;
    private final File shots;
    private final Pilot pilot;
    private final PilotLog log = new PilotLog();
    private ClickScript script;
    /** Periodic captures every 6 s (the debug panel can turn them off). */
    public boolean periodicShots = true;
    private boolean captureRequested;
    private int shotIndex;
    private double t;
    private double nextLog = LOG_EVERY, nextShot = 0.5;
    private boolean started, sentAway, done;
    private double endScreenTimer, campTimer, campShotAt = -1;

    public static AutoPilot fromProperties(App app) {
        String seconds = System.getProperty("jn.autopilot");
        if (seconds == null) {
            return null;
        }
        String dir = System.getProperty("jn.shots");
        return new AutoPilot(app, Double.parseDouble(seconds), dir == null ? null : new File(dir), false,
                System.getProperty("jn.autopilot.mode", ""));
    }

    /** Debug panel: an autopilot that drives the shaman of the current run in the given mode (play, hunt, travel, boss, merchant, fly, phoenix, idle). */
    public static AutoPilot live(App app, String mode, File shots) {
        AutoPilot ap = new AutoPilot(app, Double.MAX_VALUE, shots, true, mode);
        ap.periodicShots = false;
        return ap;
    }

    private AutoPilot(App app, double duration, File shots, boolean live, String mode) {
        this.app = app;
        this.live = live;
        this.duration = duration;
        this.shots = shots;
        pilot = new Pilot(app.keyH, mode);
        script = new ClickScript(app, System.getProperty("jn.autopilot.clicks", ""), 0);
        if (shots != null) {
            shots.mkdirs();
        }
    }

    public void setMode(String m) {
        pilot.setMode(m);
    }

    public String mode() {
        return pilot.mode();
    }

    /** What the bot that plays is up to, empty in the other modes. */
    public String doing() {
        return pilot.doing();
    }

    public boolean isLive() {
        return live;
    }

    /** Run a click script (jn.autopilot.clicks syntax), its times counted from now. */
    public void runClicks(String spec) {
        script = new ClickScript(app, spec, t);
    }

    /** Release every key the autopilot may hold (when it is stopped). */
    public void stop() {
        pilot.stop();
    }

    // ------------------------------------------------------------------ EVERY FRAME

    /** Called every frame, before the screen update. */
    public void update(double dt) {
        t += dt;
        comeBack(dt);
        if (live) {
            liveUpdate(dt);
            return;
        }
        if (!started && t > 0.8) {
            started = true;
            if (showScreen(System.getProperty("jn.autopilot.mode", ""))) {
                return;
            }
        }
        playClicks();
        sendAway();
        captures();
        if (app.getScreen() instanceof RunEndScreen end && !playsOn(end)) {
            endScreen(end.world, dt);
        }
        if (campTimer > 0) {
            camp(dt);
        }
        World w = world();
        if (w != null && w.player != null && !w.player.dead) {
            drive(w, dt);
        }
        openPanels(dt);
        if (t >= nextLog) {
            nextLog += LOG_EVERY;
            if (w != null) {
                log.print(app, w, t);
                if (w.player != null) {
                    pilot.log(w);
                }
            }
        }
        if (now(Double.parseDouble(System.getProperty("jn.autopilot.close", "-1")), dt)) {
            // -Djn.autopilot.close=<seconds>: close the window like the player would
            System.out.println("[AP] closing the window");
            app.closeWindow();
        }
        if (t > duration && !done) {
            done = true;
            String stats = app.drawStats();
            System.out.println("[AP] done" + (stats.isEmpty() ? "" : " " + stats));
            app.quit();      // the platform ends the game without the window's save (the desktop: System.exit)
        }
    }

    /** Live autopilot (debug panel): click script, optional captures, and the shaman driven in its mode. */
    private void liveUpdate(double dt) {
        playClicks();
        if (periodicShots && t >= nextShot) {
            nextShot = t + SHOT_EVERY;
            requestShot();
        }
        World w = world();
        if (w == null || w.player == null || w.player.dead || w.paused) {
            return;
        }
        if (t >= nextLog) {
            nextLog = t + LIVE_LOG_EVERY;
            System.out.printf("[AP] live %s: lv=%d army=%d/%d hp=%.0f/%.0f kills=%d bosses=%d%n", mode(), w.level, w.army.size(),
                    w.army.cap,
                    w.player.hp, w.player.maxHp, Text.whole(w.stats.kills), w.stats.bossesKilled);
        }
        drive(w, dt);
    }

    private World world() {
        return app.getScreen() instanceof PlayScreen ps ? ps.world : null;
    }

    private void drive(World w, double dt) {
        pilot.drive(w, t, dt);
        if (pilot.shotWanted) {
            pilot.shotWanted = false;
            requestShot();
        }
    }

    private void playClicks() {
        if (script.play(t)) {
            requestShot();
        }
    }

    /** True in the frame that passes this time (never for a time below 0). */
    private boolean now(double at, double dt) {
        return at > 0 && t > at && t - dt <= at;
    }

    // ------------------------------------------------------------------ THE SCRIPT OF A TEST RUN

    /** Starts the run, or shows the screen the mode names: camp or slots (captured), title. True: nothing more this frame. */
    private boolean showScreen(String mode) {
        switch (mode) {
            case "camp" -> app.setScreen(new CampScreen(app));
            case "slots" -> app.setScreen(new SaveSlotsScreen(app));
            case "title" -> {
                return true;     // stay on the title screen (clicks, captures)
            }
            default -> {
                app.startRun(newMode());
                return false;
            }
        }
        campShotAt = t + 0.5;
        return true;
    }

    private static GameMode newMode() {
        return "endless".equals(System.getProperty("jn.mode")) ? new EndlessMode() : new AdventureMode();
    }

    /**
     * -Djn.autopilot.zone=N: sends the player to zone N after 5 s (bot pace tests, away from the bots);
     * -Djn.autopilot.spot=elite|mini|boss[:zone]: next to that spot after 3 s (shrines).
     */
    private void sendAway() {
        World w = world();
        if (sentAway || w == null || !(w.mode instanceof AdventureMode adv)) {
            return;
        }
        int zone = Integer.getInteger("jn.autopilot.zone", 0);
        String spot = System.getProperty("jn.autopilot.spot");
        if (t > 5 && zone > 0) {
            sentAway = true;
            DevTools.teleportToZone(w, adv, zone - 1);
        } else if (t > 3 && spot != null) {
            sentAway = true;
            DevTools.teleportToSpot(w, adv, spot);
        }
    }

    private void captures() {
        if (campShotAt > 0 && t >= campShotAt) {
            campShotAt = -1;        // the camp screen is shown from the next frame on
            requestShot();
        }
        if (t >= nextShot) {
            nextShot += SHOT_EVERY;
            captureRequested = shots != null && periodicShots;
        }
    }

    private boolean playsOn(RunEndScreen end) {
        return mode().equals("play") && end.world.player.dead;
    }

    /** Playing the whole game, the shaman that fell starts again at his furthest waystone; what he can buy, he buys at its hut. */
    private void comeBack(double dt) {
        if (!(app.getScreen() instanceof RunEndScreen end) || !playsOn(end)) {
            return;
        }
        endScreenTimer += dt;
        if (endScreenTimer > BACK_AFTER) {
            endScreenTimer = 0;
            System.out.printf("[AP] Player fell to it: %s (level %d, %.0f s)%n", end.world.endTitle, end.world.level, end.world.stats.time);
            app.startAdventure();
        }
    }

    /** The end of a run: captured, then the camp. */
    private void endScreen(World ended, double dt) {
        endScreenTimer += dt;
        if (endScreenTimer > 0.5 && endScreenTimer - dt <= 0.5) {
            requestShot();
            System.out.printf("[AP] run ended: %s (%.0f s, level %d, %d kills)%n", ended.endTitle, ended.stats.time, ended.level,
                    Text.whole(ended.stats.kills));
        }
        if (endScreenTimer > 1.5) {
            app.setScreen(new CampScreen(app));
            endScreenTimer = 0;
            campTimer = 0.001;
        }
    }

    /** At the camp: buys the cheapest upgrades it can afford, then a new run. */
    private void camp(double dt) {
        campTimer += dt;
        if (campTimer > 0.6 && campTimer - dt <= 0.6) {
            SaveData save = SaveData.get();
            for (Upgrade u = cheapest(save); u != null; u = cheapest(save)) {
                save.buy(u);
                System.out.println("[AP] bought " + u + " -> rank " + save.rank(u) + ", essence left " + save.essence);
            }
            requestShot();
        }
        if (campTimer > 1.5) {
            campTimer = 0;
            app.startRun(newMode());
        }
    }

    private static Upgrade cheapest(SaveData save) {
        Upgrade best = null;
        for (Upgrade u : Upgrade.values()) {
            if (save.canBuy(u) && (best == null || u.cost(save.rank(u)) < best.cost(save.rank(best)))) {
                best = u;
            }
        }
        return best;
    }

    /** Opens the hero panel and the world map once, to capture them. */
    private void openPanels(double dt) {
        tap(Keys.VK_H, 60, dt);
        tap(Keys.VK_H, 61, dt);
        for (double at : MAP_KEYS) {
            tap(Keys.VK_M, at, dt);
        }
        if (now(60.5, dt) || now(65, dt)) {
            requestShot();
        }
    }

    /** Presses a key at that time, for 0.2 s. */
    private void tap(int key, double at, double dt) {
        if (now(at, dt)) {
            app.keyH.inject(key, true);
        }
        if (now(at + 0.2, dt)) {
            app.keyH.inject(key, false);
        }
    }

    // ------------------------------------------------------------------ CAPTURES

    /** Capture the next frame (when a shots folder is set). */
    public void requestShot() {
        captureRequested = shots != null;
    }

    public boolean consumeCaptureRequest() {
        boolean r = captureRequested;
        captureRequested = false;
        return r;
    }

    /** Writes the frame the platform just drew as the next frame_NN.png (the platform asked consumeCaptureRequest). */
    public void saveFrame() {
        try {
            File f = new File(shots, String.format("frame_%02d.png", shotIndex++));
            app.savePicture(f);
            System.out.println("[AP] saved " + f.getAbsolutePath());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
