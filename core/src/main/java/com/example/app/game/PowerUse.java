package com.example.app.game;

/** The power a shaman has with it, called out by hand: on for a few seconds, then it recharges. */
public final class PowerUse {

    private final Build build;
    private Power on;
    private double left, recharge;

    PowerUse(Build build) {
        this.build = build;
    }

    void update(double dt) {
        recharge = Math.max(0, recharge - dt);
        left = Math.max(0, left - dt);
        if (left == 0) {
            on = null;
        }
    }

    /** Calls out the power it has with it; false when it has none, or it recharges still. */
    boolean use() {
        Power p = build.power();
        if (p == null || recharge > 0) {
            return false;
        }
        on = p;
        left = p.seconds();
        recharge = p.recharge();
        return true;
    }

    /** That power works now. */
    public boolean isOn(Power p) {
        return on == p;
    }

    /** It stops at once: the class that knew it is gone. */
    void stop() {
        on = null;
        left = 0;
    }

    /** Seconds it still works; 0 when it does not. */
    public double left() {
        return left;
    }

    /** Seconds before it can be called out again. */
    public double recharge() {
        return recharge;
    }

    /** As a saved run left it: another power does not come sooner by leaving the game. */
    void resume(double seconds) {
        recharge = seconds;
    }
}
