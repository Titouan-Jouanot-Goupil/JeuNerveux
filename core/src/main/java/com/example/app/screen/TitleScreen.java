package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.DevMode;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.DevKeys;
import com.example.app.game.Achievements;
import com.example.app.game.EndlessMode;
import com.example.app.game.Language;
import com.example.app.game.Records;
import com.example.app.game.TitleMode;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;
import com.example.app.handler.Keybinds;
import com.example.app.utils.GameVersion;

public class TitleScreen implements Screen {

    private static final String WORDS = "Guide";

    private final App app;
    private final World world;

    @Override
    public World world() {
        return world;
    }

    private final ControlsPanel controls = new ControlsPanel();
    private final GraphicsPanel graphics = new GraphicsPanel();
    private boolean achievements, words;
    /** The language just chosen could be written down. */
    private boolean languageKept = true;

    public TitleScreen(App app) {
        this.app = app;
        world = new World(app.host, new TitleMode());
        world.start();
    }

    @Override
    public void update(double dt) {
        DevKeys.checkSecret(app);
        DevMode.noticeTimer = Math.max(0, DevMode.noticeTimer - dt);
        world.update(dt);
        if ((achievements || words) && app.keyH.backPressed()) {
            achievements = words = false;
        }
    }

    @Override
    public void draw(Gfx g) {
        WorldRenderer.draw(world, g);
        // The controls, the graphics and the achievements are see-through: the title's texts are not drawn under them
        if (controls.isOpen()) {
            controls.draw(app, g);
            return;
        }
        if (graphics.isOpen()) {
            graphics.draw(app, g, world);
            return;
        }
        if (achievements) {
            AchievementsPanel.draw(app, g, null, () -> achievements = false);
            return;
        }
        if (words) {
            WordsPanel.draw(app, g, () -> words = false);
            return;
        }
        Ui.dim(g, app.screenWidth, app.screenHeight, 110);

        drawLanguage(g);
        int cx = app.screenWidth / 2;
        Ui.textCentered(g, GameVersion.NAME, cx, 120, TextStyle.TITLE, Ui.GOLD);
        Ui.textCentered(g, "Tame the wild. Lead the pack.", cx, 158, TextStyle.BODY, Ui.TEXT);
        if (DevMode.noticeTimer > 0) {
            Ui.textCentered(g, "Debug mode unlocked: F12 panel, F10 overlays (this session)", cx, 190, TextStyle.BODY_BOLD,
                    Rgb.of(120, 230, 140));
        }
        if (app.news != null) {
            Ui.textCenteredFit(g, app.news, cx, 178, app.screenWidth - 40, TextStyle.SMALL, Ui.GOLD);
        }
        Ui.keysHint(g, app.keyH, "Move " + Keybinds.first(Action.UP) + Keybinds.first(Action.LEFT) + Keybinds.first(Action.DOWN)
                + Keybinds.first(Action.RIGHT) + "   Dash " + Keybinds.first(Action.DASH) + "   Abilities "
                + Keybinds.first(Action.RALLY) + "-" + Keybinds.first(Action.SPIRIT_BOLT) + "   Heroes "
                + Keybinds.first(Action.HEROES) + "   Bestiary " + Keybinds.first(Action.BESTIARY) + "   Map "
                + Keybinds.first(Action.MAP) + "   Music " + Keybinds.first(Action.MUSIC), cx, app.screenHeight - 44);
        Records records = Records.get();
        if (records.endlessRuns > 0 || records.endlessBestScore > 0) {
            Ui.text(g, "Endless best " + records.endlessBestScore + " (wave " + records.endlessBestWave + ")", 16,
                    app.screenHeight - 16, TextStyle.SMALL, Ui.MUTED);
        }
        String version = "v" + GameVersion.get();
        Ui.text(g, version, app.screenWidth - 16 - g.stringWidth(TextStyle.SMALL, version), app.screenHeight - 16,
                TextStyle.SMALL, Ui.MUTED);

        // Every button in the same font: wide enough for the widest label in Ui.button's font for a button 40 high or more. 280
        // fits them all on the desktop; libGDX's pixel font is wider, where a label that did not fit got a smaller font. The
        // achievements' label is measured full, so the buttons keep their width as the count grows
        int total = Achievements.Id.values().length, widest = 0;
        for (String label : new String[]{"Adventure", "Endless Survival", "Controls",
                "Achievements (" + total + "/" + total + ")", WORDS, "Quit"}) {
            widest = Math.max(widest, g.stringWidth(TextStyle.H2, label));
        }
        int bw = Math.max(280, widest + 24), bh = 42, step = bh + 8, x = cx - bw / 2, y = 200;
        Ui.button(g, app.keyH, x, y, bw, bh, "Adventure", true, () -> app.setScreen(new SaveSlotsScreen(app)));
        y += step;
        Ui.button(g, app.keyH, x, y, bw, bh, "Endless Survival", true, () -> app.startRun(new EndlessMode()));
        y += step;
        int half = (bw - 10) / 2;
        Ui.button(g, app.keyH, x, y, half, bh, "Controls", true, controls::open);
        Ui.button(g, app.keyH, x + bw - half, y, half, bh, "Graphics", true, graphics::open);
        y += step;
        Ui.button(g, app.keyH, x, y, bw, bh, "Achievements (" + Achievements.get().count() + "/" + total + ")", true,
                () -> achievements = true);
        y += step;
        Ui.button(g, app.keyH, x, y, bw, bh, WORDS, true, () -> words = true);
        y += step;
        Ui.button(g, app.keyH, x, y, bw, bh, "Quit", true, app::quit);
    }

    /** In the corner, the other language by its own name: whoever cannot read this one finds it. */
    private void drawLanguage(Gfx g) {
        int width = 120, x = app.screenWidth - 16 - width;
        Ui.button(g, app.keyH, x, 14, width, 30, Language.now().other().label, true, () -> languageKept = Language.now().other().choose());
        if (!languageKept) {
            Ui.textRight(g, "The language could not be saved: is the disk full?", x + width, 60, TextStyle.SMALL_BOLD, Rgb.of(235, 90, 80));
        }
    }
}
