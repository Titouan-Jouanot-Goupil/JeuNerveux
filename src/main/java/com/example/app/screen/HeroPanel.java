package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.AnimalType;
import com.example.app.game.Assets;
import com.example.app.game.HeroRoster;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import java.awt.*;

/** Overlay (key H) to deploy or recall hero animals. The world is paused while it is open. */
public final class HeroPanel {

    private static final Color LOCKED = new Color(30, 32, 40, 230);
    private static final Color READY = new Color(48, 56, 74);
    private static final Color DEPLOYED = new Color(70, 62, 30);

    private HeroPanel() {
    }

    public static void draw(GameCanvas gc, Graphics2D g2, World w) {
        HeroRoster r = w.heroes;
        Gui.dim(g2, gc.screenWidth, gc.screenHeight, 150);
        int pw = 700, ph = 470, px = (gc.screenWidth - pw) / 2, py = 50;
        Gui.panel(g2, px, py, pw, ph);
        Gui.textCentered(g2, "Heroes  " + r.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED + " deployed",
                gc.screenWidth / 2, py + 38, Gui.H2, Gui.GOLD);
        Gui.textCentered(g2, "Defeat " + HeroRoster.UNLOCK_KILLS + " animals of a kind to unlock its hero. "
                + "More kills make it stronger. Click to deploy / recall.", gc.screenWidth / 2, py + 60, Gui.SMALL, Gui.MUTED);

        int cols = 4, cw = 160, ch = 86, gap = 10;
        int gx = px + (pw - (cols * cw + (cols - 1) * gap)) / 2, gy = py + 78;
        int i = 0;
        for (AnimalType t : AnimalType.CAPTURABLE) {
            int cx = gx + (i % cols) * (cw + gap);
            int cy = gy + (i / cols) * (ch + gap);
            i++;
            boolean unlocked = r.isUnlocked(t);
            boolean deployed = r.deployed[t.ordinal()];
            boolean hover = unlocked && Gui.hover(gc, cx, cy, cw, ch);

            g2.setColor(!unlocked ? LOCKED : (deployed ? DEPLOYED : READY));
            g2.fillRoundRect(cx, cy, cw, ch, 10, 10);
            g2.setColor(hover ? Gui.GOLD : (deployed ? new Color(200, 170, 70) : new Color(90, 90, 100)));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(cx, cy, cw, ch, 10, 10);

            Image icon = Assets.animal(t, false, Assets.V_NORMAL, 54);
            if (!unlocked) {
                Composite old = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.25f));
                g2.drawImage(icon, cx + 4, cy + 16, null);
                g2.setComposite(old);
            } else {
                g2.drawImage(icon, cx + 4, cy + 16, null);
            }

            int kills = r.kills[t.ordinal()];
            Gui.text(g2, t.displayName, cx + 62, cy + 22, Gui.BODY_BOLD, unlocked ? Gui.TEXT : Gui.MUTED);
            if (!unlocked) {
                Gui.text(g2, "Kills " + kills + "/" + HeroRoster.UNLOCK_KILLS, cx + 62, cy + 44, Gui.SMALL, Gui.MUTED);
                Gui.text(g2, "Locked", cx + 62, cy + 64, Gui.SMALL, Gui.MUTED);
            } else {
                Gui.text(g2, String.format("Power x%.2f", r.power(t)), cx + 62, cy + 42, Gui.SMALL_BOLD, Gui.GOLD);
                Gui.text(g2, "Kills " + kills, cx + 62, cy + 58, Gui.SMALL, Gui.TEXT);
                String status;
                if (!deployed) {
                    status = "Ready";
                } else if (r.respawnLeft(t) > 0) {
                    status = "Back in " + (int) Math.ceil(r.respawnLeft(t)) + "s";
                } else {
                    status = "Deployed";
                }
                Gui.text(g2, status, cx + 62, cy + 76, Gui.SMALL, deployed ? new Color(255, 225, 120) : Gui.MUTED);
            }

            if (hover && gc.mouseH.leftClickClicked) {
                gc.mouseH.consumeLeftClick();
                if (deployed) {
                    r.recall(t);
                } else {
                    r.deploy(t);
                }
            }
        }
        Gui.textCentered(g2, "[H] or [Esc] to close", gc.screenWidth / 2, py + ph - 14, Gui.SMALL, Gui.MUTED);
    }
}
