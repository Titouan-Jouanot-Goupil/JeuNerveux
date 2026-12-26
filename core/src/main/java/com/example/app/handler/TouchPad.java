package com.example.app.handler;

import com.example.app.core.Action;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The stick and the buttons under the fingers of a touch screen. Each finger holds one of them, which holds its key down. Places are in
 * the pixels of the game's picture, and go on beside it: below 0 on its left, above its width on its right.
 */
public final class TouchPad {

    /** A button: the key it holds down, its middle, and how far it goes on each side of it. */
    public record Button(int key, int x, int y, int halfWidth, int halfHeight) {
        /** How far a finger is from its edge, 0 or less inside. */
        private int away(int px, int py) {
            return Math.max(Math.abs(px - x) - halfWidth, Math.abs(py - y) - halfHeight);
        }
    }

    /** Where a finger finds the stick, which then stands under it; its place at rest is the middle of it. */
    public record Zone(int x, int y, int width, int height) {
        private boolean holds(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    /** How far the stick goes from its middle, and how far it must go to lead somewhere. */
    public static final int REACH = 70;
    private static final int REST = 14;
    /** A finger this near a button holds it. */
    private static final int SLACK = 9;
    /** Along an axis up to 22.5 degrees from it, both ways beyond: eight directions as wide as each other. */
    private static final double DIAGONAL = Math.sin(Math.PI / 8);
    private static final int NONE = -1;

    private final Keyboard keys;
    private List<Button> buttons = List.of();
    private Zone zone;
    /** The key each finger holds down. */
    private final Map<Integer, Integer> held = new HashMap<>();
    private int stickFinger = NONE, middleX, middleY, stickX, stickY;

    public TouchPad(Keyboard keys) {
        this.keys = keys;
    }

    /** What is under the fingers from now on: a finger on what is gone lets it go. No zone: no stick. */
    public void show(Zone zone, List<Button> buttons) {
        this.zone = zone;
        this.buttons = buttons;
        if (zone == null && stickFinger != NONE) {
            up(stickFinger);
        }
        held.entrySet().removeIf(finger -> {
            boolean gone = buttons.stream().noneMatch(b -> b.key == finger.getValue());
            if (gone) {
                keys.release(finger.getValue());
            }
            return gone;
        });
    }

    /** A finger lands: the button it takes; null when it took none, or the stick. */
    public Button down(int finger, int x, int y) {
        Button nearest = null;
        for (Button b : buttons) {
            if (b.away(x, y) <= SLACK && (nearest == null || b.away(x, y) < nearest.away(x, y))) {
                nearest = b;
            }
        }
        if (nearest != null) {
            held.put(finger, nearest.key);
            keys.press(nearest.key);
        } else if (zone != null && stickFinger == NONE && zone.holds(x, y)) {
            stickFinger = finger;
            middleX = Math.max(zone.x + REACH, Math.min(zone.x + zone.width - REACH, x));
            middleY = Math.max(zone.y + REACH, Math.min(zone.y + zone.height - REACH, y));
            move(finger, x, y);
        }
        return nearest;
    }

    /** The finger holds the stick or a button. */
    public boolean has(int finger) {
        return finger == stickFinger || held.containsKey(finger);
    }

    /** The finger slides: only the stick follows it. */
    public void move(int finger, int x, int y) {
        if (finger != stickFinger) {
            return;
        }
        double dx = x - middleX, dy = y - middleY, far = Math.hypot(dx, dy);
        if (far > REACH) {
            dx *= REACH / far;
            dy *= REACH / far;
        }
        stickX = (int) Math.round(dx);
        stickY = (int) Math.round(dy);
        double least = far < REST ? Double.MAX_VALUE : Math.hypot(dx, dy) * DIAGONAL;
        lead(Action.LEFT, dx < -least);
        lead(Action.RIGHT, dx > least);
        lead(Action.UP, dy < -least);
        lead(Action.DOWN, dy > least);
    }

    private void lead(Action way, boolean on) {
        int key = Keybinds.firstKey(way);
        if (on) {
            keys.press(key);
        } else {
            keys.release(key);
        }
    }

    /** The finger leaves the screen. */
    public void up(int finger) {
        if (finger == stickFinger) {
            stickFinger = NONE;
            stickX = stickY = 0;
            for (Action way : new Action[]{Action.LEFT, Action.RIGHT, Action.UP, Action.DOWN}) {
                lead(way, false);
            }
        }
        Integer key = held.remove(finger);
        if (key != null && !held.containsValue(key)) {
            keys.release(key);
        }
    }

    /** Every finger lets go: the game was left with fingers on the screen. */
    public void letGo() {
        List.copyOf(held.keySet()).forEach(this::up);
        if (stickFinger != NONE) {
            up(stickFinger);
        }
    }

    /** A finger holds this key's button. */
    public boolean isHeld(int key) {
        return held.containsValue(key);
    }

    /** The stick's middle, and where it leans from it; null without a stick. */
    public int[] stick() {
        if (zone == null) {
            return null;
        }
        if (stickFinger == NONE) {
            return new int[]{zone.x + zone.width / 2, zone.y + zone.height / 2, 0, 0};
        }
        return new int[]{middleX, middleY, stickX, stickY};
    }
}
