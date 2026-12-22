package com.example.app.debug;

import com.example.app.core.Keys;
import com.example.app.screen.App;

import java.util.ArrayList;
import java.util.List;

/**
 * Clicks, key presses and drags at given times (seconds), for the test runs: -Djn.autopilot.clicks=, steps separated by ";":
 * <pre>t:x,y  a click    t:key=B  a key    t:key=ctrl+alt+d  keys held together    t:drag=x1,y1,x2,y2  a drag of half a second</pre>
 */
final class ClickScript {
    /** One step: a click at (x, y) (keys and to null), keys held together for 0.1 s, or a drag from (x, y) to `to`. */
    private record Step(double at, int x, int y, int[] keys, int[] to) {
    }

    private static final double HOLD = 0.1, DRAG_TIME = 0.5, SHOT_AFTER = 0.4;

    private final List<Step> steps;
    private final App app;
    private int next;
    private int[] held;
    private double heldUntil;
    private Step drag;
    private double dragStart;
    private double shotAt = -1;

    /** The steps of `spec`, their times counted from `from`. */
    ClickScript(App app, String spec, double from) {
        this.app = app;
        try {
            steps = parse(spec, from);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("jn.autopilot.clicks: unknown key in " + spec, e);
        }
    }

    private static List<Step> parse(String spec, double from) throws ReflectiveOperationException {
        List<Step> out = new ArrayList<>();
        for (String part : spec.split(";")) {
            String[] tp = part.trim().split(":");
            if (tp.length != 2) {
                continue;
            }
            double at = from + Double.parseDouble(tp[0]);
            if (tp[1].startsWith("key=")) {
                out.add(new Step(at, 0, 0, keys(tp[1].substring(4)), null));
            } else if (tp[1].startsWith("drag=")) {
                int[] p = ints(tp[1].substring(5));
                out.add(new Step(at, p[0], p[1], null, new int[]{p[2], p[3]}));
            } else {
                int[] p = ints(tp[1]);
                out.add(new Step(at, p[0], p[1], null, null));
            }
        }
        return out;
    }

    private static int[] keys(String names) throws ReflectiveOperationException {
        String[] ks = names.toUpperCase().split("[+]");
        int[] codes = new int[ks.length];
        for (int i = 0; i < ks.length; i++) {
            codes[i] = Keys.class.getField("VK_" + (ks[i].equals("CTRL") ? "CONTROL" : ks[i])).getInt(null);
        }
        return codes;
    }

    private static int[] ints(String list) {
        String[] f = list.split(",");
        int[] out = new int[f.length];
        for (int i = 0; i < f.length; i++) {
            out[i] = (int) Double.parseDouble(f[i]);
        }
        return out;
    }

    /** Plays what is due at t. True when a capture is due, a moment after each step. */
    boolean play(double t) {
        letGo(t);
        moveDrag(t);
        if (next < steps.size() && t >= steps.get(next).at) {
            start(steps.get(next++), t);
            shotAt = t + SHOT_AFTER;
        }
        if (shotAt > 0 && t >= shotAt) {
            shotAt = -1;
            return true;
        }
        return false;
    }

    private void letGo(double t) {
        if (held != null && t >= heldUntil) {
            hold(held, false);
            held = null;
        }
    }

    private void hold(int[] keys, boolean down) {
        for (int k : keys) {
            app.keyH.inject(k, down);
        }
    }

    private void moveDrag(double t) {
        if (drag == null) {
            return;
        }
        double k = Math.min(1, (t - dragStart) / DRAG_TIME);
        app.mouseH.injectPosition((int) (drag.x + (drag.to[0] - drag.x) * k), (int) (drag.y + (drag.to[1] - drag.y) * k));
        if (k >= 1) {
            app.mouseH.injectHold(false);
            drag = null;
        }
    }

    private void start(Step s, double t) {
        if (s.keys != null) {
            held = s.keys;
            heldUntil = t + HOLD;
            hold(held, true);
            System.out.printf("[AP] %s at t=%.1f%n", held.length > 1 ? "key combination" : "key " + Keys.text.apply(held[0]), t);
            return;
        }
        app.mouseH.injectPosition(s.x, s.y);
        if (s.to != null) {
            drag = s;
            dragStart = t;
            app.mouseH.injectHold(true);
            System.out.printf("[AP] drag %d,%d -> %d,%d at t=%.1f%n", s.x, s.y, s.to[0], s.to[1], t);
        } else {
            app.mouseH.injectClick();
            System.out.printf("[AP] click %d,%d at t=%.1f%n", s.x, s.y, t);
        }
    }
}
