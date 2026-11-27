package lt.duru.braizytojas.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;

/** Vienodo stiliaus įrankių juostos abiem langams: dideli mygtukai su piktograma ir užrašu po ja. */
final class ToolbarKit {
    static final int ICON = 26;
    static final int HEIGHT = 56;
    static final Color ACCENT = new Color(0x1E88E5);

    private ToolbarKit() {
    }

    /** Juosta be „ištraukimo“, su plokščiais mygtukais ir plona linija apačioje. */
    static JToolBar bar() {
        JToolBar t = new JToolBar();
        t.setFloatable(false);
        t.setRollover(true);
        t.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xD0D4D9)),
                BorderFactory.createEmptyBorder(3, 6, 3, 6)));
        return t;
    }

    /** Didelis mygtukas: piktograma, po ja užrašas (gali būti dviejų eilučių – „\n“). */
    static JButton button(String label, Icons.Kind icon, String tip, Runnable r) {
        JButton b = new JButton(text(label), Icons.of(icon, ICON));
        b.setToolTipText(tip);
        b.addActionListener(e -> r.run());
        style(b);
        return b;
    }

    static JButton button(Action a, String label, Icons.Kind icon) {
        JButton b = new JButton(a);
        b.setText(text(label));
        b.setIcon(Icons.of(icon, ICON));
        style(b);
        return b;
    }

    /** Įrankio perjungiklis (pasirinktas įrankis lieka nuspaustas). */
    static JToggleButton toggle(String label, Icons.Kind icon, String tip) {
        JToggleButton b = new JToggleButton(text(label), Icons.of(icon, ICON));
        b.setToolTipText(tip);
        style(b);
        // Rėmelis – tik pasirinktam įrankiui ir užvedus pelę
        b.setRolloverEnabled(true);
        b.setBorderPainted(false);
        b.getModel().addChangeListener(e -> b.setBorderPainted(b.isSelected() || b.getModel().isRollover()));
        return b;
    }

    /** Mažas mygtukas antrai eilutei: maža piktograma kairėje nuo užrašo. */
    static JButton small(String label, Icons.Kind icon, String tip, Runnable r) {
        JButton b = new JButton(label, Icons.of(icon, 18));
        b.setToolTipText(tip);
        b.setFocusable(false);
        b.setMargin(new Insets(2, 6, 2, 8));
        b.addActionListener(e -> r.run());
        return b;
    }

    static String text(String label) {
        if (!label.contains("\n")) return label;
        return "<html><center>" + label.replace("\n", "<br>") + "</center></html>";
    }

    static void style(AbstractButton b) {
        b.setFocusable(false);
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setIconTextGap(2);
        b.setMargin(new Insets(2, 5, 2, 5));
        Dimension d = new Dimension(Math.max(68, b.getPreferredSize().width), Math.max(HEIGHT, b.getPreferredSize().height));
        b.setPreferredSize(d);
        b.setMaximumSize(d);
    }

    /** Vertikalus skirtukas tarp mygtukų grupių. */
    static Component gap() {
        JPanel p = new JPanel(null);
        p.setOpaque(false);
        Dimension d = new Dimension(17, HEIGHT - 8);
        p.setPreferredSize(d);
        p.setMaximumSize(d);
        JSeparator s = new JSeparator(SwingConstants.VERTICAL);
        s.setBounds(8, 4, 2, HEIGHT - 16);
        p.add(s);
        return p;
    }

    /** Režimo perjungiklis: pasirinktas – mėlynas su balta piktograma, kitas – šviesus. */
    static final class AccentToggle extends JToggleButton {
        private final Icons.Kind kind;

        AccentToggle(String label, Icons.Kind icon) {
            super(text(label));
            kind = icon;
            accent(this);
            addItemListener(e -> updateLook());
            updateLook();
        }

        private void updateLook() {
            setIcon(Icons.of(kind, ICON, isSelected() ? Color.WHITE : null));
            setForeground(isSelected() ? Color.WHITE : new Color(0x263238));
        }

        @Override
        protected void paintComponent(Graphics g) {
            paintAccent(this, g, isSelected());
            super.paintComponent(g);
        }
    }

    private static void accent(AbstractButton b) {
        b.setForeground(Color.WHITE);
        b.setFont(b.getFont().deriveFont(Font.BOLD));
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setRolloverEnabled(true);
        style(b);
        Dimension d = new Dimension(b.getPreferredSize().width + 16, HEIGHT);
        b.setPreferredSize(d);
        b.setMaximumSize(d);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private static void paintAccent(AbstractButton b, Graphics g0, boolean on) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color c;
        if (on) {
            c = b.getModel().isPressed() ? ACCENT.darker() : b.getModel().isRollover() ? new Color(0x42A5F5) : ACCENT;
        } else {
            c = b.getModel().isRollover() ? new Color(0xDCEBFA) : new Color(0xECEFF3);
        }
        g.setColor(c);
        g.fill(new RoundRectangle2D.Double(1, 1, b.getWidth() - 2, b.getHeight() - 2, 10, 10));
        if (!on) {
            g.setColor(new Color(0xC5CCD4));
            g.draw(new RoundRectangle2D.Double(1, 1, b.getWidth() - 3, b.getHeight() - 3, 10, 10));
        }
        g.dispose();
    }
}
