package com.example.app;

import com.example.app.game.AdventureMode;
import com.example.app.game.Person;
import com.example.app.game.Quests;
import com.example.app.game.Talk;
import com.example.app.game.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

/** Talks led for the tests by what an answer does, whatever the texts say, and walks along the road. */
final class Talking {

    private Talking() {
    }

    /** The shaman walks along the road of that zone from where it comes in, until that quest is found; the tiles walked, or -1 at its end. */
    static double walkUntilFound(HeadlessApp app, String quest, int zone) {
        World w = app.world();
        AdventureMode mode = (AdventureMode) w.mode;
        double tiles = 0;
        try {
            for (String line : Files.readAllLines(mode.info().dir.resolve("road.txt"))) {
                String[] at = line.split(",");
                int col = Integer.parseInt(at[0].trim()), row = Integer.parseInt(at[1].trim());
                if (w.host.tileM.zoneAt(col, row) == zone) {
                    double x = (col + 0.5) * w.ts, y = (row + 0.5) * w.ts;
                    tiles += tiles == 0 ? 1 : w.player.distanceTo(x, y) / w.ts;
                    w.player.setPosition(x, y);
                    app.steps(1);
                    if (mode.quests().stage(quest) == Quests.Stage.OPEN) {
                        return tiles;
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return -1;
    }

    /** A talk with that one, led to where an answer does that; null when there is no way to it. */
    static Talk leadTo(AdventureMode mode, Person p, String deed) {
        for (int tries = 0; tries < 400; tries++) {
            Talk talk = mode.talkTo(p);
            for (int said = 0; said < 9; said++) {
                if (at(talk, deed) >= 0) {
                    return talk;
                }
                int i = (int) (Math.random() * talk.answers().size());
                boolean onlyWords = talk.answers().get(i).line().does().stream().allMatch(d -> d.startsWith("+"));
                if (onlyWords && !talk.answer(i)) {
                    break;
                }
            }
        }
        return null;
    }

    static int at(Talk talk, String deed) {
        for (int i = 0; i < talk.answers().size(); i++) {
            if (talk.answers().get(i).line().does().contains(deed)) {
                return i;
            }
        }
        return -1;
    }

    /** That is asked of them; false when nobody offers it, or it cannot be done now. */
    static boolean ask(AdventureMode mode, Person p, String deed) {
        Talk talk = leadTo(mode, p, deed);
        if (talk == null || !talk.answers().get(at(talk, deed)).may()) {
            return false;
        }
        talk.answer(at(talk, deed));
        return true;
    }

}
