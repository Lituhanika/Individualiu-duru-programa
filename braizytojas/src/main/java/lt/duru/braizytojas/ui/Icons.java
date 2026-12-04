package lt.duru.braizytojas.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;

/**
 * Programos piktogramos, piešiamos vektoriškai (ryškios bet kokiu ekrano masteliu, be paveikslėlių failų).
 * Piešiama 24 × 24 vienetų tinklelyje ir ištempiama iki norimo dydžio.
 */
final class Icons {
    enum Kind {
        NEW, OPEN, SAVE, DRAW, EXPORT, PRINT, ZOOM_OUT, FIT, ZOOM_IN, PDF, DXF, CNC, PNG, CSV,
        // Braižymo langas
        UNDO, REDO, POINTER, ADD_POINT, REMOVE_POINT, STRAIGHT, CURVE, RESET_RECT,
        PANEL, PANEL_ARCH, GLASS, GLASS_ARCH, GLASS_CIRCLE, GROOVE_LINE, GROOVE_RECT, GROOVE_CIRCLE,
        COPY, MIRROR, CENTER, DELETE, CLEAR, GRID, SYMMETRY, HELP,
        STRIP_H, STRIP_V, PROFILE, PROFILE_LINE, INSERT, INSERT_CIRCLE, POLY, HANDLE_EL, MORE, VARIANTS, CATALOG, BACKGROUND, ORNAMENT
    }

    private static final Color INK = new Color(0x37474F);
    private static final Color PAPER = Color.WHITE;
    private static final Color BLUE = new Color(0x1E88E5);
    private static final Color FOLDER = new Color(0xFFCA28);
    private static final Color WOOD = new Color(0xC49A68);
    private static final Color GREEN = new Color(0x43A047);
    private static final Color RED = new Color(0xE53935);
    private static final Color LEAF = new Color(0xF3E4C6);
    private static final Color PANEL_C = new Color(0xD9B98C);
    private static final Color GLASS_C = new Color(0xBFE0F2);
    private static final Color GROOVE_C = new Color(0xA0287A);

    private Icons() {
    }

