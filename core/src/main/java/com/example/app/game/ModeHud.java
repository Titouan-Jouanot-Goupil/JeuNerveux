package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Marked;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.world.WorldInfo;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The game modes' HUD: the boss bar or a boss call's timer, the banners, the trade and camp prompts, the cycle lines, the
 * Endless panel. Moved word for word from the modes' renderers; drawn through {@code core.Gfx}, so every platform shows it.
 */
public final class ModeHud {

    /** Between two things received. */
    private static final String BETWEEN = "   ";

    private ModeHud() {
    }

    /** Extra HUD drawn on top of the world. */
    public static void drawHud(GameMode self, Gfx g) {
        if (self instanceof AdventureMode a) {
            drawHud(a, g);
        } else if (self instanceof EndlessMode e) {
            drawHud(e, g);
        }
    }

    private static void drawHud(AdventureMode self, Gfx g) {
        int cx = self.w.host.screenWidth / 2;

        // Boss health bar when a boss or a side gate's mini boss is close or fighting
        Unit[] big = Arrays.copyOf(self.spawner.bosses, self.spawner.bosses.length + self.spawner.guards.length + 1);
        System.arraycopy(self.spawner.guards, 0, big, self.spawner.bosses.length, self.spawner.guards.length);
        big[big.length - 1] = self.phoenix.unit();
        boolean bar = false;
        for (Unit b : big) {
            if (self.faces(b) && Shown.is("show.hud_boss_bar", self.w)) {
                int bx = 274, bw = self.w.host.screenWidth - bx - 22, by = 18;
                Ui.panel(g, bx - 10, by - 6, bw + 20, 44);
                Ui.textCentered(g, self.w.nameOf(b.type), bx + bw / 2, by + 12, TextStyle.BODY_BOLD, Rgb.of(255, 140, 120));
                Ui.bar(g, bx, by + 18, bw, 12, b.hpRatio(), Rgb.of(200, 40, 40), Rgb.of(50, 15, 15, 220));
                bar = true;
                break;
            }
        }
        if (!bar && Shown.is("show.hud_boss_timer", self.w)) {
            drawHud(self.bossCall, g);     // the timer of a boss being called back
        }

        if (self.bannerTimer > 0 && self.bannerTitle != null && Shown.is("show.hud_banners", self.w)) {
            float alpha = (float) Math.min(1, self.bannerTimer);
            Object old = g.getComposite();
            g.setAlpha(alpha);
            Ui.textCentered(g, self.bannerTitle, cx, 130,
                    Ui.fitting(g, self.bannerTitle, self.w.host.screenWidth - 40, TextStyle.H1, TextStyle.H2), Ui.GOLD);
            int stars = self.bannerStars * STAR_STEP;
            for (int i = 0; i < self.bannerStars; i++) {
                Ui.star(g, cx + g.stringWidth(TextStyle.BODY_BOLD, self.bannerSub) / 2 - stars / 2 + STAR_STEP + i * STAR_STEP, 151, 9);
            }
            Ui.textCentered(g, self.bannerSub, cx - stars / 2, 158,
                    Ui.fitting(g, self.bannerSub, self.w.host.screenWidth - 40, TextStyle.BODY_BOLD, TextStyle.SMALL_BOLD), Ui.TEXT);
            drawRewards(self.bannerRewards, g, cx, self.bannerSub.isEmpty() ? 158 : 184, self.w.host.screenWidth - 40);
            g.setComposite(old);
        }

        boolean onMap = Minimap.of(self.w).isWorldMap();
        if (!self.w.ending && !onMap && Shown.is("show.hud_prompts", self.w)) {
            drawPrompt(self, g, cx);
        }
        int y = Hud.belowPanel(self.w);
        if (!onMap && Shown.is("show.hud_quest", self.w)) {
            y += drawQuest(self.quests(), self.w, g, y);
        }
        if (!onMap && Shown.is("show.hud_gate_keys", self.w)) {
            y += drawGateKeys(self, g, y);
        }
        if (Shown.is("show.hud_cycle", self.w)) {
            drawCycle(self, g, y);
        }
    }

    /** From one gold star to the next. */
    private static final int STAR_STEP = 20;

    /** What a key does here: trade with the merchants close by, else what a camp hut is for. */
    private static void drawPrompt(AdventureMode self, Gfx g, int cx) {
        int flock = self.merchants.tradeable();
        int y = self.w.host.screenHeight - (self.w.host.input.touch ? 44 : 118);      // over the abilities, that a touch screen has beside
        if (flock >= 0) {
            String prompt = self.w.host.input.before(Action.INTERACT) + "Trade with the " + Merchants.NAMES[flock];
            drawHint(g, cx, y, List.of(prompt), Merchants.COLORS[flock]);
        } else if (self.atCampHut()) {
            drawHutPrompt(self.w, g, cx, y);
        }
    }

