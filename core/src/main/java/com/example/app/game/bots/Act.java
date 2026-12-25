package com.example.app.game.bots;

/** What a rival is doing now, and the start of its text in the status log and the debug panel ({@link BotShaman#goal}). */
enum Act {
    START("starting", false, false),
    FALLEN("fallen", false, false),
    FLEE("fleeing", false, true),
    RETREAT("retreating", false, true),
    AVOID("avoiding", false, true),
    STEP_BACK("stepping back", false, false),
    FIGHT("fighting", false, false),
    ATTACK("attacking", false, false),
    HELP("helping", false, false),
    FOLLOW("following", true, false),
    WALK_BACK("walking back to zone", false, false),
    GO("going to", true, true),
    TRAVEL("travelling to zone", true, true),
    HEAD("heading to the", true, false),
    HUNT("hunting", true, false),
    SEEK("going after", true, true),
    GATHER("gathering for", true, false),
    ROAM("roaming", true, false),
    REST("resting", false, false),
    AWAIT("waiting to fight", false, false),
    DIE("dying to reach its camp", false, false);

    final String words;
    /** On a walk: its shaman slows down for creatures that trail behind (BotWalk.pace). */
    final boolean waitsForArmy;
    /** On its way somewhere, or away: a lone shaman does not stop to kite (BotBrain.kite). */
    final boolean keepsGoing;

    Act(String words, boolean waitsForArmy, boolean keepsGoing) {
        this.words = words;
        this.waitsForArmy = waitsForArmy;
        this.keepsGoing = keepsGoing;
    }

    String text(Object of) {
        return of == null ? words : words + " " + of;
    }
}
