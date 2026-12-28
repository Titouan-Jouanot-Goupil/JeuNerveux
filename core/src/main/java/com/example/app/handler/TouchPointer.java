package com.example.app.handler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The fingers on the game's picture, in place of a mouse: a tap is a click, two fingers enlarge what they are on, then one slides it. On
 * the world map one finger drags the map and two zoom it, as the wheel does.
 */
public final class TouchPointer {
    /** A finger that moved no further than this has tapped. */
    private static final int TAP = 14;
    /** How much two fingers spread for one notch of the wheel. */
    private static final double NOTCH = 1.25;

    private final Mouse mouse;
    private final Lens lens;
    private final Map<Integer, int[]> fingers = new LinkedHashMap<>();
    private boolean tap, onMap;
    private int fromX, fromY;
    /** How far apart two fingers were when they last zoomed the map. */
    private double apart;

    public TouchPointer(Mouse mouse, Lens lens) {
        this.mouse = mouse;
        this.lens = lens;
    }

    public void down(int finger, int x, int y, boolean onMap) {
        fingers.put(finger, new int[]{x, y});
        tap = fingers.size() == 1;
        if (tap) {
            this.onMap = onMap;
            fromX = x;
            fromY = y;
            if (onMap) {
                aim(x, y);
                mouse.press(true);
            }
        } else {
            mouse.release(true);
            apart = spread();
        }
    }

    public void move(int finger, int x, int y) {
        int[] at = fingers.get(finger);
        if (at == null) {
            return;
        }
        double before = spread();
        double[] from = middle();
        int dx = x - at[0], dy = y - at[1];
        at[0] = x;
        at[1] = y;
        tap &= Math.hypot(x - fromX, y - fromY) <= TAP;
        if (fingers.size() > 1) {
            two(before, from);
        } else if (onMap) {
            aim(x, y);
        } else if (!tap) {
            lens.slide(dx, dy);
        }
    }

    /** One of two fingers moved: what was between them is still, larger or smaller. */
    private void two(double before, double[] from) {
        double[] middle = middle();
        if (!onMap) {
            lens.pinch(spread() / before, from[0], from[1], middle[0], middle[1]);
            return;
        }
        aim(middle[0], middle[1]);
        while (spread() > apart * NOTCH) {
            apart *= NOTCH;
            mouse.turnWheel(-1);
        }
        while (spread() < apart / NOTCH) {
            apart /= NOTCH;
            mouse.turnWheel(1);
        }
    }

    /** The finger leaves the screen: a click if it has only tapped. */
    public void up(int finger) {
        int[] at = fingers.remove(finger);
        if (at == null) {
            return;
        }
        if (tap && !onMap) {
            aim(at[0], at[1]);
            mouse.press(true);
        }
        mouse.release(true);
        tap = false;
        if (onMap && fingers.size() == 1) {     // the finger left after a zoom goes on pulling the map
            int[] left = fingers.values().iterator().next();
            aim(left[0], left[1]);
            mouse.press(true);
        }
    }

    /** The fingers are gone without a click: the game was left. */
    public void letGo() {
        fingers.clear();
        tap = false;
        mouse.release(true);
    }

    private void aim(double x, double y) {
        int[] pixel = lens.under(x, y);
        mouse.moveTo(pixel[0], pixel[1]);
    }

    /** How far apart the first two fingers are, never 0. */
    private double spread() {
        int[][] two = fingers.values().toArray(new int[0][]);
        return two.length < 2 ? 1 : Math.max(1, Math.hypot(two[0][0] - two[1][0], two[0][1] - two[1][1]));
    }

    /** The point between the first two fingers, or where the only one is. */
    private double[] middle() {
        int[][] two = fingers.values().toArray(new int[0][]);
        int[] a = two[0], b = two[Math.min(1, two.length - 1)];
        return new double[]{(a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0};
    }
}
