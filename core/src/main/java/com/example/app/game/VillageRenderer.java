package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Motion;
import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;

/** Drawing of {@link Village}: what is built there on the ground, its people among the creatures, their names over all. */
final class VillageRenderer {

    /** Seconds between two breaths, between two gestures of the hand, and how long a hand stays up, then down. */
    private static final double BREATH = 0.9, GESTURE = 4.2, HAND = 0.38;
    /** Seconds a pet looks the same way. */
    private static final double TURN = 5;
    /** Names show from this near (tiles), and they turn to the shaman. */
    private static final double SEEN_TILES = 6;

    private VillageRenderer() {
    }

    static void drawGround(Village self, World w, Gfx g2, int camX, int camY) {
        for (Village.Place p : self.places) {
            if (w.isOnScreen(p.x(), p.y(), w.ts * 3)) {
                Building b = p.what();
                int x = (int) p.x() - camX, y = (int) p.y() - camY;
                if (b != Building.PEN) {
                    g2.setColor(0, 0, 0, 60);
                    g2.fillOval(x - b.wide / 2 + 4, y - 9, b.wide - 8, 16);
                }
                g2.drawImage(g2.art().building(b), x - b.wide / 2, y - b.high + 4);
            }
        }
        for (Village.Pet pet : self.pets) {
            if (w.isOnScreen(pet.x(), pet.y(), w.ts)) {
                Motion motion = g2.art().motion(pet.type());
                double at = w.time + pet.x();
                Sprite image = g2.art().animal(pet.type(), (int) (at / TURN) % 2 == 0, Art.V_NORMAL, (int) (pet.type().size * w.ts), motion.loop(Motion.State.IDLE, at));
                g2.drawImage(image, (int) pet.x() - camX - image.getWidth() / 2, (int) pet.y() - camY - (int) (image.getHeight() * 0.95));
            }
        }
    }

    /** Those who stand between these two heights of the land, so that who walks before them hides them. */
    static void drawPeople(Village self, World w, Gfx g2, int camX, int camY, double from, double to) {
        for (Village.Villager v : self.people) {
            if (v.y() > from && v.y() <= to && w.isOnScreen(v.x(), v.y(), w.ts * 2)) {
                Sprite image = g2.art().villager(v.who(), pose(v.who(), w.time), looksLeft(v, w.player, w.ts));
                int x = (int) v.x() - camX, y = (int) v.y() - camY, wide = image.getWidth();
                g2.setColor(0, 0, 0, 70);
                g2.fillOval(x - wide / 4, y - 6, wide / 2, 12);
                g2.drawImage(image, x - wide / 2, y - (int) (image.getHeight() * 0.95));
            }
        }
    }

    private static int pose(Person who, double time) {
        double at = (time + who.ordinal() * 1.3) % GESTURE;
        if (at < HAND) {
            return Art.VILLAGER_UP;
        }
        return at < 2 * HAND ? Art.VILLAGER_DOWN : (int) (at / BREATH) % 2 == 0 ? Art.VILLAGER_REST : Art.VILLAGER_BREATH;
    }

    private static boolean looksLeft(Village.Villager v, Unit shaman, int ts) {
        boolean near = shaman != null && shaman.distanceTo(v.x(), v.y()) < SEEN_TILES * ts;
        return near ? shaman.x < v.x() : v.who().looksLeft;
    }

    /** Their names, and the key to talk to the one close enough. */
    static void drawNames(Village self, World w, Gfx g2, int camX, int camY) {
        if (w.player == null || !Shown.is("show.people_names", w)) {
            return;
        }
        Village.Villager near = self.near(w.player);
        for (Village.Villager v : self.people) {
            if (w.player.distanceTo(v.x(), v.y()) < SEEN_TILES * w.ts && w.isOnScreen(v.x(), v.y(), w.ts)) {
                int x = (int) v.x() - camX, y = (int) v.y() - camY, top = y - (int) (v.who().size * w.ts) - 6;
                Ui.textCentered(g2, v.who().displayName(), x + 1, top + 1, TextStyle.SMALL_BOLD, Rgb.of(0, 0, 0, 160));
                Ui.textCentered(g2, v.who().displayName(), x, top, TextStyle.SMALL_BOLD, v.who().color);
                if (v == near && Shown.is("show.hud_prompts", w)) {
                    Ui.textCentered(g2, "[" + w.host.input.name(Action.TALK) + "] Talk", x, y + 18, TextStyle.SMALL_BOLD, Palette.WHITE);
                }
            }
        }
    }
}
