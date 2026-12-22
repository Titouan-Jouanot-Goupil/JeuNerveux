package editors.palette;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * The picture, zoomed and panned: the wheel zooms around the pointer, the middle button or Space + drag pans, the right
 * button picks a colour, the left one uses the tool. A grid shows from 8 screen pixels per picture pixel.
 */
@SuppressWarnings("serial")
final class Canvas extends JComponent {

    enum Tool { PENCIL, BRUSH, LINE, RECT, FILL, PICK }

    private final Picture pic;
    Tool tool = Tool.BRUSH;
    int size = 8;
    int color;
    /** Picture pixels outside the legend shown alone (the rest darkened). */
    BufferedImage unknownOverlay;
    /** What a colour means, for the status line (set by the editor). */
    IntFunction<String> nameOf = rgb -> "";

    private double scale = 1, vx, vy;
    private Point hover, dragFrom, lastPx, panFrom;
    private double panVx, panVy;
    private boolean space;

    private final Runnable changed;
    private final IntConsumer picked;
    private final Consumer<String> status;

    Canvas(Picture pic, Runnable changed, IntConsumer picked, Consumer<String> status) {
        this.pic = pic;
        this.changed = changed;
        this.picked = picked;
        this.status = status;
        setFocusable(true);
        setBackground(new Color(40, 40, 46));
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                Point p = toPicture(e.getPoint());
                if (SwingUtilities.isMiddleMouseButton(e) || space && SwingUtilities.isLeftMouseButton(e)) {
                    panFrom = e.getPoint();
                    panVx = vx;
                    panVy = vy;
                } else if (SwingUtilities.isRightMouseButton(e) || tool == Tool.PICK) {
                    pick(p);
                } else if (SwingUtilities.isLeftMouseButton(e)) {
                    press(p);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                hover = toPicture(e.getPoint());
                if (panFrom != null) {
                    vx = panVx - (e.getX() - panFrom.x) / scale;
                    vy = panVy - (e.getY() - panFrom.y) / scale;
                } else if (SwingUtilities.isRightMouseButton(e) || tool == Tool.PICK) {
                    pick(hover);
                } else if (dragFrom != null) {
                    drag(hover);
                }
                tell();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (panFrom != null) {
                    panFrom = null;
                } else if (dragFrom != null && SwingUtilities.isLeftMouseButton(e)) {
                    release(toPicture(e.getPoint()));
                }
                repaint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                hover = toPicture(e.getPoint());
                tell();
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = null;
                repaint();
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                zoomAt(e.getPoint(), Math.pow(1.25, -e.getPreciseWheelRotation()));
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
        addMouseWheelListener(m);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_SPACE -> space = true;
                    case KeyEvent.VK_LEFT -> pan(-40, 0);
                    case KeyEvent.VK_RIGHT -> pan(40, 0);
                    case KeyEvent.VK_UP -> pan(0, -40);
                    case KeyEvent.VK_DOWN -> pan(0, 40);
                    default -> {
                    }
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    space = false;
                }
            }
        });
    }

    double scale() {
        return scale;
    }

    private void pan(int dx, int dy) {
        vx += dx / scale;
        vy += dy / scale;
        repaint();
    }

    void fit() {
        int cw = Math.max(1, getWidth()), ch = Math.max(1, getHeight());
        scale = Math.min((double) cw / pic.w, (double) ch / pic.h) * 0.98;
        vx = pic.w / 2.0 - cw / 2.0 / scale;
        vy = pic.h / 2.0 - ch / 2.0 / scale;
        repaint();
    }

    void zoomAt(Point screen, double factor) {
        double ix = vx + screen.x / scale, iy = vy + screen.y / scale;
        scale = Math.max(0.05, Math.min(48, scale * factor));
        vx = ix - screen.x / scale;
        vy = iy - screen.y / scale;
        tell();
        repaint();
    }

    void zoomCentre(double factor) {
        zoomAt(new Point(getWidth() / 2, getHeight() / 2), factor);
    }

    private Point toPicture(Point s) {
        return new Point((int) Math.floor(vx + s.x / scale), (int) Math.floor(vy + s.y / scale));
    }

    private void pick(Point p) {
        if (pic.inside(p.x, p.y)) {
            picked.accept(pic.get(p.x, p.y));
        }
    }

    private void press(Point p) {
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
        repaint();
    }

    private void drag(Point p) {
        if (tool == Tool.PENCIL || tool == Tool.BRUSH) {
            pic.line(lastPx.x, lastPx.y, p.x, p.y, tool == Tool.PENCIL ? 1 : size, color);
            lastPx = p;
        }
    }

    private void release(Point p) {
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

    private void tell() {
        if (hover == null || !pic.inside(hover.x, hover.y)) {
            status.accept(String.format("zoom %.0f%%", scale * 100));
            return;
        }
        status.accept(hover.x + ", " + hover.y + "   #" + Legend.hex(pic.get(hover.x, hover.y)) + " "
                + nameOf.apply(pic.get(hover.x, hover.y)) + "   zoom " + Math.round(scale * 100) + "%");
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
        AffineTransform at = new AffineTransform();
        at.scale(scale, scale);
        at.translate(-vx, -vy);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(pic.image, at, null);
        if (unknownOverlay != null) {
            g.drawImage(unknownOverlay, at, null);
        }
        if (scale >= 8) {
            grid(g);
        }
        g.transform(at);
        g.setStroke(new BasicStroke((float) (1.5 / scale)));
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

    private void grid(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 60));
        int x0 = Math.max(0, (int) vx), y0 = Math.max(0, (int) vy);
        int x1 = Math.min(pic.w, (int) (vx + getWidth() / scale) + 1), y1 = Math.min(pic.h, (int) (vy + getHeight() / scale) + 1);
        for (int x = x0; x <= x1; x++) {
            int sx = (int) Math.round((x - vx) * scale);
            g.drawLine(sx, (int) ((y0 - vy) * scale), sx, (int) ((y1 - vy) * scale));
        }
        for (int y = y0; y <= y1; y++) {
            int sy = (int) Math.round((y - vy) * scale);
            g.drawLine((int) ((x0 - vx) * scale), sy, (int) ((x1 - vx) * scale), sy);
        }
    }
}
