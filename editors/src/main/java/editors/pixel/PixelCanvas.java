package editors.pixel;

import editors.common.ZoomView;

import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * One picture painted square by square. The left button uses the tool, the right one picks a colour. The canvas shows a finished
 * picture and gives back a new one at the end of each stroke; it knows nothing of frames.
 */
@SuppressWarnings("serial")
public final class PixelCanvas extends ZoomView {

    /** The tools, with the key that takes each one and what it does. */
    public enum Tool {
        PENCIL("Pencil", 'B', "Paints squares"), ERASER("Eraser", 'E', "Rubs squares out"), LINE("Line", 'L', "A straight line"),
        RECT("Rectangle", 'R', "A rectangle, full or not"), OVAL("Oval", 'O', "An oval, full or not"),
        FILL("Fill", 'F', "Fills an area of one colour"), RECOLOUR("Recolour", 'C', "Turns every square of a colour into yours"),
        LIGHTEN("Lighten", 'K', "Makes squares lighter"), DARKEN("Darken", 'J', "Makes squares darker"),
        SELECT("Select", 'S', "Draws a frame around a part, then drag it to move it"), PICK("Pick", 'P', "Takes a colour (or the right button)");

        public final String title, tip;
        public final char key;

        Tool(String title, char key, String tip) {
            this.title = title;
            this.key = key;
            this.tip = tip;
        }
    }

    /** What a click does in place of the tool in hand, until another tool is taken. */
    public interface Placing {
        void put(Point p);

        /** The right button: takes away what was put. */
        void take(Point p);

        /** A tool is in hand again. */
        void over();
    }

    private static final Color GRID = new Color(0, 0, 0, 45), TILE_GRID = new Color(0, 0, 0, 110);
    private static final Color CHECK_A = new Color(94, 96, 104), CHECK_B = new Color(82, 84, 92), GUIDE = new Color(255, 210, 60, 150);
    private static final double SHADE = 0.12;

    public Tool tool = Tool.PENCIL;
    public int argb = 0xFF000000, size = 1;
    public boolean mirrorX, mirrorY, full = true, showGrid = true;
    /** The frame before or after, shown through (null: none). */
    public Pixels ghost;
    /** A line of the picture to keep in mind (a creature's feet), as a share of its height; below 0: none. */
    public double guide = -1;
    /** How a colour with a meaning of its own shows on the canvas (null: as it is). */
    public Consumer<BufferedImage> dress = i -> {
    };

    /** What lies behind the picture, shown through its empty squares (null: a chequered board). */
    public BufferedImage under;
    /** More marks over the picture, in squares (null: none); a line every so many squares helps to count. */
    public Consumer<Graphics2D> marks;
    public int gridStep = 8;
    /** A colour made lighter or darker: one with a meaning of its own may change otherwise. */
    public Pixels.Shade shade = Pixels::shaded;

    private Pixels picture = Pixels.empty(16, 16), before;
    private BufferedImage shown;
    private Rectangle selection;
    /** A part lifted from the picture: it follows the pointer until it is dropped. */
    private Pixels lifted;
    private Point from, last, liftedAt;
    private Placing placing;

    private final Consumer<Pixels> painted;
    private final IntConsumer picked;
    private final Consumer<String> status;

    public PixelCanvas(Consumer<Pixels> painted, IntConsumer picked, Consumer<String> status) {
        super(0.5, 64);
        this.painted = painted;
        this.picked = picked;
        this.status = status;
    }

    // ---------------------------------------------------------------- the picture

    /** Shows another picture (another frame, an undo); a part being moved is dropped where it was. */
    public void show(Pixels p) {
        boolean other = p.w != picture.w || p.h != picture.h;
        picture = p;
        lifted = null;
        from = null;
        before = null;
        if (other) {
            selection = null;
            fit();
        }
        refresh();
    }

    public Pixels picture() {
        return picture;
    }

    /** Draws the picture again, after what dresses it changed. */
    public void refresh() {
        shown = (lifted == null ? picture : picture.paste(lifted, liftedAt.x, liftedAt.y)).image();
        dress.accept(shown);
        repaint();
    }

    private void change(Pixels p) {
        picture = p;
        refresh();
    }

    /** The end of a stroke, or a whole change: told once. */
    public void finish(Pixels p) {
        change(p);
        painted.accept(p);
    }

    /** The part chosen, or null for the whole picture. */
    public Rectangle selection() {
        return selection;
    }

