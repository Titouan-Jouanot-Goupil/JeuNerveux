package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Difficulty;
import com.example.app.game.bots.Diplomacy;
import com.example.app.game.bots.Personality;
import com.example.app.game.bots.RivalSave;

import java.util.Collections;
import java.util.Properties;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** How rivals treat the player and each other at each difficulty, whatever their personality. */
final class DifficultyTest {

    private static final int ME = Unit.TEAM_PLAYER;

    private World w;
    private Diplomacy d;

    @Check("what a rival is said to do, and its first words, promise no help where rivals never ally with the player, nor an attack on Easy")
    void wordsKept() {
        for (Personality p : Personality.values()) {
            for (Difficulty hard : new Difficulty[]{Difficulty.HARD, Difficulty.ABOMINATION}) {
                String said = p.described(hard) + p.greeting(hard);
                isTrue(hard + " " + p + ": " + said, !said.matches(".*([Aa]lliance|truce|hire it|Hello|Looking).*"));
            }
            isTrue("Easy " + p, !p.described(Difficulty.EASY).matches(".*(any shaman|the attacker).*"));
        }
    }

    /** The five rivals of a new save, 100 tiles from the player and from each other, each with that many bears. */
    private void play(Difficulty difficulty, int bears) {
        SaveData save = SaveData.create(6);
        save.bots.setProperty("bots.count", "5");
        save.bots.setProperty("bots.maxStartZone", "1");
        difficulty.choose(save.bots);
        w = HeadlessApp.adventure(save).world();
        d = w.diplomacy;
        save.gold = 1e9;
        for (BotShaman b : w.bots) {
            b.stored.clear();
            b.stored.addAll(Collections.nCopies(bears, AnimalType.BEAR));
            away(b);
        }
    }

    private void away(BotShaman b) {
        b.x = w.player.x + 100 * (b.index + 1) * w.ts;
        b.y = w.player.y;
    }

    /** That rival alone beside the player for a while: every decision it can take about him. */
    private void meet(BotShaman b) {
        b.x = w.player.x + 5 * w.ts;
        for (int s = 0; s < 400; s++) {
            w.time++;
            d.update(1);
        }
    }

    @Check("easy: no rival ever attacks the player, not even a Traitor allied to him or a Vengeful he hit")
    void easyNeverAttacks() {
        play(Difficulty.EASY, 10);
        for (BotShaman b : w.bots) {
            meet(b);
            isTrue(b.personality + " starts no fight", !d.hostile(b.team, ME) && d.challengeOf(b.team) != ME);
            d.onAttack(ME, b.team);
            isTrue(b.personality + " defends itself", d.hostile(b.team, ME));
            d.onAttack(b.team, ME);
            w.time += Diplomacy.DEFEND_SECONDS + 1;
            isTrue(b.personality + " leaves it there", !d.hostile(b.team, ME));
            away(b);
        }
    }

    @Check("easy: a Traitor allied to a weaker player neither betrays him nor earns him the betrayal's achievement")
    void easyTraitorStays() {
        play(Difficulty.EASY, 10);
        HeadlessApp.noAchievements();
        BotShaman traitor = w.bots.stream().filter(b -> b.personality == Personality.TRAITOR).findFirst().orElseThrow();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 100;
        traitor.x = w.player.x + 3 * w.ts;
        traitor.y = w.player.y;
        d.ally(traitor.team, ME, 1e6);
        for (int s = 0; s < 10; s++) {
            w.time++;
            d.update(1);
        }
        isTrue("far stronger than him", d.power(traitor.team) > 1.5 * d.power(ME));
        isTrue("allied all the same", d.allied(traitor.team, ME));
        isTrue("never betrayed", !Achievements.get().has(Achievements.Id.BETRAYED));
    }

