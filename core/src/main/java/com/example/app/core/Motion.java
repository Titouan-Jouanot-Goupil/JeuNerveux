package com.example.app.core;

import java.util.Locale;
import java.util.Map;

/**
 * How a creature's pictures follow each other: for each state its first picture, how many there are and how many a second, then
 * the movements the game adds itself (a hop at each step, a jump forward when it hits, a white flash when it is hit). Its steps
 * may follow the ground instead of the clock: `stride` is the way one round of them covers, in shares of its size.
 */
public final class Motion {

    /** What a creature does; the first one is shown in place of a state without pictures. */
    public enum State { IDLE, WALK, ATTACK, HIT, DEATH }

    private final int[] first = new int[State.values().length], count = new int[first.length];
    private final double[] speed = new double[first.length];
    /** The way one round of its steps covers, in shares of its size; 0: they follow the clock. */
    public final double stride;
    /** How many pictures it needs: one more than the last it shows. */
    public final int pictures;
    public final boolean hop, lunge, flash;

    /** @param text a value a state, "first picture, pictures, pictures a second"; stride; hop, lunge and flash, true unless false */
    public Motion(Map<String, String> text) {
        int most = 1;
        for (State s : State.values()) {
            String v = text.get(s.name().toLowerCase(Locale.ROOT));
            if (v == null) {
                continue;
            }
            String[] n = v.trim().split("\\s+");
            first[s.ordinal()] = Integer.parseInt(n[0]);
            count[s.ordinal()] = Integer.parseInt(n[1]);
            speed[s.ordinal()] = Double.parseDouble(n[2]);
            if (first[s.ordinal()] < 0 || count[s.ordinal()] < 0 || speed[s.ordinal()] <= 0) {
                throw new IllegalArgumentException(s + " = " + v);
            }
            most = Math.max(most, first[s.ordinal()] + count[s.ordinal()]);
        }
        pictures = most;
        stride = Double.parseDouble(text.getOrDefault("stride", "0"));
        hop = !"false".equals(text.get("hop"));
        lunge = !"false".equals(text.get("lunge"));
        flash = !"false".equals(text.get("flash"));
    }

    public boolean has(State s) {
        return count[s.ordinal()] > 0;
    }

    /** How long its pictures last, once. */
    public double seconds(State s) {
        return has(s) ? count[s.ordinal()] / speed[s.ordinal()] : 0;
    }

    /** The picture of a state that goes round and round. */
    public int loop(State s, double seconds) {
        int i = s.ordinal();
        return count[i] == 0 ? 0 : first[i] + Math.floorMod((long) (seconds * speed[i]), count[i]);
    }

    /** The picture of a state played one time; its last one stays. */
    public int once(State s, double seconds) {
        int i = s.ordinal();
        return first[i] + Math.min(count[i] - 1, (int) (seconds * speed[i]));
    }

    /** The picture of its steps, after so many seconds of walking that covered so many times its size. */
    public int step(double seconds, double way) {
        return loop(State.WALK, stride > 0 ? way / stride * seconds(State.WALK) : seconds);
    }

    /** What a creature shows now: its attack, else the hit it took, else its steps, else its rest. */
    public int now(double sinceAttack, double sinceHurt, boolean moving, double steps, double way, double clock) {
        if (sinceAttack < seconds(State.ATTACK)) {
            return once(State.ATTACK, sinceAttack);
        }
        if (sinceHurt < seconds(State.HIT)) {
            return once(State.HIT, sinceHurt);
        }
        return moving && has(State.WALK) ? step(steps, way) : loop(State.IDLE, clock);
    }
}
