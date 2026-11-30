package lt.duru.braizytojas.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.PriceItem;
import lt.duru.braizytojas.price.Pricing;
import lt.duru.braizytojas.util.Fmt;
import lt.duru.braizytojas.views.PriceSheets;

/**
 * Skirtukas „Kainodara“: kairėje – projekto kainynas (kainos, darbo normos, antkainis, nuolaida, PVM),
 * viršuje – santrauka (savikaina, kaina, pelnas), dešinėje – komercinio pasiūlymo lapai.
 */
final class PriceTab extends JPanel {
    private final Runnable onChange;
    private Order order;
    private boolean updating;
    private final Map<PriceItem, JSpinner> spinners = new EnumMap<>(PriceItem.class);
    private final JComboBox<String> page = new JComboBox<>();
    private final SheetCanvas canvas = new SheetCanvas();
    private final JLabel summary = new JLabel(" ");
    private final JComboBox<Order.OfferDoors> doors = new JComboBox<>(Order.OfferDoors.values());
    private List<Sheet> offer = List.of();

    /** @param onChange kainynas pakeistas (užsakymas pasikeitė – reikia išsaugoti) */
    PriceTab(Runnable onChange) {
        super(new BorderLayout());
        this.onChange = onChange;

        JPanel editor = new JPanel();
        editor.setLayout(new BoxLayout(editor, BoxLayout.Y_AXIS));
        editor.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JLabel note = new JLabel("<html><body style='width:300px'>Kainos – eurais be PVM. Kainynas saugomas šiame projekte, "
                + "kiekiai imami iš detalių sąrašo ir medžiagų sąnaudų normų (skiltis „Užsakymas“).</body></html>");
        note.setAlignmentX(LEFT_ALIGNMENT);
        note.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));
        editor.add(note);
        for (PriceItem.Group g : PriceItem.Group.values()) {
            JPanel sec = new JPanel(new GridBagLayout());
            sec.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(g.label),
                    BorderFactory.createEmptyBorder(2, 4, 4, 4)));
            sec.setAlignmentX(LEFT_ALIGNMENT);
            int row = 0;
            for (PriceItem it : PriceItem.values()) {
                if (it.group == g) row = spinner(sec, row, it);
            }
            editor.add(sec);
        }
        JButton reset = new JButton("Atstatyti numatytąsias kainas");
        reset.setToolTipText("Visoms kainyno eilutėms grąžinti programos numatytąsias reikšmes");
        reset.setAlignmentX(LEFT_ALIGNMENT);
        reset.addActionListener(e -> {
            if (order == null) return;
            if (javax.swing.JOptionPane.showConfirmDialog(this, "Grąžinti visas numatytąsias kainas šiame projekte?", "Kainynas",
                    javax.swing.JOptionPane.YES_NO_OPTION) != javax.swing.JOptionPane.YES_OPTION) return;
            for (PriceItem it : PriceItem.values()) order.setPrice(it, it.defaultValue);
            load(order);
            onChange.run();
        });
        editor.add(javax.swing.Box.createVerticalStrut(6));
        editor.add(reset);
        JPanel editorWrap = new JPanel(new BorderLayout());
        editorWrap.add(editor, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(editorWrap, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(405, 400));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        summary.setFont(summary.getFont().deriveFont(13f));
        bar.add(summary, BorderLayout.CENTER);
        JPanel pick = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pick.add(new JLabel("Durų eskizas:"));
        doors.setToolTipText("Kur komerciniame pasiūlyme rodyti kiekvienos pozicijos durų eskizą");
        doors.addActionListener(e -> {
            if (updating || order == null) return;
            order.setOfferDoors((Order.OfferDoors) doors.getSelectedItem());
            refresh();
            onChange.run();
        });
        pick.add(doors);
        pick.add(javax.swing.Box.createHorizontalStrut(10));
        pick.add(new JLabel("Lapas:"));
        page.addActionListener(e -> showPage());
        pick.add(page);
        bar.add(pick, BorderLayout.EAST);

        JPanel right = new JPanel(new BorderLayout());
        right.add(bar, BorderLayout.NORTH);
        right.add(canvas, BorderLayout.CENTER);
        add(scroll, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
    }

    private int spinner(JPanel sec, int row, PriceItem it) {
        JSpinner sp = new JSpinner(new SpinnerNumberModel(it.defaultValue, 0, 1_000_000, it.step));
        sp.setEditor(new JSpinner.NumberEditor(sp, it.step < 0.1 ? "0.00" : it.step < 1 ? "0.0#" : "0.##"));
        sp.setPreferredSize(new Dimension(86, sp.getPreferredSize().height));
        sp.setMinimumSize(sp.getPreferredSize());
        sp.setToolTipText(it.label + ", " + it.unit);
        sp.addChangeListener(e -> {
            if (updating || order == null) return;
            order.setPrice(it, ((Number) sp.getValue()).doubleValue());
            refresh();
            onChange.run();
        });
        spinners.put(it, sp);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.insets = new Insets(2, 2, 2, 2);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        JLabel l = new JLabel("<html>" + it.label + "</html>");
        l.setToolTipText(it.label);
        l.setPreferredSize(new Dimension(200, l.getPreferredSize().height * (it.label.length() > 34 ? 2 : 1)));
        sec.add(l, c);
        c.gridx = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        sec.add(sp, c);
        c.gridx = 2;
        JLabel unit = new JLabel(it.unit);
        unit.setPreferredSize(new Dimension(62, unit.getPreferredSize().height));
        sec.add(unit, c);
        return row + 1;
    }

    /** Naujas ar atidarytas projektas. */
    void load(Order o) {
        order = o;
        updating = true;
        try {
            spinners.forEach((it, sp) -> sp.setValue(o.price(it)));
            doors.setSelectedItem(o.offerDoors());
        } finally {
            updating = false;
        }
        refresh();
    }

    /** Perskaičiuoja kainas ir lapus (pakeitus duris, kiekius ar kainyną). */
    void refresh() {
        if (order == null) return;
        Pricing.Result r = Pricing.build(order);
        Color profit = r.profit() >= 0 ? new Color(0x2E7D32) : new Color(0xC62828);
        summary.setText("<html>Savikaina <b>" + Fmt.eur(r.cost()) + "</b> &nbsp;·&nbsp; Kaina be PVM <b>" + Fmt.eur(r.net())
                + "</b> &nbsp;·&nbsp; Su PVM <b>" + Fmt.eur(r.total()) + "</b> &nbsp;·&nbsp; <span style='color:#"
                + String.format("%06X", profit.getRGB() & 0xFFFFFF) + "'>Pelnas <b>" + Fmt.eur(r.profit()) + "</b> ("
                + Fmt.num(r.marginPct()) + " %)</span> &nbsp;·&nbsp; Darbo " + Fmt.num(r.hours()) + " h</html>");
        offer = PriceSheets.offer(order);
        int keep = Math.max(0, page.getSelectedIndex());
        List<String> names = new ArrayList<>();
        for (int i = 0; i < offer.size(); i++) names.add("Komercinis pasiūlymas" + (offer.size() > 1 ? " " + (i + 1) : ""));
        javax.swing.DefaultComboBoxModel<String> m = new javax.swing.DefaultComboBoxModel<>(names.toArray(new String[0]));
        page.setModel(m);
        page.setSelectedIndex(Math.min(keep, names.size() - 1));
        showPage();
    }

    private void showPage() {
        Sheet s = currentSheet();
        if (s != null) canvas.setSheet(s);
    }

    Sheet currentSheet() {
        int i = page.getSelectedIndex();
        if (i < 0) return null;
        return offer.get(Math.min(i, offer.size() - 1));
    }

    SheetCanvas canvas() {
        return canvas;
    }
}
