package lt.duru.braizytojas.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.export.SheetPainter;

/** Lapo peržiūra: ratukas – mastelis apie žymeklį, tempimas – stumdymas, dvigubas spustelėjimas – visas lapas. */
final class SheetCanvas extends JPanel {
    private static final Color BACKGROUND = new Color(0xE5E7EB);
    private static final double MIN_ZOOM = 0.3;
    private static final double MAX_ZOOM = 40;

    private Sheet sheet;
    private double zoom = 1;
    private double offX;
    private double offY;
    /** Lapas pritaikomas prie srities, kol naudotojas pats nekeitė mastelio ar padėties. */
    private boolean autoFit = true;
    private Point drag;

    SheetCanvas() {
        setBackground(BACKGROUND);
        setToolTipText("Ratukas – mastelis, tempimas – stumdymas, dvigubas spustelėjimas – visas lapas");
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                drag = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (drag == null) return;
                offX += e.getX() - drag.x;
                offY += e.getY() - drag.y;
                autoFit = false;
                drag = e.getPoint();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                drag = null;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) fit();
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                zoomAt(e.getX(), e.getY(), Math.pow(1.15, -e.getPreciseWheelRotation()));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (autoFit) fit();
            }
        });
    }

    void setSheet(Sheet s) {
        boolean sizeChanged = sheet == null || sheet.width() != s.width() || sheet.height() != s.height();
        sheet = s;
        if (sizeChanged) fit();
        repaint();
    }

    void fit() {
        autoFit = true;
        if (sheet == null || getWidth() <= 0 || getHeight() <= 0) return;
        zoom = Math.min((getWidth() - 40) / sheet.width(), (getHeight() - 40) / sheet.height());
        zoom = Math.max(zoom, 0.05);
        offX = (getWidth() - sheet.width() * zoom) / 2;
        offY = (getHeight() - sheet.height() * zoom) / 2;
        repaint();
    }

    void zoomBy(double factor) {
        zoomAt(getWidth() / 2.0, getHeight() / 2.0, factor);
    }

    private void zoomAt(double x, double y, double factor) {
        double z = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
        double f = z / zoom;
        offX = x - (x - offX) * f;
        offY = y - (y - offY) * f;
        zoom = z;
        autoFit = false;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (sheet == null) return;
        Graphics2D g = (Graphics2D) g0.create();
        try {
            int x = (int) Math.round(offX), y = (int) Math.round(offY);
            int w = (int) Math.round(sheet.width() * zoom), h = (int) Math.round(sheet.height() * zoom);
            g.setColor(new Color(0, 0, 0, 40));
            g.fillRect(x + 4, y + 4, w, h);
            g.setColor(Color.WHITE);
            g.fillRect(x, y, w, h);
            SheetPainter.paint(g, sheet, zoom, offX, offY, 0.7);
        } finally {
            g.dispose();
        }
    }
}
