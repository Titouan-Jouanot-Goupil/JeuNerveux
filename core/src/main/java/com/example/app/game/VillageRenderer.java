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
    private static final Rgb ARROW = Rgb.of(235, 225, 200);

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
        for (Village.Pet pet : self.pets()) {
            if (!pet.isUp()) {
                continue;
            }
            double at = w.time + pet.x();
            drawPet(w, g2, pet.type, pet.x() - camX, pet.y() - camY, (int) (at / TURN) % 2 == 0, Motion.State.IDLE);
        }
    }

    private static void drawPet(World w, Gfx g2, AnimalType type, double x, double y, boolean left, Motion.State does) {
        if (x < -2 * w.ts || y < -2 * w.ts || x > w.host.screenWidth + 2 * w.ts || y > w.host.screenHeight + 2 * w.ts) {
            return;
        }
        Motion motion = g2.art().motion(type);
        Sprite image = g2.art().animal(type, left, Art.V_NORMAL, (int) (type.size * w.ts), motion.loop(motion.has(does) ? does : Motion.State.IDLE, w.time + type.ordinal()));
        g2.drawImage(image, (int) x - image.getWidth() / 2, (int) y - (int) (image.getHeight() * 0.95));
    }

    /** The one that ran away, wherever it is. */
    static void drawLostPet(LostPet pet, World w, Gfx g2, int camX, int camY) {
        if (!pet.isOut() || !pet.rabbit.isUp()) {
            return;
        }
        boolean walks = pet.moves();
        pet.viewX = walks ? WorldRenderer.beside(pet.x() - w.camera.viewX(), pet.viewX) : (int) pet.x() - camX;
        pet.viewY = walks ? WorldRenderer.beside(pet.y() - w.camera.viewY(), pet.viewY) : (int) pet.y() - camY;
        drawPet(w, g2, LostPet.TYPE, pet.viewX, pet.viewY, pet.looksLeft(), walks ? Motion.State.WALK : Motion.State.IDLE);
    }

    private static void drawFence(Fence self, World w, Gfx g2, int camX, int camY, double from, double to) {
        for (Village.Place p : self.pieces) {
            if (p.y() > to) {
                return;
            }
            if (p.y() > from && w.isOnScreen(p.x(), p.y(), w.ts * 2)) {
                g2.drawImage(g2.art().building(p.what()), (int) p.x() - camX - p.what().wide / 2, (int) p.y() - camY - p.what().high + 4);
            }
        }
    }

    /** The guards' arrows, over the creatures. */
    static void drawArrows(Village self, World w, Gfx g2, int camX, int camY) {
        g2.setStroke(3f);
        g2.setColor(ARROW);
        for (Watch.Arrow a : self.watch.arrows) {
            double toX = a.at.x - a.x, toY = a.at.y - a.at.px * 0.35 - a.y, far = Math.max(1, Math.hypot(toX, toY)), way = a.way();
            int x = (int) (a.x + toX * way) - camX, y = (int) (a.y + toY * way) - camY;
            g2.drawLine(x, y, x - (int) (toX / far * w.ts * 0.5), y - (int) (toY / far * w.ts * 0.5));
        }
    }

    /** The fence and those who stand between these two heights of the land, so that who walks before them hides them. */
    static void drawPeople(Village self, World w, Gfx g2, int camX, int camY, double from, double to) {
        drawFence(self.fence, w, g2, camX, camY, from, to);
        for (Village.Villager v : self.people) {
            if (v.isUp() && v.y() > from && v.y() <= to && w.isOnScreen(v.x(), v.y(), w.ts * 2)) {
                Sprite image = g2.art().villager(v.who(), pose(self, v, w.time), looksLeft(v, w.player, w.ts));
                int x = (int) v.x() - camX, y = (int) v.y() - camY, wide = image.getWidth();
                g2.setColor(0, 0, 0, 70);
                g2.fillOval(x - wide / 4, y - 6, wide / 2, 12);
                g2.drawImage(image, x - wide / 2, y - (int) (image.getHeight() * 0.95));
            }
        }
    }

    private static int pose(Village self, Village.Villager v, double time) {
        int bow = self.watch.bow(v);
        if (bow != 0) {
            return bow > 0 ? Art.VILLAGER_UP : Art.VILLAGER_DOWN;
        }
        // Not all at once, nor two guards
        double at = (time + v.who().ordinal() * 1.3 + (v.who() == Person.GUARD ? (v.x() + v.y()) % GESTURE : 0)) % GESTURE;
        if (at < HAND) {
            return Art.VILLAGER_UP;
        }
        return at < 2 * HAND ? Art.VILLAGER_DOWN : (int) (at / BREATH) % 2 == 0 ? Art.VILLAGER_REST : Art.VILLAGER_BREATH;
    }

    private static boolean looksLeft(Village.Villager v, Unit shaman, int ts) {
        boolean near = shaman != null && shaman.distanceTo(v.x(), v.y()) < SEEN_TILES * ts;
        return near ? shaman.x < v.x() : v.who().looksLeft;
    }

    /** Their names, a mark over who has a quest to give or waits for one, and the key to talk to the one close enough. */
    static void drawNames(Village self, Quests quests, World w, Gfx g2, int camX, int camY) {
        if (w.player == null || !Shown.is("show.people_names", w)) {
            return;
        }
        Village.Villager near = self.near(w.player);
        for (Village.Villager v : self.people) {
            if (v.isUp() && w.player.distanceTo(v.x(), v.y()) < SEEN_TILES * w.ts && w.isOnScreen(v.x(), v.y(), w.ts)) {
                int x = (int) v.x() - camX, y = (int) v.y() - camY, top = y - (int) (v.who().size * w.ts) - 6;
                Ui.textCentered(g2, v.who().displayName(), x + 1, top + 1, TextStyle.SMALL_BOLD, Rgb.of(0, 0, 0, 160));
                Ui.textCentered(g2, v.who().displayName(), x, top, TextStyle.SMALL_BOLD, v.who().color);
                String mark = quests.calls(v.who(), Quests.Stage.READY) ? "?" : quests.calls(v.who(), Quests.Stage.NEW) ? "!" : null;
                if (mark != null) {
                    int bob = (int) Math.round(Math.sin(w.time * 3) * 2);
                    Ui.textCentered(g2, mark, x + 1, top - 17 + bob, TextStyle.H2, Rgb.of(0, 0, 0, 160));
                    Ui.textCentered(g2, mark, x, top - 18 + bob, TextStyle.H2, Ui.GOLD);
                }
                if (v == near && Shown.is("show.hud_prompts", w)) {
                    Ui.textCentered(g2, "[" + w.host.input.name(Action.TALK) + "] Talk", x, y + 18, TextStyle.SMALL_BOLD, Palette.WHITE);
                }
            }
        }
    }
}
