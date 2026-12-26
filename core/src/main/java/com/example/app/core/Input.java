package com.example.app.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The player's controls as the rules read them. The platform's keyboard (handler.Keyboard) fills it once a frame; on a phone,
 * its touch controls do. Stable during a frame.
 */
public abstract class Input {
    /** Movement held this frame. */
    public boolean upPressed, leftPressed, downPressed, rightPressed;
    /** Which way a stick leans, whatever the angle; both 0 when none is held. */
    protected double leanX, leanY;
    /** The controls are buttons on a touch screen, which carry their own names. */
    public boolean touch;

    /** The way the player wants to go, 1 long: the stick's, else one of the eight of the keys. Both 0: nowhere. */
    public double[] way() {
        double x = leanX, y = leanY;
        if (x == 0 && y == 0) {
            x = (rightPressed ? 1 : 0) - (leftPressed ? 1 : 0);
            y = (downPressed ? 1 : 0) - (upPressed ? 1 : 0);
        }
        double length = Math.sqrt(x * x + y * y);
        return length == 0 ? new double[2] : new double[]{x / length, y / length};
    }

    /** True while the action is held. */
    public abstract boolean isDown(Action a);

    /** True only during the frame where the action started. */
    public abstract boolean isPressed(Action a);

    /** The debug fast move is held (C on the desktop; used with DebugFlags.fastMove only). */
    public abstract boolean boostHeld();

    /** Name of the control of an action, for hints: "T" on the desktop, its button's on a touch screen. */
    public abstract String name(Action a);

    /** The key of an action after what it does, " [T]"; nothing on a touch screen, whose buttons carry their names. */
    public String after(Action a) {
        return touch ? "" : " [" + name(a) + "]";
    }

    /** The key of an action before what it does, "[T] "; nothing on a touch screen. */
    public String before(Action a) {
        return touch ? "" : "[" + name(a) + "] ";
    }

    /** What the player does to a thing on the screen, for hints. */
    public String click() {
        return touch ? "tap" : "click";
    }

    private final List<Runnable> clicked = new ArrayList<>();

    /** What a button does, clicked while the picture was drawn: done at the start of the next step, a picture changes nothing. */
    public void later(Runnable does) {
        clicked.add(does);
    }

    /** Called at the start of every step. */
    public void runLater() {
        if (!clicked.isEmpty()) {
            List<Runnable> now = List.copyOf(clicked);
            clicked.clear();
            now.forEach(Runnable::run);
        }
    }

    /** The pointer (the HUD's buttons): the mouse on desktops, a finger on phones; in view pixels. */
    public interface Pointer {
        int x();

        int y();

        /** Clicked this frame, and the click not taken yet. */
        boolean clicked();

        /** The click is taken: nothing else reacts to it. */
        void consumeClick();
    }

    /** The platform's pointer; none: never over anything, never clicked. */
    public Pointer pointer = new Pointer() {
        @Override
        public int x() {
            return Integer.MIN_VALUE;
        }

        @Override
        public int y() {
            return Integer.MIN_VALUE;
        }

        @Override
        public boolean clicked() {
            return false;
        }

        @Override
        public void consumeClick() {
        }
    };
}
