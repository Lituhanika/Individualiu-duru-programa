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

import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.util.Fmt;
import lt.duru.braizytojas.export.SheetPainter;

/**
 * Lapo peržiūra: ratukas – mastelis apie žymeklį, tempimas – stumdymas, dvigubas spustelėjimas – visas lapas.
 * Jei nurodytas {@link #setEditHandler}, su parametru susietus matmenis galima spustelėti ir įvesti naują reikšmę.
 */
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
    /** Įvesta matmens reikšmė: matmuo ir naujas skaičius (mm); {@code null} – matmenys nekeičiami. */
    private java.util.function.BiConsumer<Prim.Edit, Double> editHandler;
    /** Matmuo po pele (ekrano stačiakampis) ir atidarytas įvedimo laukas. */
    private java.awt.geom.Rectangle2D hoverBox;
    private javax.swing.JTextField editor;
    private Prim.Edit editing;
    private static final String TIP = "Ratukas – mastelis, tempimas – stumdymas, dvigubas spustelėjimas – visas lapas";

    SheetCanvas() {
        setBackground(BACKGROUND);
        setLayout(null); // įvedimo laukas dedamas tiesiai ant lapo
        setToolTipText(TIP);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (editor != null) commitEdit();
                if (editor != null) return;
                if (editHandler != null && SwingUtilities.isLeftMouseButton(e)) {
                    Prim.Text t = editableAt(e.getX(), e.getY());
                    if (t != null) {
                        startEdit(t);
                        return;
                    }
                }
                drag = e.getPoint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (editHandler == null) return;
                Prim.Text t = editableAt(e.getX(), e.getY());
                java.awt.geom.Rectangle2D b = t == null ? null : screenBox(t);
                if (b == null ? hoverBox != null : !b.equals(hoverBox)) {
                    hoverBox = b;
                    setCursor(java.awt.Cursor.getPredefinedCursor(b == null ? java.awt.Cursor.DEFAULT_CURSOR
                            : java.awt.Cursor.HAND_CURSOR));
                    setToolTipText(t == null ? TIP : t.edit().param().label + " – spustelėkite ir įveskite naują reikšmę");
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (drag == null) return;
                offX += e.getX() - drag.x;
                offY += e.getY() - drag.y;
                hoverBox = null;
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
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && editor == null
                        && (editHandler == null || editableAt(e.getX(), e.getY()) == null)) fit();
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

    /** Įjungia matmenų keitimą spustelėjus: {@code handler} gauna matmenį ir įvestą reikšmę (mm). */
    void setEditHandler(java.util.function.BiConsumer<Prim.Edit, Double> handler) {
        editHandler = handler;
    }

    /** Su parametru susietas matmens tekstas po tašku (ekrano px) arba {@code null}. */
    Prim.Text editableAt(int x, int y) {
        if (sheet == null) return null;
        for (Prim p : sheet.prims()) {
            if (p instanceof Prim.Text t && t.edit() != null) {
                java.awt.geom.Rectangle2D b = screenBox(t);
                if (b.contains(x, y)) return t;
            }
        }
        return null;
    }

    /** Teksto stačiakampis ekrane (su 3 px paraštėmis). */
    java.awt.geom.Rectangle2D screenBox(Prim.Text t) {
        Bounds b = new Bounds();
        t.extend(b);
        double h = sheet.height();
        double x0 = offX + b.minX * zoom, x1 = offX + b.maxX * zoom;
        double y0 = offY + (h - b.maxY) * zoom, y1 = offY + (h - b.minY) * zoom;
        return new java.awt.geom.Rectangle2D.Double(x0 - 3, y0 - 3, x1 - x0 + 6, y1 - y0 + 6);
    }

    /** Atidaro įvedimo lauką matmens vietoje: Enter – pritaikyti, Esc – atšaukti. */
    void startEdit(Prim.Text t) {
        closeEditor();
        editing = t.edit();
        editor = new javax.swing.JTextField(Fmt.mm(Math.round(editing.shown() * 10) / 10.0));
        editor.setFont(getFont().deriveFont(java.awt.Font.BOLD, 13f));
        editor.setHorizontalAlignment(javax.swing.JTextField.CENTER);
        editor.setBorder(javax.swing.BorderFactory.createLineBorder(new Color(0x1565C0), 2));
        editor.setToolTipText(editing.param().label + ", mm – Enter pritaiko, Esc atšaukia");
        java.awt.geom.Rectangle2D b = screenBox(t);
        int w = (int) Math.max(80, Math.min(b.getWidth(), 120) + 24), h = 26;
        editor.setBounds((int) (b.getCenterX() - w / 2.0), (int) (b.getCenterY() - h / 2.0), w, h);
        editor.addActionListener(ev -> commitEdit());
        editor.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) closeEditor();
            }
        });
        editor.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                if (editor != null && e.getSource() == editor) commitEdit();
            }
        });
        add(editor);
        editor.selectAll();
        editor.requestFocusInWindow();
        repaint();
    }

    /** Pritaiko įvestą skaičių; netinkamas – laukas lieka atidarytas ir paraudonuoja. */
    void commitEdit() {
        if (editor == null || editing == null) return;
        double v;
        try {
            v = Double.parseDouble(editor.getText().trim().replace(',', '.').replace(" ", ""));
        } catch (NumberFormatException ex) {
            editor.setBackground(new Color(0xFFCDD2));
            return;
        }
        if (!Double.isFinite(v) || v < 0) {
            editor.setBackground(new Color(0xFFCDD2));
            return;
        }
        Prim.Edit e = editing;
        closeEditor();
        if (Math.abs(v - e.shown()) > 0.05) editHandler.accept(e, v);
    }

    private void closeEditor() {
        if (editor == null) return;
        javax.swing.JTextField f = editor;
        editor = null;
        editing = null;
        remove(f);
        repaint();
    }

    void setSheet(Sheet s) {
        closeEditor();
        hoverBox = null;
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
        hoverBox = null;
        closeEditor();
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
            if (hoverBox != null && editor == null) {
                // Matmuo po pele – jį galima spustelėti ir pakeisti
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new Color(0x15, 0x65, 0xC0, 40));
                g.fill(hoverBox);
                g.setColor(new Color(0x1565C0));
                g.setStroke(new java.awt.BasicStroke(1.5f));
                g.draw(new java.awt.geom.RoundRectangle2D.Double(hoverBox.getX(), hoverBox.getY(), hoverBox.getWidth(),
                        hoverBox.getHeight(), 6, 6));
            }
        } finally {
            g.dispose();
        }
    }
}
