package editors.common;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;

/**
 * A picture zoomed and panned: the wheel zooms around the pointer, the middle button or Space + drag pans, the arrows too.
 * The other presses go to the editor's own tools, in picture pixels.
 */
@SuppressWarnings("serial")
public abstract class ZoomView extends JComponent {

    private final double minScale, maxScale;
    private double scale = 1, vx, vy;
    private Point panFrom;
    private double panVx, panVy;
    private boolean space;
    /** Asked to show the whole picture before it had a size. */
    private boolean fitLater;
    /** The picture pixel under the pointer, or null. */
    protected Point hover;

    protected ZoomView(double minScale, double maxScale) {
        this.minScale = minScale;
        this.maxScale = maxScale;
        setFocusable(true);
        setBackground(new Color(40, 40, 46));
        Mouse m = new Mouse();
        addMouseListener(m);
        addMouseMotionListener(m);
        addMouseWheelListener(m);
        addKeyListener(new Keys());
    }

    protected abstract int pictureWidth();

    protected abstract int pictureHeight();

    /** A button other than the panning ones, pressed, dragged and released at a picture pixel (maybe outside the picture). */
    protected abstract void press(Point p, MouseEvent e);

    protected abstract void drag(Point p, MouseEvent e);

    protected abstract void release(Point p, MouseEvent e);

    /** The pointer or the zoom moved: the status line's turn. */
    protected abstract void tell();

    public final double scale() {
        return scale;
    }

    /** Shows the whole picture: now, or as soon as the view has a size (its window or its tab opens). */
    public final void fit() {
        fitLater = getWidth() == 0 || getHeight() == 0;
        int cw = Math.max(1, getWidth()), ch = Math.max(1, getHeight());
        scale = Math.min(maxScale, Math.min((double) cw / pictureWidth(), (double) ch / pictureHeight()) * 0.98);
        vx = pictureWidth() / 2.0 - cw / 2.0 / scale;
        vy = pictureHeight() / 2.0 - ch / 2.0 / scale;
        repaint();
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        if (fitLater && width > 0 && height > 0) {
            fit();
        }
    }

    public final void zoomAt(Point screen, double factor) {
        double ix = vx + screen.x / scale, iy = vy + screen.y / scale;
        scale = Math.max(minScale, Math.min(maxScale, scale * factor));
        vx = ix - screen.x / scale;
        vy = iy - screen.y / scale;
        tell();
        repaint();
    }

    public final void zoomCentre(double factor) {
        zoomAt(new Point(getWidth() / 2, getHeight() / 2), factor);
    }

    protected final Point toPicture(Point s) {
        return new Point((int) Math.floor(vx + s.x / scale), (int) Math.floor(vy + s.y / scale));
    }

    /** From picture pixels to the screen. */
    protected final AffineTransform view() {
        AffineTransform at = new AffineTransform();
        at.scale(scale, scale);
        at.translate(-vx, -vy);
        return at;
    }

    /** Lines between the picture's pixels, one every {@code step}. */
    protected final void grid(Graphics2D g, Color color, int step) {
        g.setColor(color);
        int w = pictureWidth(), h = pictureHeight();
        int x0 = Math.max(0, (int) vx), y0 = Math.max(0, (int) vy);
        int x1 = Math.min(w, (int) (vx + getWidth() / scale) + 1), y1 = Math.min(h, (int) (vy + getHeight() / scale) + 1);
        for (int x = x0 + Math.floorMod(-x0, step); x <= x1; x += step) {
            int sx = (int) Math.round((x - vx) * scale);
            g.drawLine(sx, (int) ((y0 - vy) * scale), sx, (int) ((y1 - vy) * scale));
        }
        for (int y = y0 + Math.floorMod(-y0, step); y <= y1; y += step) {
            int sy = (int) Math.round((y - vy) * scale);
            g.drawLine((int) ((x0 - vx) * scale), sy, (int) ((x1 - vx) * scale), sy);
        }
    }

    private void pan(int dx, int dy) {
        vx += dx / scale;
        vy += dy / scale;
        repaint();
    }

    private final class Mouse extends MouseAdapter {
        @Override
        public void mousePressed(MouseEvent e) {
            requestFocusInWindow();
            if (SwingUtilities.isMiddleMouseButton(e) || space && SwingUtilities.isLeftMouseButton(e)) {
                panFrom = e.getPoint();
                panVx = vx;
                panVy = vy;
            } else {
                press(toPicture(e.getPoint()), e);
            }
            repaint();
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            hover = toPicture(e.getPoint());
            if (panFrom != null) {
                vx = panVx - (e.getX() - panFrom.x) / scale;
                vy = panVy - (e.getY() - panFrom.y) / scale;
            } else {
                drag(hover, e);
            }
            tell();
            repaint();
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (panFrom != null) {
                panFrom = null;
            } else {
                release(toPicture(e.getPoint()), e);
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
    }

    private final class Keys extends KeyAdapter {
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
    }
}
