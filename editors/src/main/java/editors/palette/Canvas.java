package editors.palette;

import editors.common.ZoomView;

import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * The picture, zoomed and panned ({@link ZoomView}): the right button picks a colour, the left one uses the tool. A grid shows
 * from 8 screen pixels per picture pixel.
 */
@SuppressWarnings("serial")
final class Canvas extends ZoomView {

    enum Tool { PENCIL, BRUSH, LINE, RECT, FILL, PICK }

    private static final Color GRID = new Color(0, 0, 0, 60);

    private final Picture pic;
    Tool tool = Tool.BRUSH;
    int size = 8;
    int color;
    /** Picture pixels outside the legend shown alone (the rest darkened). */
    BufferedImage unknownOverlay;
    /** What a colour means, for the status line (set by the editor). */
    IntFunction<String> nameOf = rgb -> "";

    private Point dragFrom, lastPx;

    private final Runnable changed;
    private final IntConsumer picked;
    private final Consumer<String> status;

    Canvas(Picture pic, Runnable changed, IntConsumer picked, Consumer<String> status) {
        super(0.05, 48);
        this.pic = pic;
        this.changed = changed;
        this.picked = picked;
        this.status = status;
    }

    @Override
    protected int pictureWidth() {
        return pic.w;
    }

    @Override
    protected int pictureHeight() {
        return pic.h;
    }

    private void pick(Point p) {
        if (pic.inside(p.x, p.y)) {
            picked.accept(pic.get(p.x, p.y));
        }
    }

    private boolean picks(MouseEvent e) {
        return SwingUtilities.isRightMouseButton(e) || tool == Tool.PICK;
    }

    @Override
    protected void press(Point p, MouseEvent e) {
        if (picks(e)) {
            pick(p);
            return;
        }
        if (!SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        dragFrom = p;
        lastPx = p;
        switch (tool) {
            case PENCIL, BRUSH -> {
                pic.begin();
                pic.dot(p.x, p.y, tool == Tool.PENCIL ? 1 : size, color);
            }
            case FILL -> {
                pic.begin();
                pic.fill(p.x, p.y, color);
                finish();
            }
            default -> {
            }
        }
    }

    @Override
    protected void drag(Point p, MouseEvent e) {
        if (picks(e)) {
            pick(p);
        } else if (dragFrom != null && (tool == Tool.PENCIL || tool == Tool.BRUSH)) {
            pic.line(lastPx.x, lastPx.y, p.x, p.y, tool == Tool.PENCIL ? 1 : size, color);
            lastPx = p;
        }
    }

    @Override
    protected void release(Point p, MouseEvent e) {
        if (dragFrom == null || !SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        switch (tool) {
            case LINE -> {
                pic.begin();
                pic.line(dragFrom.x, dragFrom.y, p.x, p.y, size, color);
            }
            case RECT -> {
                pic.begin();
                pic.rect(dragFrom.x, dragFrom.y, p.x, p.y, color);
            }
            default -> {
            }
        }
        finish();
    }

    private void finish() {
        dragFrom = null;
        if (pic.end()) {
            changed.run();
        }
    }

    @Override
    protected void tell() {
        if (hover == null || !pic.inside(hover.x, hover.y)) {
            status.accept(String.format("zoom %.0f%%", scale() * 100));
            return;
        }
        status.accept(hover.x + ", " + hover.y + "   #" + Legend.hex(pic.get(hover.x, hover.y)) + " "
                + nameOf.apply(pic.get(hover.x, hover.y)) + "   zoom " + Math.round(scale() * 100) + "%");
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
        AffineTransform at = view();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(pic.image, at, null);
        if (unknownOverlay != null) {
            g.drawImage(unknownOverlay, at, null);
        }
        if (scale() >= 8) {
            grid(g, GRID, 1);
        }
        g.transform(at);
        g.setStroke(new BasicStroke((float) (1.5 / scale())));
        if (dragFrom != null && hover != null && (tool == Tool.LINE || tool == Tool.RECT)) {
            g.setColor(new Color(color));
            if (tool == Tool.LINE) {
                g.drawLine(dragFrom.x, dragFrom.y, hover.x, hover.y);
            } else {
                g.fillRect(Math.min(dragFrom.x, hover.x), Math.min(dragFrom.y, hover.y), Math.abs(hover.x - dragFrom.x) + 1,
                        Math.abs(hover.y - dragFrom.y) + 1);
            }
        }
        if (hover != null && tool != Tool.PICK && tool != Tool.FILL && tool != Tool.RECT) {
            int s = tool == Tool.PENCIL ? 1 : size;
            g.setColor(Color.WHITE);
            double o = s % 2 == 0 ? 0 : 0.5;
            g.draw(new Ellipse2D.Double(hover.x + o - s / 2.0, hover.y + o - s / 2.0, s, s));
        }
        g.dispose();
    }
}