    /** What the keys open at a hut: on one line if it stays clear of the orders on the left and of the small map, else the camp under the rest. */
    private static void drawHutPrompt(World w, Gfx g, int cx, int y) {
        String camp = w.host.input.before(Action.CAMP) + "Camp upgrades", rest = besideCamp(w), whole = rest + camp;
        boolean two = !rest.isEmpty() && g.stringWidth(TextStyle.BODY_BOLD, whole) + 28 > w.host.screenWidth - 2 * BESIDE;
        drawHint(g, cx, y, two ? List.of(rest.strip(), camp) : List.of(whole), Rgb.of(140, 220, 140));
    }

    /** These lines in a box as wide as they need, the last one at that height. */
    private static void drawHint(Gfx g, int cx, int y, List<String> lines, Rgb color) {
        int width = 340, line = 18, top = y - (lines.size() - 1) * line;
        for (String text : lines) {
            width = Math.max(width, g.stringWidth(TextStyle.BODY_BOLD, text) + 20);
        }
        Ui.panel(g, cx - width / 2, top, width, 30 + y - top);
        for (int i = 0; i < lines.size(); i++) {
            Ui.textCentered(g, lines.get(i), cx, top + 20 + i * line, TextStyle.BODY_BOLD, color);
        }
    }

    /** What the orders take at the left of the screen, and the small map at its right. */
    private static final int BESIDE = 200;

    private static String besideCamp(World w) {
        String prompt = "";
        if (Shown.is("show.class_menu", w)) {
            prompt = w.host.input.before(Action.CLASS) + (w.bonus.build().shamanClass() == null ? "Choose your class" : w.bonus.build().hasToChoose() ? "Choose your power" : "Class") + "   " + prompt;
        }
        if (w.heroes.unlockedCount() > 0 && Shown.is("show.heroes_menu", w)) {
            prompt = w.host.input.before(Action.HEROES) + "Heroes   " + prompt;
        }
        return prompt;
    }

    /** The quest followed, what to do now, and which of how many it is; the height it takes. */
    private static int drawQuest(Quests quests, World w, Gfx g, int y) {
        String quest = quests.followed();
        if (quest == null) {
            return 0;
        }
        int x = 10, width = 240, line = 16;
        List<String> open = quests.open();
        List<Marked.Line> now = Marked.wrap(g, quests.now(quest), TextStyle.SMALL, width - 24);
        int height = 30 + now.size() * line + (open.size() > 1 ? line : 0);
        Rgb plain = quests.stage(quest) == Quests.Stage.READY ? Ui.GOLD : Ui.TEXT;
        Ui.panel(g, x, y, width, height);
        Ui.text(g, Ui.fit(g, Quests.name(quest), TextStyle.SMALL_BOLD, width - 24), x + 12, y + 19, TextStyle.SMALL_BOLD, Ui.GOLD);
        for (int i = 0; i < now.size(); i++) {
            Marked.draw(g, now.get(i), x + 12, y + 35 + i * line, TextStyle.SMALL, plain, HIGHLIGHT);
        }
        if (open.size() > 1) {
            String which = "Quest " + (open.indexOf(quest) + 1) + "/" + open.size() + (w.host.input.touch ? "  tap: next" : "  [" + w.host.input.name(Action.NEXT_QUEST) + "] next");
            Ui.text(g, which, x + 12, y + 35 + now.size() * line, TextStyle.SMALL, Ui.MUTED);
            if (w.host.input.touch && w.host.input.pointer.clicked() && Ui.hover(w.host.input, x, y, width, height)) {
                w.host.input.pointer.consumeClick();
                w.host.input.later(quests::followNext);
            }
        }
        return height + 6;
    }

    /** The important words under a quest's name, which is gold itself. */
    private static final Rgb HIGHLIGHT = Rgb.of(150, 235, 160);

    private static final int KEY_ROW = 22;
    /** The side gates' colour on the maps. */
    private static final Rgb SIDE_GATE = Rgb.of(80, 230, 255);

    /** What the player holds of the keys of the gates, a line each, blue for a side gate, grey text until whole; the height it takes. */
    private static int drawGateKeys(AdventureMode self, Gfx g, int y) {
        double[] keys = SaveData.get().keys;
        List<WorldInfo.Gate> held = self.info().gates.stream().filter(gate -> keys[gate.id] > 0).toList();
        if (held.isEmpty()) {
            return 0;
        }
        List<String> places = self.keys().places(held);
        int longest = places.stream().mapToInt(place -> g.stringWidth(TextStyle.SMALL_BOLD, "Key to " + place)).max().orElse(0);
        int x = 10, width = Math.clamp(longest + 48L, 240, 340), height = held.size() * KEY_ROW + 8;
        Ui.panel(g, x, y, width, height);
        int row = y + 4;
        for (int i = 0; i < held.size(); i++) {
            WorldInfo.Gate gate = held.get(i);
            String part = Text.fraction(keys[gate.id]);
            boolean whole = part.equals("1");
            Rgb color = gate.route ? Ui.GOLD : SIDE_GATE;
            drawKey(g, x + 10, row + 11, color);
            String text = (whole ? "Key" : part) + " to " + places.get(i);
            Ui.text(g, Ui.fit(g, text, TextStyle.SMALL_BOLD, width - 48), x + 38, row + 16, TextStyle.SMALL_BOLD,
                    whole ? color : Ui.MUTED);
            row += KEY_ROW;
        }
        return height + 6;
    }

