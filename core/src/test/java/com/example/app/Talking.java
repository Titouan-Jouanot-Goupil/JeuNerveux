package com.example.app;

import com.example.app.game.AdventureMode;
import com.example.app.game.Person;
import com.example.app.game.Talk;

import java.util.List;

/** Talks led for the tests by what an answer does, whatever the texts say. */
final class Talking {

    private Talking() {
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

    /** Everything that one says and answers now, following the words alone. */
    static String everything(AdventureMode mode, Person p) {
        StringBuilder all = new StringBuilder();
        Talk talk = mode.talkTo(p);
        all.append(talk.says());
        List<Talk.Answer> answers = talk.answers();
        answers.forEach(a -> all.append(' ').append(a.text()));
        return all.toString();
    }
}
