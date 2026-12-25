package editors.pixel;

import editors.pixel.Pixels.Brush;

import javax.swing.AbstractButton;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static editors.EditorChecks.check;

/** The canvas under the mouse: strokes, parts lifted and put down, and the frames made meanwhile. */
public final class CanvasChecks {

    private static final int RED = 0xFFC02020, SEE = 0x80102030;

    private int told;
    private final PixelCanvas canvas = new PixelCanvas(p -> told++, i -> { }, s -> { });

    private CanvasChecks() {
    }

    public static void run() {
        new CanvasChecks().outside();
        new CanvasChecks().keyDuringStroke();
        copyWhileHeld();
        pasteMoved();
        parts();
    }

    private static Pixels square(int side, Rectangle red) {
        return Pixels.empty(side, side).rect(red.x, red.y, red.x + red.width - 1, red.y + red.height - 1, true, Brush.of(RED));
    }

    private static int count(Pixels p) {
        int n = 0;
        for (int i = 0; i < p.w * p.h; i++) {
            n += p.get(i % p.w, i / p.w) != 0 ? 1 : 0;
        }
        return n;
    }

    private static MouseEvent left(PixelCanvas on) {
        return new MouseEvent(on, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, 1, 1, 1, false, MouseEvent.BUTTON1);
    }

    /** A click of the left or of the right button on a square, for the tests of the windows. */
    public static void press(PixelCanvas on, Point p, boolean left) {
        MouseEvent e = left ? left(on) : new MouseEvent(on, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, 1, 1, 1, false, MouseEvent.BUTTON3);
        on.press(p, e);
        on.release(p, e);
    }

    private static void drag(PixelCanvas on, Point from, Point to) {
        on.press(from, left(on));
        on.drag(to, left(on));
        on.release(to, left(on));
    }

    /** A part put down half outside, then taken again. */
    private void outside() {
        Rectangle part = new Rectangle(4, 4, 4, 4);
        canvas.show(square(16, part));
        canvas.select(part);
        canvas.use(PixelCanvas.Tool.SELECT);
        drag(canvas, new Point(5, 5), new Point(-1, 5));
        canvas.drop();
        boolean half = count(canvas.picture()) == 8 && canvas.selection().equals(new Rectangle(0, 4, 2, 4));
        drag(canvas, new Point(1, 5), new Point(2, 5));
        canvas.drop();
        check("a part put down half outside keeps what is inside, also when it is moved again", half && count(canvas.picture()) == 8
                && canvas.picture().get(1, 5) == RED);
        drag(canvas, new Point(2, 5), new Point(-9, 5));
        canvas.drop();
        check("put down outside, nothing is selected any more", canvas.selection() == null && canvas.picture().cut(canvas.selection()).blank());
    }

    private void keyDuringStroke() {
        canvas.show(Pixels.empty(16, 16));
        canvas.press(new Point(2, 2), left(canvas));
        canvas.drag(new Point(6, 2), left(canvas));
        canvas.use(PixelCanvas.Tool.SELECT);
        canvas.release(new Point(6, 2), left(canvas));
        check("a tool taken by its key in the middle of a stroke ends the stroke, which is kept", told == 1 && count(canvas.picture()) == 5);
    }

    private static Painter painter() {
        Map<String, String> strips = new LinkedHashMap<>();
        strips.put("walk", "Walk");
        Painter p = new Painter(strips, () -> { }, s -> { });
        p.open(new Drawing(16, 16, List.of(new Drawing.Strip("walk", 7, List.of(square(16, new Rectangle(4, 4, 4, 4)))))));
        return p;
    }

    /** The button with this text, somewhere in a window. */
    public static AbstractButton button(Container in, String text) {
        for (Component c : in.getComponents()) {
            AbstractButton found = c instanceof AbstractButton b && text.equals(b.getText()) ? b
                    : c instanceof Container inside ? button(inside, text) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void pasteMoved() {
        Painter p = painter();
        p.canvas().select(new Rectangle(4, 4, 4, 4));
        button(p, "Copy").doClick();
        button(p, "Paste").doClick();
        drag(p.canvas(), new Point(5, 5), new Point(5, 10));
        p.canvas().drop();
        check("a part pasted, then dragged away, leaves what was under it", count(p.canvas().picture()) == 16 + 16 + 0 && p.canvas().picture().get(5, 5) == RED);
    }

    private static void copyWhileHeld() {
        Painter p = painter();
        p.canvas().select(new Rectangle(4, 4, 4, 4));
        p.canvas().use(PixelCanvas.Tool.SELECT);
        p.canvas().press(new Point(5, 5), left(p.canvas()));
        p.canvas().drag(new Point(8, 5), left(p.canvas()));
        button(p, "Copy frame").doClick();
        List<Pixels> frames = p.drawing().strip("walk").frames();
        check("a frame copied while a part of it is held is copied as it shows", frames.size() == 2 && frames.get(0).equals(frames.get(1))
                && frames.get(1).get(10, 5) == RED && p.frame() == 1);
    }

    private static void parts() {
        Pixels two = square(16, new Rectangle(2, 2, 2, 2)).rect(10, 10, 11, 11, true, Brush.of(RED));
        check("an outline stays in the part selected", count(two.outline(RED, new Rectangle(0, 0, 8, 8))) == 8 + 8 && count(two.outline(RED, null)) == 8 + 16);
        Pixels half = Pixels.empty(2, 1).line(0, 0, 0, 0, Brush.of(RED)).line(1, 0, 1, 0, Brush.of(SEE)), dot = half.smooth(1, 1);
        double solid = 0xFF + 0x80;
        check("shown smaller, a see-through square counts for less, as in the game",
                (dot.get(0, 0) >> 16 & 255) == Math.round((0xC0 * 255 + 0x10 * 128) / solid) && dot.get(0, 0) >>> 24 == Math.round(solid / 2));
    }
}
