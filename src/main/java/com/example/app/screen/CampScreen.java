package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.SaveData;
import com.example.app.game.Upgrade;
import com.example.app.ui.Gui;

import java.awt.*;

/** Spend Spirit Essence on permanent upgrades between runs. */
public class CampScreen implements Screen {

    private static final Color BACKGROUND_TOP = new Color(24, 30, 46);
    private static final Color BACKGROUND_BOTTOM = new Color(46, 34, 30);
    private static final Color ROW = new Color(36, 42, 58, 220);
    private static final Color PIP_ON = new Color(255, 205, 80);
    private static final Color PIP_OFF = new Color(70, 70, 82);

    private final GameCanvas gc;
    private double time;
    private String flash;
    private double flashTimer;

    public CampScreen(GameCanvas gc) {
        this.gc = gc;
    }

    @Override
    public void update(double dt) {
        time += dt;
        flashTimer -= dt;
    }

    @Override
    public void draw(Graphics2D g2) {
        SaveData save = SaveData.get();
        int w = gc.screenWidth, h = gc.screenHeight;
        g2.setPaint(new GradientPaint(0, 0, BACKGROUND_TOP, 0, h, BACKGROUND_BOTTOM));
        g2.fillRect(0, 0, w, h);
        drawFire(g2, w - 70, 70);

        Gui.text(g2, "Shaman Camp", 24, 50, Gui.H1, Gui.GOLD);
        Gui.text(g2, "Spirit Essence is kept even when you fall. Spend it to grow stronger.", 24, 74, Gui.SMALL, Gui.MUTED);
        Gui.text(g2, "Essence  " + save.essence, 24, 100, Gui.H2, Gui.ESSENCE);

        int y = 116, rowH = 48, x = 20, rw = w - 40;
        for (Upgrade u : Upgrade.values()) {
            int rank = save.rank(u);
            boolean maxed = rank >= u.maxRank;
            g2.setColor(ROW);
            g2.fillRoundRect(x, y, rw, rowH - 6, 10, 10);
            Gui.text(g2, u.displayName, x + 12, y + 19, Gui.BODY_BOLD, Gui.TEXT);
            Gui.text(g2, u.description, x + 12, y + 36, Gui.SMALL, Gui.MUTED);

            // Rank pips
            int pipX = x + 330;
            for (int i = 0; i < u.maxRank; i++) {
                g2.setColor(i < rank ? PIP_ON : PIP_OFF);
                g2.fillRoundRect(pipX + i * 18, y + 14, 14, 14, 4, 4);
            }

            int bw = 130, bx = x + rw - bw - 8;
            String label = maxed ? "Max" : (u.cost(rank) + " essence");
            if (Gui.button(gc, g2, bx, y + 5, bw, rowH - 16, label, !maxed && save.canBuy(u))) {
                save.buy(u);
                flash = u.displayName + " rank " + save.rank(u) + "!";
                flashTimer = 1.5;
            }
            y += rowH;
        }

        if (flashTimer > 0 && flash != null) {
            Gui.textCentered(g2, flash, w / 2, h - 66, Gui.BODY_BOLD, Gui.GOLD);
        }

        int bw = 220, bh = 42, by = h - 54;
        if (Gui.button(gc, g2, w / 2 - bw - 10, by, bw, bh, "Back", true)) {
            gc.showTitle();
        }
        if (Gui.button(gc, g2, w / 2 + 10, by, bw, bh, "Start Adventure", true)) {
            gc.startRun(new AdventureMode());
        }
    }

    private void drawFire(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(90, 60, 40));
        g2.fillRoundRect(cx - 26, cy + 14, 52, 10, 6, 6);
        for (int i = 0; i < 5; i++) {
            double t = time * 6 + i * 1.7;
            int fh = 22 + (int) (Math.sin(t) * 6) + (2 - Math.abs(i - 2)) * 8;
            int fx = cx - 20 + i * 9;
            g2.setColor(new Color(255, 120 + i * 20, 40, 200));
            g2.fillOval(fx, cy + 16 - fh, 12, fh);
            g2.setColor(new Color(255, 230, 120, 180));
            g2.fillOval(fx + 3, cy + 16 - fh / 2, 6, fh / 2);
        }
    }
}
