package lt.duru.braizytojas.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;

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
}
