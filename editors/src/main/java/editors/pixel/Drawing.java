package editors.pixel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * What a painter makes: pictures of one size, in named strips (the animations of a creature, the looks of a tile), each with its
 * speed. It never changes: each edit gives a new drawing that shares the pictures it left alone.
 */
public record Drawing(int w, int h, List<Strip> strips) {

    /** One animation: its frames, and how many a second. */
    public record Strip(String name, double speed, List<Pixels> frames) {
        public Strip {
            frames = List.copyOf(frames);
        }
    }

    public Drawing {
        strips = List.copyOf(strips);
    }

    public Strip strip(String name) {
        return strips.stream().filter(s -> s.name.equals(name)).findFirst().orElseThrow();
    }

    /** The frame, or null when the strip has none there. */
    public Pixels frame(String strip, int i) {
        List<Pixels> f = strip(strip).frames;
        return i >= 0 && i < f.size() ? f.get(i) : null;
    }

    private Drawing with(String name, UnaryOperator<Strip> change) {
        return new Drawing(w, h, strips.stream().map(s -> s.name.equals(name) ? change.apply(s) : s).toList());
    }

    private Drawing frames(String name, UnaryOperator<List<Pixels>> change) {
        return with(name, s -> new Strip(name, s.speed, change.apply(new ArrayList<>(s.frames))));
    }

    public Drawing painted(String strip, int i, Pixels p) {
        return frames(strip, f -> {
            f.set(i, p);
            return f;
        });
    }

    public Drawing inserted(String strip, int at, Pixels p) {
        return frames(strip, f -> {
            f.add(Math.min(at, f.size()), p);
            return f;
        });
    }

    public Drawing removed(String strip, int i) {
        return frames(strip, f -> {
            f.remove(i);
            return f;
        });
    }

    public Drawing swapped(String strip, int i, int j) {
        return frames(strip, f -> {
            Pixels p = f.get(i);
            f.set(i, f.get(j));
            f.set(j, p);
            return f;
        });
    }

    public Drawing speed(String strip, double speed) {
        return with(strip, s -> new Strip(strip, speed, s.frames));
    }

    public Drawing filled(String strip, List<Pixels> frames) {
        return with(strip, s -> new Strip(strip, s.speed, frames));
    }

    /** The same change to every picture of every strip (one turned creature is turned in all its frames). */
    public Drawing everywhere(int nw, int nh, UnaryOperator<Pixels> change) {
        return new Drawing(nw, nh, strips.stream().map(s -> new Strip(s.name, s.speed, s.frames.stream().map(change).toList())).toList());
    }

    public Drawing resized(int nw, int nh) {
        return everywhere(nw, nh, p -> p.resized(nw, nh));
    }

    public int count() {
        return strips.stream().mapToInt(s -> s.frames.size()).sum();
    }

    /** No see-through square anywhere. */
    public boolean full() {
        return strips.stream().allMatch(s -> s.frames.stream().allMatch(Pixels::full));
    }

    public boolean blank() {
        return strips.stream().allMatch(s -> s.frames.stream().allMatch(Pixels::blank));
    }

    /** The colours of all its pictures together, the most used first. */
    public List<Integer> colours() {
        List<Pixels> all = strips.stream().flatMap(s -> s.frames.stream()).toList();
        Pixels sheet = Pixels.empty(w, h * Math.max(1, all.size()));
        for (int i = 0; i < all.size(); i++) {
            sheet = sheet.paste(all.get(i), 0, i * h);
        }
        return sheet.colours();
    }
}
