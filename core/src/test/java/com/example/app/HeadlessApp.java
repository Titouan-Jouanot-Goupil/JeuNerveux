package com.example.app;

import com.example.app.core.Gfx;
import com.example.app.core.UiFile;
import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;
import com.example.app.music.Track;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.screen.App;
import com.example.app.screen.PlayScreen;
import com.example.app.screen.Screen;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The game without a window, a picture or a sound: its rules, screens and autopilot, one step at a time. */
final class HeadlessApp extends App {

    private boolean over;
    /** What the loudspeaker was told to play, in order; null: silence. */
    final List<Track> played = new ArrayList<>();
    private Screen shown;

    HeadlessApp() {
        super(new Keyboard(), new Mouse());
        UiFile.apply(Map.of());     // the game's own rules, whatever the UI editor saved in the project
    }

    void start() {
        begin();
    }

    @Override
    public void setScreen(Screen next) {
        super.setScreen(next);
        shown = next;
    }

    /** An adventure on this save, the world built first when needed, played for one step. */
    static HeadlessApp adventure(SaveData save) {
        HeadlessApp app = new HeadlessApp();
        app.begin();
        app.startAdventure();
        long until = System.nanoTime() + 60_000_000_000L;
        while (app.shown.world() == null) {
            app.steps(1);
            Checks.isTrue("the world is ready within a minute", System.nanoTime() < until);
        }
        app.steps(1);
        return app;
    }

    World world() {
        return shown.world();
    }

    void steps(int n) {
        for (int i = 0; i < n; i++) {
            keyH.beginFrame(true);
            mouseH.beginFrame(true);
            update();
        }
    }

    /** The name of the menu open over the run. */
    String menu() {
        try {
            var menu = PlayScreen.class.getDeclaredField("menu");
            menu.setAccessible(true);
            return menu.get(shown).toString();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** That key pressed and let go. */
    void press(int key) {
        keyH.inject(key, true);
        steps(1);
        keyH.inject(key, false);
        steps(1);
    }

    /** A left click at (x, y) of a run's menus, drawn nowhere for their buttons to answer, then one more step. */
    void click(int x, int y) {
        mouseH.moveTo(x, y);
        mouseH.injectClick();
        steps(1);
        ((PlayScreen) shown).drawMenus(NOWHERE);
        steps(1);
    }

    private static final Gfx NOWHERE = (Gfx) Proxy.newProxyInstance(Gfx.class.getClassLoader(), new Class<?>[]{Gfx.class},
            (picture, method, arguments) -> method.getReturnType() == int.class ? 0 : null);

    boolean over() {
        return over;
    }

    @Override
    public int getFps() {
        return 60;
    }

    @Override
    public double getWorstFrameMs() {
        return 0;
    }

    @Override
    protected void music(Track track) {
        played.add(track);
    }

    @Override
    protected void toggleFullscreen() {
    }

    @Override
    public void quit() {
        over = true;
    }

    @Override
    public void closeWindow() {
        over = true;
    }

    @Override
    public void savePicture(File file) {
    }
}
