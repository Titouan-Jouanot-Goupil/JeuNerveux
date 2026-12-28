package com.example.app.game;

import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Difficulty;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The one whose boot prints leave the second zone's road: a member of the cult, by a fire, with an offer whose price comes later. It is one of the save's rivals, and only a visitor in a game without any. On Abomination there is no offer: it attacks.
 */
public final class Stranger {

    static final String TRACKS = "tracks", OFFER = "offer", AMBUSH = "ambush";
    private static final String WHO = "stranger_", VISITOR = WHO + "visitor", MET = "met_stranger", BEATEN = "stranger_beaten",
            HELPED = "helped_cult", PAID = "cult_ahead", CONFESSED = "confessed", KNOWN = "village_knows";
    /** Who it is gets settled this near to the fire (tiles), before it can be seen; it comes at its enemy from this near. */
    private static final double SETTLED_TILES = 18, AMBUSH_TILES = 9;
    /** A rival this near to the fire (tiles) is met as the rival it is: it is not at two places. */
    private static final double ELSEWHERE_TILES = BotShaman.DEMATERIALIZE_TILES;

    private final AdventureMode mode;
    private final World w;
    private final Quests quests;
    private final SaveData save = SaveData.get();
    /** Looked for once somebody can come upon it. */
    private Trail trail;

    Stranger(AdventureMode mode, Quests quests) {
        this.mode = mode;
        this.quests = quests;
        w = mode.w;
    }

    // ------------------------------------------------------------------ WHO

    /** Every rival is the player's enemy for good: nobody offers anything. */
    boolean merciless() {
        return w.diplomacy.difficulty == Difficulty.ABOMINATION && !w.bots.isEmpty();
    }

    /** The rival it is; null: only a visitor, or not settled yet. */
    BotShaman rival() {
        return w.bots.stream().filter(b -> save.remembered.contains(WHO + b.index)).findFirst().orElse(null);
    }

    String name() {
        BotShaman b = rival();
        return b == null ? Story.text("stranger.visitor.name") : b.name;
    }

    /** What it says of itself, each in its own way. */
    String says() {
        BotShaman b = rival();
        return Story.text("stranger." + (b == null ? "visitor" : b.personality.name().toLowerCase(Locale.ROOT)) + ".says");
    }

    /** One of the rivals, for good: the one farthest away, not an ally; on Abomination, the one whose level is nearest to the player's. */
    private void settle() {
        if (rival() != null || save.remembered.contains(VISITOR) && !merciless()) {
            return;
        }
        BotShaman best = null;
        for (BotShaman b : w.bots) {
            boolean may = !b.dead && (merciless() || !w.diplomacy.allied(b.team, Unit.TEAM_PLAYER) && tilesFromFire(b) > ELSEWHERE_TILES);
            if (may && (best == null || fits(b) > fits(best))) {
                best = b;
            }
        }
        if (best == null && merciless()) {
            return;     // every one of them has just fallen: they will be back
        }
        save.remembered.remove(VISITOR);
        quests.remember(best == null ? VISITOR : WHO + best.index);
        System.out.println("[QUEST] the stranger is " + name());
    }

    private double fits(BotShaman b) {
        return merciless() ? -Math.abs(b.level - w.level) : tilesFromFire(b);
    }

    private double tilesFromFire(BotShaman b) {
        return Math.hypot(b.x - trail.end().x(), b.y - trail.end().y()) / w.ts;
    }

    // ------------------------------------------------------------------ WHERE

    /** Nobody noticed its prints yet. */
    private boolean isUnnoticed() {
        return quests.stage(TRACKS) == Quests.Stage.NEW;
    }

    /** It has not been met, or its offer waits for an answer. */
    private boolean isAwaited() {
        return isUnnoticed() || quests.stage(TRACKS) == Quests.Stage.OPEN || quests.stage(OFFER) == Quests.Stage.OPEN;
    }

    private boolean isShamanInItsZone() {
        return w.player != null && w.host.tileM.zoneAt((int) (w.player.x / w.ts), (int) (w.player.y / w.ts)) == Trail.ZONE;
    }

    /** The prints, while they lead to somebody; null else, and as long as nobody can come upon them. */
    Trail trail() {
        if (!isAwaited() || isUnnoticed() && !isShamanInItsZone()) {
            return null;
        }
        if (trail == null) {
            trail = new Trail(mode);
        }
        return trail.end() == null ? null : trail;
    }

    void update() {
        payLater();
        Trail to = trail();
        Village.Villager here = mode.village().of(Person.STRANGER);
        if (to == null || w.player == null || w.player.dead) {
            mode.village().people.remove(here);
            return;
        }
        if (isUnnoticed() && to.isNoticedBy(w.player)) {
            quests.accept(TRACKS);
            mode.banner(Quests.name(TRACKS), Story.text("quest.tracks.found"), 4);
        }
        if (!isUnnoticed()) {
            to.update(w.player);
        }
        double tiles = w.player.distanceTo(to.end().x(), to.end().y()) / w.ts;
        if (tiles < SETTLED_TILES) {
            settle();
        }
        if (merciless()) {
            if (tiles < AMBUSH_TILES && rival() != null && !rival().dead) {
                attack();
            }
            return;
        }
        boolean isHere = tiles < SETTLED_TILES && (rival() == null || rival().dead || tilesFromFire(rival()) > ELSEWHERE_TILES);
        if (isHere && here == null) {
            mode.village().people.add(new Village.Villager(Person.STRANGER, to.end().x() - 1.2 * w.ts, to.end().y() + 0.1 * w.ts, w.ts));
        } else if (!isHere) {
            mode.village().people.remove(here);
        }
    }

    // ------------------------------------------------------------------ WHAT COMES OF IT

    /** No word: it leaves whatever it does and comes for the player, with its army. */
    private void attack() {
        quests.remember(MET);
        quests.accept(AMBUSH);
        rival().comesTo(trail.end().x(), trail.end().y());
        mode.banner(name(), Story.text("quest.ambush.attacks"), 4);
    }

    /** The player beat that rival, by the fire or anywhere else. */
    public void beaten(BotShaman b) {
        if (b == rival() && quests.stage(AMBUSH) == Quests.Stage.OPEN) {
            quests.remember(BEATEN);
        }
    }

    /**
     * Some minutes after it was helped, once the shaman is out of the village, the cult has the map: each rival who is no ally is a level ahead,
     * and the village knows who told.
     */
    private void payLater() {
        boolean isWatched = w.player == null || mode.inVillage(w.player.x, w.player.y);
        if (!save.remembered.contains(HELPED) || isWatched || save.calendar - save.quests.since(OFFER) < Story.number("quest.offer.minutes") * 60 || !quests.remember(PAID)) {
            return;
        }
        List<BotShaman> ahead = new ArrayList<>(w.bots);
        ahead.removeIf(b -> w.diplomacy.allied(b.team, Unit.TEAM_PLAYER));
        ahead.forEach(BotShaman::gainLevel);
        if (!save.remembered.contains(CONFESSED)) {
            quests.remember(KNOWN);
        }
        mode.bannerAfter(Story.text("quest.offer.stolen"), Story.text(ahead.isEmpty() ? "quest.offer.gone" : "quest.offer.ahead"), 6);
    }

    /** What the Smith asks, times this: more from who is not trusted. */
    double distrust() {
        return save.remembered.contains(KNOWN) ? 1.25 : 1;
    }
}
