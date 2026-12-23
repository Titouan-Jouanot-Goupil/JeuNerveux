package editors.pixel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * What a painter makes: pictures of one size, in named strips (the animations of a creature, the looks of a tile), each with its
 * speed. It never changes: each edit gives a new drawing that shares the pictures it left alone.
 */
public record Drawing(int w, int h, List<Strip> strips) {

    /** A place on a picture, in shares of its width and height. */
    public record Spot(double x, double y) {
    }

    /** One animation: its frames, how many a second, and the places marked on each frame, by number (the feet of a creature). */
    public record Strip(String name, double speed, List<Pixels> frames, List<Map<Integer, Spot>> marks) {
        public Strip {
            frames = List.copyOf(frames);
            List<Map<Integer, Spot>> given = marks;
            marks = IntStream.range(0, frames.size()).mapToObj(i -> i < given.size() ? Map.copyOf(given.get(i)) : Map.<Integer, Spot>of()).toList();
        }

        public Strip(String name, double speed, List<Pixels> frames) {
            this(name, speed, frames, List.of());
        }
    }

    /** A frame with what is marked on it. */
    private record Frame(Pixels picture, Map<Integer, Spot> marks) {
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

    private Drawing frames(String name, Consumer<List<Frame>> change) {
        return with(name, s -> {
            List<Frame> all = new ArrayList<>();
            for (int i = 0; i < s.frames.size(); i++) {
                all.add(new Frame(s.frames.get(i), s.marks.get(i)));
            }
            change.accept(all);
            return new Strip(name, s.speed, all.stream().map(Frame::picture).toList(), all.stream().map(Frame::marks).toList());
        });
    }

    public Drawing painted(String strip, int i, Pixels p) {
        return frames(strip, f -> f.set(i, new Frame(p, f.get(i).marks)));
    }

    /** A frame with a place marked, or without that mark (null). */
    public Drawing marked(String strip, int i, int number, Spot at) {
        return frames(strip, f -> {
            Map<Integer, Spot> marks = new HashMap<>(f.get(i).marks);
            if (at == null) {
                marks.remove(number);
            } else {
                marks.put(number, at);
            }
            f.set(i, new Frame(f.get(i).picture, marks));
        });
    }

    /** Nothing marked any more on a strip. */
    public Drawing unmarked(String strip) {
        return with(strip, s -> new Strip(strip, s.speed, s.frames));
    }

    public Drawing inserted(String strip, int at, Pixels p) {
        return frames(strip, f -> f.add(Math.min(at, f.size()), new Frame(p, Map.of())));
    }

    public Drawing removed(String strip, int i) {
        return frames(strip, f -> f.remove(i));
    }

    public Drawing swapped(String strip, int i, int j) {
        return frames(strip, f -> Collections.swap(f, i, j));
    }

    public Drawing speed(String strip, double speed) {
        return with(strip, s -> new Strip(strip, speed, s.frames, s.marks));
    }

    public Drawing filled(String strip, List<Pixels> frames) {
        return with(strip, s -> new Strip(strip, s.speed, frames, s.marks));
    }

    /** The same change to every picture of every strip (one turned creature is turned in all its frames). */
    public Drawing everywhere(int nw, int nh, UnaryOperator<Pixels> change) {
        return new Drawing(nw, nh, strips.stream().map(s -> new Strip(s.name, s.speed, s.frames.stream().map(change).toList(), s.marks)).toList());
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
