package com.example.app.game;

/**
 * One that lives in the village or near it, a person or an animal: a creature with its health like all the others.
 * Who falls is badly hurt, not gone: it stands there again the next morning.
 */
class Resident {

    /** The health of a guard, and that of the others, in healths of the strongest ordinary creature of their zone. */
    private static final double GUARD_HEALTH = 10, HEALTH = 600;

    public final Unit body;
    private final boolean guard;
    /** Its body is in the world. */
    private boolean here;
    private boolean rests;
    /** The mornings there had been when it fell. */
    private int fellAt;

    /** @param inside in the village; the wild leaves who stands alone outside in peace */
    Resident(double x, double y, double sizeTiles, boolean guard, boolean inside, int ts) {
        this.guard = guard;
        body = Unit.villager(sizeTiles, inside, ts);
        body.setPosition(x, y);
    }

    public double x() {
        return body.x;
    }

    public double y() {
        return body.y;
    }

    /** It stands there; false while it rests from its wounds. */
    public boolean isUp() {
        return !rests;
    }

    /** It lives here now; true when it has just got up from its wounds. */
    boolean stay(World w) {
        boolean healed = rests && w.mornings() > fellAt;
        rests &= !healed;
        if (!rests && !here) {
            comeIn(w);
        }
        return healed;
    }

    private void comeIn(World w) {
        AnimalType strongest = AnimalType.strongestOf(Math.max(0, w.host.tileM.zoneAt((int) (body.x / w.ts), (int) (body.y / w.ts))));
        body.ownPoints = strongest.wildPoints;
        body.measures(strongest.toughness * (guard ? GUARD_HEALTH : HEALTH), guard ? strongest.force : 0);
        body.atkInterval = guard ? strongest.atk : 1;
        body.rescale(w.enemyMul, w.enemyMul, Points.grown(w.enemyMul));
        body.hp = body.maxHp;
        body.poisonTime = 0;
        body.dead = false;
        w.addUnit(body);
        here = true;
    }

    /** It lives here no longer. */
    void leave(World w) {
        if (here) {
            w.takeOut(body);
            here = false;
        }
    }

    /** It is brought down: it rests until the next morning. */
    void fall(World w) {
        here = false;
        rests = true;
        fellAt = w.mornings();
    }

    /** Its name in the news. */
    String name() {
        return "";
    }
}
