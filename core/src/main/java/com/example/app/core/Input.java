package com.example.app.core;

/**
 * The player's controls as the rules read them (5.0.x, phone port step 1c). The platform's keyboard (handler.Keyboard,
 * 5.2.2) fills it once a frame; a phone build would fill it from touch controls. Stable during a frame.
 */
public abstract class Input {
    /** Movement held this frame. */
    public boolean upPressed, leftPressed, downPressed, rightPressed;

    /** True while the action is held. */
    public abstract boolean isDown(Action a);

    /** True only during the frame where the action started. */
    public abstract boolean isPressed(Action a);

    /** The debug fast move is held (C on the desktop; used with the map editor or DebugFlags.fastMove only). */
    public abstract boolean boostHeld();

    /** Name of the control of an action, for hints: "T" on the desktop. */
    public abstract String name(Action a);

    /** The pointer (5.2.1, the HUD's buttons): the mouse on desktops, a finger on phones; in view pixels. */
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