    public void select(Rectangle r) {
        drop();
        choose(r);
        repaint();
    }

    /** The part chosen, as far as it lies on the picture. */
    private void choose(Rectangle r) {
        Rectangle in = r == null ? null : r.intersection(picture.all());
        selection = in == null || in.isEmpty() ? null : in;
    }

    /** Lays a picture on this one as a lifted part, at the selection's corner, ready to be dragged. */
    public void lay(Pixels p) {
        drop();
        Point at = selection == null ? new Point(Math.max(0, (picture.w - p.w) / 2), Math.max(0, (picture.h - p.h) / 2))
                : selection.getLocation();
        lifted = p;
        liftedAt = at;
        selection = new Rectangle(at.x, at.y, p.w, p.h);
        tool = Tool.SELECT;
        refresh();
    }

    /** What the mouse holds goes in the picture for good: the part being moved, or the stroke not finished yet. */
    public void drop() {
        boolean drawing = from != null && before != null && picture != before;
        from = null;
        before = null;
        if (lifted != null) {
            Pixels p = picture.paste(lifted, liftedAt.x, liftedAt.y);
            lifted = null;
            choose(selection);
            finish(p);
        } else if (drawing) {
            finish(picture);
        }
    }

    /** Takes another tool; what the mouse holds is put down first. */
    public void use(Tool t) {
        if (t != Tool.SELECT || lifted == null) {
            drop();
        }
        tool = t;
        clicksGoTo(null);
        repaint();
    }

    /** The clicks go there from now on (null: to the tool in hand). */
    public void place(Placing what) {
        drop();
        clicksGoTo(what);
    }

    private void clicksGoTo(Placing what) {
        Placing was = placing;
        placing = what;
        if (was != null && was != what) {
            was.over();
        }
    }

    private Pixels.Brush brush() {
        return new Pixels.Brush(tool == Tool.ERASER ? 0 : argb, size, mirrorX, mirrorY, selection);
    }

    // ---------------------------------------------------------------- the pointer

    private boolean picks(MouseEvent e) {
        return SwingUtilities.isRightMouseButton(e) || tool == Tool.PICK;
    }

    private void pick(Point p) {
        int c = picture.get(p.x, p.y);
        if (c != 0) {
            picked.accept(c);
        }
    }