    @Check("easy: every rival accepts an alliance with the player, in the middle of a fight too")
    void easyAlwaysAllies() {
        play(Difficulty.EASY, 10);
        for (BotShaman b : w.bots) {
            d.onAttack(ME, b.team);
            d.playerOffersAlliance(b);
            isTrue(b.personality + " accepts", d.allied(b.team, ME));
            meet(b);
            isTrue(b.personality + " does not betray him", !d.hostile(b.team, ME));
            away(b);
        }
    }

    @Check("hard: no rival allies with the player, offers it or can be hired")
    void hardNeverAllies() {
        play(Difficulty.HARD, 0);
        for (BotShaman b : w.bots) {
            meet(b);
            isTrue(b.personality + " offers nothing", !d.offersAlliance(b.team));
            d.playerOffersAlliance(b);
            d.playerHires(b);
            isTrue(b.personality + " refuses", !d.allied(b.team, ME));
            away(b);
        }
    }

    @Check("hard: two rivals that meet ally, whatever their personalities, and never fight each other")
    void hardUnited() {
        play(Difficulty.HARD, 10);
        for (BotShaman a : w.bots) {
            for (BotShaman b : w.bots) {
                if (a.index < b.index) {
                    d.onAttack(a.team, b.team);
                    isTrue(a.personality + " and " + b.personality + " at peace", !d.hostile(a.team, b.team));
                    b.x = a.x + 5 * w.ts;
                    w.time++;
                    d.update(1);
                    isTrue(a.personality + " and " + b.personality + " allied", d.allied(a.team, b.team));
                    w.time += 60;
                    d.update(1);
                    same("as long as they are together", Diplomacy.ALLIANCE_SECONDS, d.allianceLeft(a.team, b.team));
                    away(b);
                    d.breakAlliance(a.team, b.team);
                }
            }
        }
    }

    @Check("abomination: every rival is the player's enemy wherever it is, and goes to kill him once it sees him, however weak")
    void abominationHunts() {
        play(Difficulty.ABOMINATION, 1);
        w.player.baseDmg = w.player.dmg = 1e9;
        w.time++;
        d.update(1);
        for (BotShaman b : w.bots) {
            isTrue(b.personality + " is an enemy", d.hostile(b.team, ME));
            same(b.personality + " does not know where he is", -1, d.huntTarget(b));
            b.x = w.player.x + 18 * w.ts;
            w.time++;
            d.update(1);
            same(b.personality + " goes for him", ME, d.huntTarget(b));
            isTrue(b.personality + " does not flee", !d.avoids(b.team, ME));
            away(b);
        }
    }

    @Check("abomination: no truce: enemies from the first second of each run, beside the camp hut too, after a fall like before")
    void abominationWithoutTruce() {
        play(Difficulty.ABOMINATION, 1);
        SaveData save = SaveData.get();
        for (int run = 1; run <= 3; run++) {
            BotShaman b = w.bots.get(0);
            isTrue("he starts at a hut", ((AdventureMode) w.mode).huts().stream()
                    .anyMatch(h -> Math.hypot(h[0] - w.player.x, h[1] - w.player.y) < 4 * w.ts));
            b.x = w.player.x + 18 * w.ts;
            b.y = w.player.y;
            w.time++;
            w.diplomacy.update(1);
            isTrue("an enemy, run " + run, w.diplomacy.hostile(b.team, ME));
            same("it comes, run " + run, ME, w.diplomacy.huntTarget(b));
            w.damage(w.player, 1e30, b.unit);
            w.mode.onPlayerDeath();
            w = HeadlessApp.adventure(save).world();
        }
    }

    @Check("a save made before there was a choice plays Normal, and a new cycle keeps the difficulty")
    void kept() {
        Properties p = new Properties();
        same("older saves", Difficulty.NORMAL, Difficulty.of(p));
        Difficulty.HARD.choose(p);
        p.setProperty("bot.0.name", "Kesh");
        p.setProperty("bot.0.personality", Personality.KIND.name());
        RivalSave.startAgain(p);
        same("a new cycle", Difficulty.HARD, Difficulty.of(p));
    }
}