    /** Programos lango piktograma keliais dydžiais (durys su pieštuku šviesiame apvalintame fone). */
    static java.util.List<java.awt.Image> appImages() {
        java.util.List<java.awt.Image> out = new java.util.ArrayList<>();
        for (int size : new int[] {16, 20, 24, 32, 40, 48, 64, 128, 256}) {
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double r = size * 0.22;
            g.setColor(new Color(0xF5F7FA));
            g.fill(new RoundRectangle2D.Double(0, 0, size, size, r, r));
            g.setColor(BLUE);
            g.setStroke(new BasicStroke(Math.max(1f, size / 40f)));
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, size - 1, size - 1, r, r));
            int pad = Math.max(1, size / 10);
            of(Kind.DRAW, size - 2 * pad).paintIcon(null, g, pad, pad);
            g.dispose();
            out.add(img);
        }
        return out;
    }

    static Icon of(Kind kind, int size) {
        return of(kind, size, null);
    }

    /** {@code ink} – linijų spalva (pvz. balta ant spalvoto mygtuko); {@code null} – numatytoji. */
    static Icon of(Kind kind, int size, Color ink) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g.translate(x, y);
                g.scale(size / 24.0, size / 24.0);
                if (c != null && !c.isEnabled()) g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.35f));
                paint(g, kind, ink == null ? INK : ink);
                g.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private static void paint(Graphics2D g, Kind k, Color ink) {
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (k) {
            case NEW -> {
                page(g, ink);
                g.setColor(GREEN);
                g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(16, 14, 16, 22));
                g.draw(new Line2D.Double(12, 18, 20, 18));
            }
            case OPEN -> {
                Path2D back = new Path2D.Double();
                back.moveTo(2, 6);
                back.lineTo(9, 6);
                back.lineTo(11, 8);
                back.lineTo(20, 8);
                back.lineTo(20, 19);
                back.lineTo(2, 19);
                back.closePath();
                fillDraw(g, back, FOLDER.darker(), ink);
                Path2D front = new Path2D.Double();
                front.moveTo(2, 19);
                front.lineTo(5.5, 11);
                front.lineTo(23, 11);
                front.lineTo(19.5, 19);
                front.closePath();
                fillDraw(g, front, FOLDER, ink);
            }
            case SAVE -> {
                Path2D body = new Path2D.Double();
                body.moveTo(3, 3);
                body.lineTo(18, 3);
                body.lineTo(21, 6);
                body.lineTo(21, 21);
                body.lineTo(3, 21);
                body.closePath();
                fillDraw(g, body, BLUE, ink);
                fillDraw(g, new Rectangle2D.Double(7, 3, 9, 6), PAPER, ink);
                g.setColor(ink);
                g.fill(new Rectangle2D.Double(12.5, 4.2, 2, 3.6));
                fillDraw(g, new Rectangle2D.Double(6, 13, 12, 8), PAPER, ink);
                g.draw(new Line2D.Double(8.5, 16, 15.5, 16));
                g.draw(new Line2D.Double(8.5, 18.5, 15.5, 18.5));
            }
            case DRAW -> {
                // Durys su arka ir pieštukas
                Path2D door = new Path2D.Double();
                door.moveTo(4, 22);
                door.lineTo(4, 9);
                door.quadTo(4, 2.5, 10.5, 2.5);
                door.quadTo(17, 2.5, 17, 9);
                door.lineTo(17, 22);
                g.setColor(ink == INK ? WOOD : new Color(255, 255, 255, 60));
                g.fill(door);
                g.setColor(ink);
                g.draw(door);
                g.draw(new Line2D.Double(2, 22, 19, 22));
                g.fill(new Ellipse2D.Double(13.2, 13, 2, 2));
                Path2D pencil = new Path2D.Double();
                pencil.moveTo(12, 21);
                pencil.lineTo(12.8, 17.6);
                pencil.lineTo(20.6, 9.8);
                pencil.lineTo(23.2, 12.4);
                pencil.lineTo(15.4, 20.2);
                pencil.closePath();
                fillDraw(g, pencil, ink == INK ? new Color(0xFFB300) : PAPER, ink == INK ? ink : new Color(0x0D47A1));
            }
            case EXPORT -> {
                page(g, ink);
                g.setColor(BLUE);
                g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(11, 15, 21, 15));
                Path2D head = new Path2D.Double();
                head.moveTo(17.5, 11.5);
                head.lineTo(21, 15);
                head.lineTo(17.5, 18.5);
                g.draw(head);
            }
            case PRINT -> {
                fillDraw(g, new Rectangle2D.Double(6.5, 2.5, 11, 6), PAPER, ink);
                fillDraw(g, new RoundRectangle2D.Double(2.5, 8.5, 19, 9, 3, 3), new Color(0xB0BEC5), ink);
                fillDraw(g, new Rectangle2D.Double(6.5, 14, 11, 7.5), PAPER, ink);
                g.setColor(ink);
                g.draw(new Line2D.Double(8.5, 17, 15.5, 17));
                g.draw(new Line2D.Double(8.5, 19.3, 13.5, 19.3));
                g.setColor(GREEN);
                g.fill(new Ellipse2D.Double(17.5, 10.5, 2, 2));
            }
            case ZOOM_OUT, ZOOM_IN -> {
                fillDraw(g, new Ellipse2D.Double(3, 3, 13, 13), PAPER, ink);
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(14.5, 14.5, 21, 21));
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(6.5, 9.5, 12.5, 9.5));
                if (k == Kind.ZOOM_IN) g.draw(new Line2D.Double(9.5, 6.5, 9.5, 12.5));
            }
            case FIT -> {
                fillDraw(g, new Rectangle2D.Double(7, 6, 10, 12), PAPER, ink);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for (int[] c : new int[][] {{2, 2, 1, 1}, {22, 2, -1, 1}, {2, 22, 1, -1}, {22, 22, -1, -1}}) {
                    g.draw(new Line2D.Double(c[0], c[1], c[0] + 4 * c[2], c[1]));
                    g.draw(new Line2D.Double(c[0], c[1], c[0], c[1] + 4 * c[3]));
                }
            }
            default -> extra(g, k, ink);
            case PDF, DXF, CNC, PNG, CSV -> {
                page(g, ink);
                Color badge = switch (k) {
                    case PDF -> RED;
                    case DXF -> BLUE;
                    case CNC -> new Color(0x8E24AA);
                    case PNG -> new Color(0x00897B);
                    default -> GREEN;
                };
                g.setColor(badge);
                g.fill(new RoundRectangle2D.Double(1, 12, 17, 9, 3, 3));
                g.setColor(Color.WHITE);
                g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 7));
                String t = k.name();
                int w = g.getFontMetrics().stringWidth(t);
                g.drawString(t, 9.5f - w / 2f, 19.2f);
            }
        }
    }

    private static void extra(Graphics2D g, Kind k, Color ink) {
        switch (k) {
            case UNDO, REDO -> {
                if (k == Kind.REDO) {
                    g.translate(24, 0);
                    g.scale(-1, 1);
                }
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(ink == INK ? BLUE : ink);
                Path2D a = new Path2D.Double();
                a.moveTo(5, 10);
                a.lineTo(14, 10);
                a.curveTo(22, 10, 22, 20, 14, 20);
                a.lineTo(9, 20);
                g.draw(a);
                Path2D head = new Path2D.Double();
                head.moveTo(9, 5.5);
                head.lineTo(4.5, 10);
                head.lineTo(9, 14.5);
                g.draw(head);
            }
            case POINTER -> {
                Path2D p = new Path2D.Double();
                p.moveTo(6, 3);
                p.lineTo(6, 19);
                p.lineTo(10, 15.5);
                p.lineTo(13, 21.5);
                p.lineTo(15.5, 20.3);
                p.lineTo(12.6, 14.3);
                p.lineTo(18, 14);
                p.closePath();
                fillDraw(g, p, PAPER, ink);
            }
            case ADD_POINT, REMOVE_POINT -> {
                g.setColor(ink == INK ? BLUE : ink);
                g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D l = new Path2D.Double();
                l.moveTo(2, 20);
                l.lineTo(8, 8);
                l.lineTo(16, 8);
                g.draw(l);
                node(g, 2, 20, ink);
                node(g, 16, 8, ink);
                node(g, 8, 8, ink);
                g.setColor(k == Kind.ADD_POINT ? GREEN : RED);
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(14, 18, 22, 18));
                if (k == Kind.ADD_POINT) g.draw(new Line2D.Double(18, 14, 18, 22));
            }
            case STRAIGHT -> {
                g.setColor(ink == INK ? BLUE : ink);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(4, 18, 20, 6));
                node(g, 4, 18, ink);
                node(g, 20, 6, ink);
            }
            case CURVE -> {
                g.setColor(ink == INK ? BLUE : ink);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D c = new Path2D.Double();
                c.moveTo(3, 19);
                c.quadTo(12, -1, 21, 19);
                g.draw(c);
                node(g, 3, 19, ink);
                node(g, 21, 19, ink);
                g.setColor(PAPER);
                g.fill(new Ellipse2D.Double(9.5, 6.5, 5, 5));
                g.setColor(ink == INK ? BLUE : ink);
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Double(9.5, 6.5, 5, 5));
            }
            case RESET_RECT -> {
                fillDraw(g, new Rectangle2D.Double(5, 3, 12, 19), LEAF, ink);
                g.setColor(GREEN);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new java.awt.geom.Arc2D.Double(13, 11, 9, 9, 90, 270, java.awt.geom.Arc2D.OPEN));
                Path2D h = new Path2D.Double();
                h.moveTo(17.5, 8.5);
                h.lineTo(17.5, 11);
                h.lineTo(20, 11);
                g.draw(h);
            }
            case PANEL, PANEL_ARCH, GLASS, GLASS_ARCH, GLASS_CIRCLE, GROOVE_LINE, GROOVE_RECT, GROOVE_CIRCLE -> {
                fillDraw(g, new Rectangle2D.Double(4, 2, 16, 20), LEAF, ink);
                boolean glass = k == Kind.GLASS || k == Kind.GLASS_ARCH || k == Kind.GLASS_CIRCLE;
                java.awt.Shape sh = switch (k) {
                    case PANEL, GLASS, GROOVE_RECT -> new RoundRectangle2D.Double(7, 5, 10, 14, k == Kind.PANEL ? 3 : 0, k == Kind.PANEL ? 3 : 0);
                    case PANEL_ARCH, GLASS_ARCH -> archShape(7, 5, 10, 14, 5);
                    case GLASS_CIRCLE, GROOVE_CIRCLE -> new Ellipse2D.Double(7, 7, 10, 10);
                    default -> new Line2D.Double(7, 12, 17, 12);
                };
                if (k == Kind.GROOVE_LINE || k == Kind.GROOVE_RECT || k == Kind.GROOVE_CIRCLE) {
                    g.setColor(GROOVE_C);
                    g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(sh);
                } else {
                    fillDraw(g, sh, glass ? GLASS_C : PANEL_C, ink);
                    if (glass) {
                        g.setColor(PAPER);
                        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(new Line2D.Double(9.5, 14, 13, 10.5));
                        g.draw(new Line2D.Double(11.5, 15.5, 14.5, 12.5));
                    }
                }
            }
            case STRIP_H, STRIP_V, PROFILE, PROFILE_LINE, INSERT, INSERT_CIRCLE, POLY, HANDLE_EL -> {
                fillDraw(g, new Rectangle2D.Double(4, 2, 16, 20), LEAF, ink);
                switch (k) {
                    case STRIP_H -> fillDraw(g, new Rectangle2D.Double(6, 10, 12, 3.5), WOOD, ink);
                    case STRIP_V -> fillDraw(g, new Rectangle2D.Double(10.25, 4.5, 3.5, 15), WOOD, ink);
                    case PROFILE -> {
                        java.awt.geom.Area a = new java.awt.geom.Area(new Rectangle2D.Double(6.5, 4.5, 11, 15));
                        a.subtract(new java.awt.geom.Area(new Rectangle2D.Double(9, 7, 6, 10)));
                        fillDraw(g, a, WOOD.darker(), ink);
                    }
                    case PROFILE_LINE -> fillDraw(g, new Rectangle2D.Double(6, 6, 2.5, 12), WOOD.darker(), ink);
                    case INSERT -> fillDraw(g, new Rectangle2D.Double(7, 5, 10, 14), new Color(0xCFC6B4), ink);
                    case INSERT_CIRCLE -> fillDraw(g, new Ellipse2D.Double(7, 7, 10, 10), new Color(0xCFC6B4), ink);
                    case POLY -> {
                        double[][] pts = {{7, 18}, {8, 7}, {13, 4.5}, {17, 10}, {16, 18.5}};
                        java.awt.geom.Path2D.Double pp = new java.awt.geom.Path2D.Double();
                        pp.moveTo(pts[0][0], pts[0][1]);
                        for (int i = 1; i < pts.length; i++) pp.lineTo(pts[i][0], pts[i][1]);
                        pp.closePath();
                        fillDraw(g, pp, PANEL_C, ink);
                        g.setColor(BLUE);
                        for (double[] q : pts) g.fill(new Rectangle2D.Double(q[0] - 1.3, q[1] - 1.3, 2.6, 2.6));
                    }
                    default -> {
                        fillDraw(g, new RoundRectangle2D.Double(13, 5, 3.5, 14, 2, 2), new Color(0x616161), ink);
                        fillDraw(g, new Rectangle2D.Double(16.5, 7.5, 2, 1.8), new Color(0x9E9E9E), ink);
                        fillDraw(g, new Rectangle2D.Double(16.5, 14.7, 2, 1.8), new Color(0x9E9E9E), ink);
                    }
                }
            }
            case BACKGROUND -> {
                // Paveikslėlis: rėmelis, kalnai ir saulė
                fillDraw(g, new Rectangle2D.Double(2.5, 4, 19, 16), new Color(0xE8, 0xF1, 0xF8), ink);
                java.awt.geom.Path2D.Double hill = new java.awt.geom.Path2D.Double();
                hill.moveTo(3, 19.5);
                hill.lineTo(9, 11);
                hill.lineTo(13, 16);
                hill.lineTo(16, 13);
                hill.lineTo(21, 19.5);
                hill.closePath();
                fillDraw(g, hill, new Color(0x9C, 0xC5, 0x8A), ink);
                fillDraw(g, new java.awt.geom.Ellipse2D.Double(14.5, 6, 4, 4), new Color(0xF4, 0xC4, 0x30), ink);
            }
            case ORNAMENT -> {
                // Garbana – frezuojamas raštas
                g.setColor(new Color(0xA0, 0x28, 0x7A));
                g.setStroke(new java.awt.BasicStroke(1.8f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                java.awt.geom.Path2D.Double c = new java.awt.geom.Path2D.Double();
                c.moveTo(4, 18);
                c.curveTo(4, 8, 14, 4, 17, 9);
                c.curveTo(20, 14, 12, 17, 11, 12);
                c.curveTo(10.5, 9.5, 14, 9, 14.5, 11);
                g.draw(c);
                g.draw(new java.awt.geom.Line2D.Double(4, 18, 20, 18));
            }
            case CATALOG -> {
                // Knyga su durų miniatiūromis
                fillDraw(g, new Rectangle2D.Double(2.5, 3, 19, 18), new Color(0xE3, 0xEC, 0xF5), ink);
                g.draw(new java.awt.geom.Line2D.Double(12, 3, 12, 21));
                fillDraw(g, new Rectangle2D.Double(5, 6, 5, 12), LEAF, ink);
                fillDraw(g, new Rectangle2D.Double(14, 6, 5, 12), LEAF, ink);
                fillDraw(g, new Rectangle2D.Double(6, 7.5, 3, 4), GLASS_C, ink);
                fillDraw(g, new Rectangle2D.Double(15, 7.5, 3, 3), PANEL_C, ink);
                fillDraw(g, new Rectangle2D.Double(15, 12, 3, 4), PANEL_C, ink);
            }
            case VARIANTS -> {
                fillDraw(g, new Rectangle2D.Double(3, 3, 11, 16), LEAF, ink);
                fillDraw(g, new Rectangle2D.Double(5, 6, 7, 5), GLASS_C, ink);
                fillDraw(g, new Rectangle2D.Double(10, 6, 11, 16), LEAF, ink);
                fillDraw(g, new RoundRectangle2D.Double(12.5, 9, 6, 10, 2, 2), PANEL_C, ink);
            }
            case MORE -> {
                fillDraw(g, new Rectangle2D.Double(3, 3, 8, 8), PANEL_C, ink);
                fillDraw(g, new Rectangle2D.Double(13, 3, 8, 8), WOOD, ink);
                fillDraw(g, new Ellipse2D.Double(3, 13, 8, 8), GLASS_C, ink);
                g.setColor(ink);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(17, 13.5, 17, 20.5));
                g.draw(new Line2D.Double(13.5, 17, 20.5, 17));
            }
            case COPY -> {
                fillDraw(g, new RoundRectangle2D.Double(3, 3, 12, 14, 2, 2), PAPER, ink);
                fillDraw(g, new RoundRectangle2D.Double(9, 8, 12, 14, 2, 2), GLASS_C, ink);
            }
            case MIRROR -> {
                g.setColor(ink);
                g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] {2, 2}, 0));
                g.draw(new Line2D.Double(12, 2, 12, 22));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D l = new Path2D.Double();
                l.moveTo(9.5, 6);
                l.lineTo(9.5, 18);
                l.lineTo(2.5, 18);
                l.closePath();
                fillDraw(g, l, PANEL_C, ink);
                Path2D r = new Path2D.Double();
                r.moveTo(14.5, 6);
                r.lineTo(14.5, 18);
                r.lineTo(21.5, 18);
                r.closePath();
                fillDraw(g, r, PAPER, ink);
            }
            case CENTER -> {
                g.setColor(ink);
                g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] {2, 2}, 0));
                g.draw(new Line2D.Double(12, 2, 12, 22));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                fillDraw(g, new Rectangle2D.Double(8, 8, 8, 8), PANEL_C, ink);
                g.setColor(ink == INK ? BLUE : ink);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(1.5, 12, 6, 12));
                g.draw(new Line2D.Double(18, 12, 22.5, 12));
                g.draw(new Line2D.Double(4, 9.5, 6, 12));
                g.draw(new Line2D.Double(4, 14.5, 6, 12));
                g.draw(new Line2D.Double(20, 9.5, 18, 12));
                g.draw(new Line2D.Double(20, 14.5, 18, 12));
            }
            case DELETE, CLEAR -> {
                Path2D can = new Path2D.Double();
                can.moveTo(6, 7);
                can.lineTo(7.2, 21.5);
                can.lineTo(16.8, 21.5);
                can.lineTo(18, 7);
                can.closePath();
                fillDraw(g, can, k == Kind.CLEAR ? new Color(0xFFCDD2) : new Color(0xECEFF1), ink);
                g.draw(new Line2D.Double(4, 7, 20, 7));
                g.draw(new Line2D.Double(9.5, 4, 14.5, 4));
                g.draw(new Line2D.Double(9.5, 4, 9.5, 7));
                g.draw(new Line2D.Double(14.5, 4, 14.5, 7));
                if (k == Kind.CLEAR) {
                    g.setColor(RED);
                    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(new Line2D.Double(9.5, 11, 14.5, 17.5));
                    g.draw(new Line2D.Double(14.5, 11, 9.5, 17.5));
                } else {
                    g.draw(new Line2D.Double(10, 10.5, 10.3, 18.5));
                    g.draw(new Line2D.Double(14, 10.5, 13.7, 18.5));
                }
            }
            case GRID -> {
                g.setColor(ink);
                for (int x = 4; x <= 20; x += 4) {
                    for (int y = 4; y <= 20; y += 4) g.fill(new Ellipse2D.Double(x - 1, y - 1, 2, 2));
                }
            }
            case SYMMETRY -> {
                g.setColor(ink == INK ? BLUE : ink);
                g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] {3, 2}, 0));
                g.draw(new Line2D.Double(12, 1, 12, 23));
                g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(ink);
                Path2D a = new Path2D.Double();
                a.moveTo(10, 21);
                a.lineTo(4, 21);
                a.lineTo(4, 10);
                a.lineTo(10, 4);
                g.draw(a);
                Path2D b = new Path2D.Double();
                b.moveTo(14, 21);
                b.lineTo(20, 21);
                b.lineTo(20, 10);
                b.lineTo(14, 4);
                g.draw(b);
            }
            case HELP -> {
                // Klaustukas apskritime
                g.setColor(ink == INK ? BLUE : ink);
                g.fill(new Ellipse2D.Double(2, 2, 20, 20));
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D q = new Path2D.Double();
                q.moveTo(8.6, 9.2);
                q.curveTo(8.6, 5.6, 15.6, 5.6, 15.6, 9.4);
                q.curveTo(15.6, 12, 12, 12, 12, 14.6);
                g.draw(q);
                g.fill(new Ellipse2D.Double(10.6, 16.4, 2.8, 2.8));
            }
            default -> {
            }
        }
    }

    /** Stačiakampis su lanku viršuje (piktogramos koordinatėmis, y žemyn). */
    private static java.awt.Shape archShape(double x, double y, double w, double h, double rise) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y + h);
        p.lineTo(x, y + rise);
        p.quadTo(x, y, x + w / 2, y);
        p.quadTo(x + w, y, x + w, y + rise);
        p.lineTo(x + w, y + h);
        p.closePath();
        return p;
    }

    /** Kontūro taškas (kvadratėlis). */
    private static void node(Graphics2D g, double x, double y, Color ink) {
        g.setColor(ink == INK ? BLUE : ink);
        g.fill(new Rectangle2D.Double(x - 2, y - 2, 4, 4));
    }

    /** Lapas su užlenktu kampu. */
    private static void page(Graphics2D g, Color ink) {
        Path2D p = new Path2D.Double();
        p.moveTo(5, 2);
        p.lineTo(14, 2);
        p.lineTo(19, 7);
        p.lineTo(19, 22);
        p.lineTo(5, 22);
        p.closePath();
        fillDraw(g, p, PAPER, ink);
        Path2D fold = new Path2D.Double();
        fold.moveTo(14, 2);
        fold.lineTo(14, 7);
        fold.lineTo(19, 7);
        g.draw(fold);
    }

    private static void fillDraw(Graphics2D g, java.awt.Shape s, Color fill, Color ink) {
        g.setColor(fill);
        g.fill(s);
        g.setColor(ink);
        g.draw(s);
    }
}
