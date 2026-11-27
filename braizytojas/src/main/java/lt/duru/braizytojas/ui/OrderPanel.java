package lt.duru.braizytojas.ui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Order.Rate;
import lt.duru.braizytojas.util.Fmt;

/** Užsakymo skiltis: numeris, terminas, pozicijų sąrašas (VD1, VD2, …) ir medžiagų sąnaudų normos. */
final class OrderPanel extends JPanel {
    private final Runnable onChange;
    private final IntConsumer onSelect;
    private Order order;
    private boolean updating;

    private final JTextField number = new JTextField(8);
    private final JTextField deadline = new JTextField(10);
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> list = new JList<>(listModel);
    private final JTextField mark = new JTextField(6);
    private final JSpinner qty = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTextField impregnant = new JTextField(14);
    private final JTextField primer = new JTextField(14);
    private final Map<Rate, JSpinner> rates = new EnumMap<>(Rate.class);

    /**
     * @param onChange užsakymo duomenys pakeisti
     * @param onSelect pasirinkta kita pozicija (indeksas)
     */
    OrderPanel(Runnable onChange, IntConsumer onSelect) {
        this.onChange = onChange;
        this.onSelect = onSelect;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 0, 6));

        JPanel head = section("Užsakymas");
        row(head, 0, "Užsakymo Nr.", number);
        row(head, 1, "Terminas", deadline);
        bind(number, v -> order.setNumber(v));
        bind(deadline, v -> order.setDeadline(v));

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setVisibleRowCount(5);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updating && list.getSelectedIndex() >= 0) select(list.getSelectedIndex());
        });
        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setPreferredSize(new Dimension(150, 100));
        listScroll.setMinimumSize(new Dimension(100, 100));
        GridBagConstraints lc = at(0, 2);
        lc.gridwidth = 2;
        lc.fill = GridBagConstraints.BOTH;
        head.add(listScroll, lc);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton add = new JButton("Pridėti");
        JButton copy = new JButton("Kopijuoti");
        JButton remove = new JButton("Šalinti");
        add.setToolTipText("Nauja pozicija su numatytosiomis reikšmėmis");
        copy.setToolTipText("Nauja pozicija – pasirinktos kopija (keičiami tik skirtingi matmenys)");
        remove.setToolTipText("Pašalinti pasirinktą poziciją");
        add.addActionListener(e -> changeStructure(order.add(new DoorSpec())));
        copy.addActionListener(e -> changeStructure(order.duplicate(selected())));
        remove.addActionListener(e -> {
            int i = selected();
            if (order.remove(i)) changeStructure(Math.max(0, i - 1));
        });
        buttons.add(add);
        buttons.add(copy);
        buttons.add(remove);
        GridBagConstraints bc = at(0, 3);
        bc.gridwidth = 2;
        head.add(buttons, bc);

        row(head, 4, "Pozicijos žymuo", mark);
        row(head, 5, "Kiekis, vnt.", qty);
        bind(mark, v -> {
            order.position(selected()).setMark(v);
            refreshLabels();
        });
        qty.addChangeListener(e -> {
            if (updating) return;
            order.position(selected()).setQty(((Number) qty.getValue()).intValue());
            refreshLabels();
            onChange.run();
        });
        add(head);

        JPanel mat = section("Medžiagų sąnaudos (suvestinei)");
        int r = 0;
        for (Rate rate : Rate.values()) {
            JSpinner sp = new JSpinner(new SpinnerNumberModel(rate.defaultValue, 0, 1000, rate.step));
            sp.setEditor(new JSpinner.NumberEditor(sp, rate.step < 0.01 ? "0.000" : rate.step < 1 ? "0.00" : "0"));
            sp.addChangeListener(e -> {
                if (updating) return;
                order.setRate(rate, ((Number) sp.getValue()).doubleValue());
                onChange.run();
            });
            rates.put(rate, sp);
            row(mat, r++, rate.label + (rate.unit.isEmpty() ? "" : ", " + rate.unit), sp);
        }
        row(mat, r++, "Impregnatorius", impregnant);
        row(mat, r, "Gruntas", primer);
        bind(impregnant, v -> order.setImpregnantName(v));
        bind(primer, v -> order.setPrimerName(v));
        add(mat);
    }

    int selected() {
        return Math.max(0, list.getSelectedIndex());
    }

    /** Užpildo skiltį iš užsakymo. */
    void load(Order o, int selected) {
        order = o;
        updating = true;
        try {
            number.setText(o.number());
            deadline.setText(o.deadline());
            impregnant.setText(o.impregnantName());
            primer.setText(o.primerName());
            rates.forEach((rate, sp) -> sp.setValue(o.rate(rate)));
            rebuildList(selected);
        } finally {
            updating = false;
        }
    }

    /** Atnaujina pozicijų aprašus (matmenys, kiekiai), nekeičiant pasirinkimo. */
    void refreshLabels() {
        boolean was = updating;
        updating = true;
        try {
            for (int i = 0; i < order.size(); i++) {
                String l = label(order.position(i));
                if (i < listModel.size() && !l.equals(listModel.get(i))) listModel.set(i, l);
            }
        } finally {
            updating = was;
        }
    }

    private void rebuildList(int selected) {
        listModel.clear();
        for (Position p : order.positions()) listModel.addElement(label(p));
        int s = Math.min(selected, order.size() - 1);
        list.setSelectedIndex(s);
        Position p = order.position(s);
        mark.setText(p.mark());
        qty.setValue(p.qty());
    }

    private void changeStructure(int newSelection) {
        updating = true;
        try {
            rebuildList(newSelection);
        } finally {
            updating = false;
        }
        onSelect.accept(newSelection);
    }

    private void select(int i) {
        updating = true;
        try {
            Position p = order.position(i);
            mark.setText(p.mark());
            qty.setValue(p.qty());
        } finally {
            updating = false;
        }
        onSelect.accept(i);
    }

    private static String label(Position p) {
        DoorGeometry g = DoorGeometry.of(p.spec());
        return p.mark() + "  ·  " + Fmt.mm(g.frameW()) + "×" + Fmt.mm(g.frameH()) + "  ·  " + p.qty() + " vnt.";
    }

    private void bind(JTextField f, Consumer<String> set) {
        f.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                if (updating || order == null) return;
                set.accept(f.getText());
                onChange.run();
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                update();
            }
        });
    }

    private static JPanel section(String title) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(2, 4, 4, 4)));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private static GridBagConstraints at(int x, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.insets = new Insets(2, 2, 2, 2);
        c.anchor = GridBagConstraints.WEST;
        c.weightx = x == 0 ? 1 : 0;
        c.fill = x == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        return c;
    }

    /** Vienodo pločio laukų stulpelis, kuris nesusitraukia siaurinant skiltį. */
    static final int FIELD_W = 150;

    private static void row(JPanel p, int y, String label, java.awt.Component field) {
        JLabel l = new JLabel(label);
        l.setToolTipText(label);
        l.setMinimumSize(new Dimension(40, l.getPreferredSize().height));
        p.add(l, at(0, y));
        Dimension d = new Dimension(FIELD_W, field.getPreferredSize().height);
        field.setPreferredSize(d);
        field.setMinimumSize(d);
        p.add(field, at(1, y));
    }
}
