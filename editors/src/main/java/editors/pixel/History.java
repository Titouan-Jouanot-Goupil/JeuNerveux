package editors.pixel;

import java.util.ArrayDeque;
import java.util.Deque;

/** The drawing being made, those before it (undo) and those undone (redo), and whether it is the one saved. */
public final class History {

    private static final int MOST = 300;

    private final Deque<Drawing> before = new ArrayDeque<>(), after = new ArrayDeque<>();
    private Drawing now, saved;

    public History(Drawing first) {
        now = first;
        saved = first;
    }

    public Drawing now() {
        return now;
    }

    /** A new step; the same drawing again is none. */
    public void set(Drawing next) {
        if (next.equals(now)) {
            return;
        }
        before.push(now);
        if (before.size() > MOST) {
            before.removeLast();
        }
        after.clear();
        now = next;
    }

    public boolean undo() {
        return move(before, after);
    }

    public boolean redo() {
        return move(after, before);
    }

    private boolean move(Deque<Drawing> from, Deque<Drawing> to) {
        if (from.isEmpty()) {
            return false;
        }
        to.push(now);
        now = from.pop();
        return true;
    }

    public boolean changed() {
        return !now.equals(saved);
    }

    public void saved() {
        saved = now;
    }
}