    /** A key lying down, its ring on the left, 20 pixels wide, its middle on y. */
    private static void drawKey(Gfx g, int x, int y, Rgb color) {
        g.setColor(color);
        g.setStroke(2.5f);
        g.drawOval(x, y - 4, 8, 8);
        g.fillRect(x + 9, y - 1, 11, 2);
        g.fillRect(x + 14, y + 1, 2, 3);
        g.fillRect(x + 18, y + 1, 2, 4);
    }

    private static void drawCycle(AdventureMode self, Gfx g, int ly) {
        SaveData save = SaveData.get();
        if (save.cycleWon) {
            Ui.text(g, "Victory! Cycle " + (save.cycle + 2) + " starts when this run ends", 16, ly + 38, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (save.cycle > 0) {
            Ui.text(g, "Cycle " + (save.cycle + 1) + "  (enemies +" + (int) Math.round((self.w.enemyMul - 1) * 100) + "%)", 16,
                    ly + 20, TextStyle.SMALL_BOLD, Rgb.of(255, 120, 90));
        }
    }

    /** Side by side, each in the colour of what it is worth. */
    private static void drawRewards(List<Rank.Reward> rewards, Gfx g, int cx, int y, int width) {
        String all = rewards.stream().map(Rank.Reward::text).collect(Collectors.joining(BETWEEN));
        TextStyle font = Ui.fitting(g, all, width, TextStyle.BODY_BOLD, TextStyle.SMALL_BOLD);
        int x = cx - g.stringWidth(font, all) / 2;
        for (Rank.Reward r : rewards) {
            Ui.text(g, r.text(), x, y, font, r.rank().color());
            x += g.stringWidth(font, r.text() + BETWEEN);
        }
    }

    private static void drawHud(EndlessMode self, Gfx g) {
        if (Shown.is("show.hud_wave", self.w)) {
            drawWave(self, g);
        }
        if (self.bannerTimer > 0 && self.banner != null && Shown.is("show.hud_banners", self.w)) {
            Object old = g.getComposite();
            g.setAlpha((float) Math.min(1, self.bannerTimer));
            Ui.textCentered(g, self.banner, self.w.host.screenWidth / 2, 140,
                    Ui.fitting(g, self.banner, self.w.host.screenWidth - 40, TextStyle.H1, TextStyle.H2), Ui.GOLD);
            g.setComposite(old);
        }
    }

    private static void drawWave(EndlessMode self, Gfx g) {
        String wave = "Wave " + Math.max(1, self.wave);
        String next = self.clearTimer >= 0 ? "Next wave soon" : "Next wave " + (int) Math.ceil(Math.max(0, self.waveTimer)) + "s";
        String counts = "Enemies " + self.waveAlive + "   Score " + self.score();
        // 180 pixels wide, wider to the left for a wider font (libGDX's pixel font)
        int width = Math.max(180,
                24 + Math.max(g.stringWidth(TextStyle.H2, wave),
                Math.max(g.stringWidth(TextStyle.SMALL, next), g.stringWidth(TextStyle.SMALL, counts))));
        int x = self.w.host.screenWidth - 10 - width, y = 10;
        Ui.panel(g, x, y, width, 74);
        Ui.text(g, wave, x + 12, y + 26, TextStyle.H2, Ui.GOLD);
        Ui.text(g, next, x + 12, y + 46, TextStyle.SMALL, Ui.TEXT);
        Ui.text(g, counts, x + 12, y + 64, TextStyle.SMALL, Ui.MUTED);
    }

    /** The timer, where the boss's health bar will be. */
    private static void drawHud(BossCall self, Gfx g) {
        if (self.at() == null) {
            return;
        }
        double left = self.left();
        int bx = 274, bw = self.w.host.screenWidth - bx - 22, by = 18;
        Ui.panel(g, bx - 10, by - 6, bw + 20, 44);
        Ui.textCentered(g, self.w.nameOf(self.type(self.at())) + " appears in " + (int) Math.ceil(left) + " s", bx + bw / 2,
                by + 12, TextStyle.BODY_BOLD, self.at().boss() ? Rgb.of(255, 140, 120) : BossCall.MINI);
        Ui.bar(g, bx, by + 18, bw, 12, 1 - left / BossCall.SECONDS, self.at().boss() ? BossCall.BOSS
                : BossCall.MINI, Rgb.of(50, 25, 15, 220));
    }
}