    @Override
    protected void press(Point p, MouseEvent e) {
        if (placing != null) {
            if (SwingUtilities.isLeftMouseButton(e)) {
                placing.put(p);
            } else if (SwingUtilities.isRightMouseButton(e)) {
                placing.take(p);
            }
            return;
        }
        if (picks(e)) {
            pick(p);
            return;
        }
        if (!SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        if (tool == Tool.SELECT) {
            grab(p);
        }
        from = p;
        last = p;
        before = picture;
        switch (tool) {
            case PENCIL, ERASER, LIGHTEN, DARKEN -> stroke(p);
            case FILL -> finish(picture.fill(p.x, p.y, brush()));
            case RECOLOUR -> {
                if (picture.inside(p.x, p.y) && picture.get(p.x, p.y) != 0) {
                    finish(picture.recolour(picture.get(p.x, p.y), argb, selection));
                }
            }
            default -> {
            }
        }
    }

    @Override
    protected void drag(Point p, MouseEvent e) {
        if (placing != null) {
            return;
        }
        if (picks(e)) {
            pick(p);
            return;
        }
        if (from == null) {
            return;
        }
        switch (tool) {
            case PENCIL, ERASER, LIGHTEN, DARKEN -> stroke(p);
            case LINE, RECT, OVAL -> change(shape(p));
            case SELECT -> {
                if (lifted == null) {
                    selection = between(from, p).intersection(picture.all());
                } else {
                    liftedAt = new Point(liftedAt.x + p.x - last.x, liftedAt.y + p.y - last.y);
                    selection = new Rectangle(liftedAt.x, liftedAt.y, lifted.w, lifted.h);
                    refresh();
                }
                last = p;
            }
            default -> {
            }
        }
    }

    @Override
    protected void release(Point p, MouseEvent e) {
        if (from == null || !SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        switch (tool) {
            case PENCIL, ERASER, LIGHTEN, DARKEN -> finish(picture);
            case LINE, RECT, OVAL -> finish(shape(p));
            case SELECT -> {
                if (lifted == null && (from.equals(p) || selection != null && selection.isEmpty())) {
                    selection = null;       // a click beside: the whole picture again
                }
            }
            default -> {
            }
        }
        from = null;
        before = null;
    }

    private void stroke(Point p) {
        Pixels next = switch (tool) {
            case LIGHTEN -> picture.shadeLine(last.x, last.y, p.x, p.y, SHADE, brush(), before, shade);
            case DARKEN -> picture.shadeLine(last.x, last.y, p.x, p.y, -SHADE, brush(), before, shade);
            default -> picture.line(last.x, last.y, p.x, p.y, brush());
        };
        last = p;
        change(next);
    }

    private Pixels shape(Point p) {
        return switch (tool) {
            case LINE -> before.line(from.x, from.y, p.x, p.y, brush());
            case RECT -> before.rect(from.x, from.y, p.x, p.y, full, brush());
            default -> before.oval(from.x, from.y, p.x, p.y, full, brush());
        };
    }

    /** A press inside the selection lifts it (to move it); outside, it puts it down and starts another. */
    private void grab(Point p) {
        if (selection != null && selection.contains(p)) {
            if (lifted == null) {
                lifted = picture.cut(selection);
                liftedAt = selection.getLocation();
                change(picture.clear(selection));
            }
            return;
        }
        drop();
        selection = null;
    }

    private static Rectangle between(Point a, Point b) {
        return new Rectangle(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.abs(a.x - b.x) + 1, Math.abs(a.y - b.y) + 1);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected int pictureWidth() {
        return picture.w;
    }

    @Override
    protected int pictureHeight() {
        return picture.h;
    }

    @Override
    protected void tell() {
        String at = hover != null && picture.inside(hover.x, hover.y)
                ? hover.x + ", " + hover.y + "   " + name(picture.get(hover.x, hover.y)) + "   " : "";
        String part = selection == null ? "" : "part " + selection.width + " x " + selection.height + "   ";
        status.accept(at + part + picture.w + " x " + picture.h + " squares, zoom " + Math.round(scale() * 100) + "%");
    }

    private static String name(int c) {
        return c == 0 ? "see-through" : String.format("#%06X", c & 0xFFFFFF);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        AffineTransform at = view();
        Graphics2D p = (Graphics2D) g.create();
        p.transform(at);
        if (under != null) {
            p.drawImage(under, 0, 0, picture.w, picture.h, null);
        }
        for (int y = 0; under == null && y < picture.h; y += 4) {
            for (int x = 0; x < picture.w; x += 4) {
                p.setColor((x + y) / 4 % 2 == 0 ? CHECK_A : CHECK_B);
                p.fillRect(x, y, Math.min(4, picture.w - x), Math.min(4, picture.h - y));
            }
        }
        if (ghost != null) {
            p.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
            p.drawImage(ghost.image(), 0, 0, null);
            p.setComposite(AlphaComposite.SrcOver);
        }
        if (shown != null) {
            p.drawImage(shown, 0, 0, null);
        }
        marks(p);
        p.dispose();
        if (showGrid && scale() >= 6) {
            grid(g, GRID, 1);
            grid(g, TILE_GRID, gridStep);
        }
        g.dispose();
    }

    /** The middle of the mirrors, the guide line, the selection and the tip of the brush, over the picture. */
    private void marks(Graphics2D p) {
        float one = (float) (1.5 / scale());
        p.setStroke(new BasicStroke(one));
        p.setColor(GUIDE);
        if (guide >= 0) {
            p.draw(new Line2D.Double(0, picture.h * guide, picture.w, picture.h * guide));
        }
        if (marks != null) {
            marks.accept(p);
        }
        if (mirrorX) {
            p.draw(new Line2D.Double(picture.w / 2.0, 0, picture.w / 2.0, picture.h));
        }
        if (mirrorY) {
            p.draw(new Line2D.Double(0, picture.h / 2.0, picture.w, picture.h / 2.0));
        }
        if (selection != null) {
            p.setColor(Color.WHITE);
            p.draw(selection);
            p.setColor(Color.BLACK);
            p.setStroke(new BasicStroke(one, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{4 * one, 4 * one}, 0));
            p.draw(selection);
        } else if (hover != null && tool != Tool.SELECT) {
            int s = placing != null || tool == Tool.FILL || tool == Tool.RECOLOUR || tool == Tool.PICK ? 1 : size;
            p.setColor(Color.WHITE);
            p.drawRect(hover.x - s / 2, hover.y - s / 2, s, s);
        }
    }
}
