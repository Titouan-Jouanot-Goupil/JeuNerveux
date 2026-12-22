package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Alliances, contracts and wars between the shamans. */
final class DiplomacyTest {

    private static final int SLOT = 5, ME = Unit.TEAM_PLAYER;

    private static World world(String personalities) {
        SaveData save = SaveData.create(SLOT);
        save.gold = 1_000_000;
        save.bots.setProperty("bots.personalities", personalities);
        save.bots.setProperty("bots.count", String.valueOf(personalities.split(",").length));
        save.bots.setProperty("bots.maxStartZone", "1");
        return HeadlessApp.adventure(save).world();
    }

    @Check("two allies at war with a third stop when nobody hits any more: they do not keep each other's war going")
    void alliesStop() {
        World w = world("HONORABLE,VENGEFUL");
        BotShaman a = w.bots.get(0), b = w.bots.get(1);
        a.x = 100 * w.ts;          // far from each other and from the player: nobody decides on a new fight
        b.x = 400 * w.ts;
        w.diplomacy.ally(a.team, b.team, 300);
        w.diplomacy.setHostile(a.team, ME, 25);
        w.diplomacy.update(1);
        isTrue("the ally joins", w.diplomacy.hostile(b.team, ME));
        for (int s = 0; s < 40; s++) {
            w.time++;
            w.diplomacy.update(1);
        }
        isTrue("over", !w.diplomacy.hostile(a.team, ME) && !w.diplomacy.hostile(b.team, ME));
    }

    @Check("a run left and taken up again keeps its contract, its grudges, the bell, the incense and the abilities' waits")
    void keptByASave() {
        World w = world("MERCENARY,VENGEFUL");
        int merc = w.bots.get(0).team, enemy = w.bots.get(1).team;
        w.diplomacy.playerHires(w.bots.get(0));
        same("hired", ME, w.diplomacy.employer(merc));
        w.diplomacy.onAttack(ME, enemy);
        isTrue("a grudge", w.diplomacy.grudge(enemy, ME));
        w.time += 100;
        w.sureTames = 2;
        w.calmTimer = 20;
        w.abilities.cooldown[1] = 12;
        w.mode.saveRun();

        World next = HeadlessApp.adventure(SaveData.select(SLOT)).world();
        same("still hired", ME, next.diplomacy.employer(merc));
        near("seconds left", 200, next.diplomacy.allianceLeft(merc, ME), 1);
        isTrue("still a grudge", next.diplomacy.grudge(enemy, ME) && !next.diplomacy.grudge(ME, enemy));
        same("bell", 2, next.sureTames);
        near("incense", 20, next.calmTimer, 1);
        near("ability", 12, next.abilities.cooldown[1], 1);
    }
}
