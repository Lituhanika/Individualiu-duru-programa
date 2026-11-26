package lt.duru.braizytojas.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Options.Swing;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.Param.Group;
import lt.duru.braizytojas.util.Fmt;

/**
 * Parametrų forma, sudaroma automatiškai iš {@link Param} ir {@link Info} sąrašų. Kiekvienas pakeitimas
 * iš karto įrašomas į specifikaciją ir praneša pagrindiniam langui.
 */
final class ParameterPanel extends JPanel {
    private static final Color ERROR_BG = new Color(0xFDE2E1);
    private static final Color WARN_BG = new Color(0xFFF4CC);
    private static final int LABEL_W = 185;

    private final Runnable onChange;
    private DoorSpec spec;
    private boolean updating;
    private final Map<Param, JSpinner> spinners = new EnumMap<>(Param.class);
    private final Map<Info, JTextField> texts = new EnumMap<>(Info.class);
    private final JComboBox<Construction> construction = new JComboBox<>(Construction.values());
    private final JComboBox<HingeSide> hinge = new JComboBox<>(HingeSide.values());
    private final JComboBox<Swing> swing = new JComboBox<>(Swing.values());
    private final JComboBox<Architraves> architraves = new JComboBox<>(Architraves.values());
    private final JComboBox<HingeType> hingeType = new JComboBox<>(HingeType.values());
    private final JComboBox<HandleType> handleType = new JComboBox<>(HandleType.values());
    private final JComboBox<LockType> lockType = new JComboBox<>(LockType.values());
    private final JComboBox<LeafType> leafType = new JComboBox<>(LeafType.values());
    private final JComboBox<ArchJoint> jointA = new JComboBox<>(ArchJoint.values());
    private final JComboBox<ArchJoint> jointB = new JComboBox<>(ArchJoint.values());
    private final JLabel derived = new JLabel();

    ParameterPanel(DoorSpec spec, Runnable onChange) {
        this.spec = spec;
        this.onChange = onChange;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        JPanel calc = section("Apskaičiuoti matmenys");
        derived.setVerticalAlignment(JLabel.TOP);
        calc.add(derived, full(0));
        add(calc);

        for (Group g : Group.values()) {
            JPanel sec = section(g.label);
            int row = 0;
            if (g == Group.VARCIA) {
                row = combo(sec, row, "Konstrukcija", construction, v -> spec().setConstruction(v));
                row = combo(sec, row, "Varčios kraštas", leafType, v -> spec().setLeafType(v));
                row = combo(sec, row, "Vyrių pusė", hinge, v -> spec().setHingeSide(v));
                row = combo(sec, row, "Varstymas", swing, v -> spec().setSwing(v));
            }
            if (g == Group.APVADAI) {
                row = combo(sec, row, "Apvadai", architraves, v -> spec().setArchitraves(v));
                row = combo(sec, row, "Sujungimas (varčios pusė)", jointA, v -> spec().setJointA(v));
                row = combo(sec, row, "Sujungimas (kita pusė)", jointB, v -> spec().setJointB(v));
            }
            if (g == Group.FURNITURA) {
                row = combo(sec, row, "Vyrių tipas", hingeType, v -> spec().setHingeType(v));
                row = combo(sec, row, "Rankena", handleType, v -> spec().setHandleType(v));
                row = combo(sec, row, "Spyna", lockType, v -> spec().setLockType(v));
            }
            for (Param p : Param.values()) {
                if (p.group == g) row = spinner(sec, row, p);
            }
            add(sec);
        }

        JPanel info = section("Spaudas");
        int row = 0;
        for (Info i : Info.values()) row = text(info, row, i);
        add(info);
        load(spec);
    }

    private DoorSpec spec() {
        return spec;
    }

    /** Užpildo formą iš specifikacijos (atidarius ar sukūrus projektą). */
    void load(DoorSpec s) {
        spec = s;
        updating = true;
        try {
            spinners.forEach((p, sp) -> sp.setValue(s.get(p)));
            texts.forEach((i, t) -> t.setText(s.info(i)));
            construction.setSelectedItem(s.construction());
            hinge.setSelectedItem(s.hingeSide());
            swing.setSelectedItem(s.swing());
            architraves.setSelectedItem(s.architraves());
            hingeType.setSelectedItem(s.hingeType());
            handleType.setSelectedItem(s.handleType());
            lockType.setSelectedItem(s.lockType());
            leafType.setSelectedItem(s.leafType());
            jointA.setSelectedItem(s.jointA());
            jointB.setSelectedItem(s.jointB());
        } finally {
            updating = false;
        }
        refreshDerived();
    }

    void refreshDerived() {
        DoorGeometry g = DoorGeometry.of(spec);
        derived.setText("<html>Stakta (išorinė): <b>" + Fmt.mm(g.frameW()) + " × " + Fmt.mm(g.frameH()) + "</b> mm<br>"
                + "Varčia: <b>" + Fmt.mm(g.leafW()) + " × " + Fmt.mm(g.leafH()) + " × " + Fmt.mm(g.leafT()) + "</b> mm<br>"
                + "Laisvas praėjimas: <b>" + Fmt.mm(g.clearWidth()) + "</b> mm<br>"
                + "Varčia ant išlaidos užeina: <b>" + Fmt.mm(g.stopOverlap()) + "</b> mm<br>"
                + "Varčios masė: <b>~" + Fmt.mm(Math.round(g.leafMassKg())) + "</b> kg, vyrių apkrova <b>"
                + Fmt.mm(g.hingeCapacityKg()) + "</b> kg</html>");
    }

    /** Paryškina laukus su klaidomis ir įspėjimais. */
    void highlight(Set<Param> errors, Set<Param> warnings) {
        spinners.forEach((p, sp) -> {
            JComponent field = ((JSpinner.DefaultEditor) sp.getEditor()).getTextField();
            Color bg = errors.contains(p) ? ERROR_BG : warnings.contains(p) ? WARN_BG : UIManager.getColor("TextField.background");
            field.setBackground(bg);
        });
    }

    void focus(Param p) {
        JSpinner sp = spinners.get(p);
        if (sp == null) return;
        sp.scrollRectToVisible(sp.getBounds());
        ((JSpinner.DefaultEditor) sp.getEditor()).getTextField().requestFocusInWindow();
    }

    private void changed() {
        if (updating) return;
        refreshDerived();
        onChange.run();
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
        c.fill = x == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        c.weightx = x == 0 ? 1 : 0;
        return c;
    }

    private static GridBagConstraints full(int y) {
        GridBagConstraints c = at(0, y);
        c.gridwidth = 3;
        c.fill = GridBagConstraints.HORIZONTAL;
        return c;
    }

    /** Vienodo pločio etiketė, kad visų grupių laukai būtų viename stulpelyje. */
    private static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setPreferredSize(new Dimension(LABEL_W, l.getPreferredSize().height));
        l.setToolTipText(text);
        return l;
    }

    private int spinner(JPanel sec, int row, Param p) {
        JSpinner sp = new JSpinner(new SpinnerNumberModel(p.defaultValue, p.min, p.max, p.step));
        sp.setEditor(new JSpinner.NumberEditor(sp, p.step < 1 ? "0.0" : "0"));
        sp.setPreferredSize(new Dimension(80, sp.getPreferredSize().height));
        sp.setToolTipText(p.label + " (" + Fmt.mm(p.min) + "–" + Fmt.mm(p.max) + " " + p.unit() + ")");
        sp.addChangeListener(e -> {
            if (updating) return;
            spec.set(p, ((Number) sp.getValue()).doubleValue());
            changed();
        });
        spinners.put(p, sp);
        sec.add(label(p.label), at(0, row));
        sec.add(sp, at(1, row));
        sec.add(new JLabel(p.unit()), at(2, row));
        return row + 1;
    }

    private <E> int combo(JPanel sec, int row, String label, JComboBox<E> box, Consumer<E> set) {
        box.addActionListener(e -> {
            if (updating) return;
            @SuppressWarnings("unchecked")
            E v = (E) box.getSelectedItem();
            set.accept(v);
            changed();
        });
        sec.add(label(label), at(0, row));
        GridBagConstraints c = at(1, row);
        c.gridwidth = 2;
        sec.add(box, c);
        return row + 1;
    }

    private int text(JPanel sec, int row, Info i) {
        JTextField f = new JTextField(14);
        f.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                if (updating) return;
                spec.setInfo(i, f.getText());
                changed();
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
        texts.put(i, f);
        sec.add(label(i.label), at(0, row));
        GridBagConstraints c = at(1, row);
        c.gridwidth = 2;
        sec.add(f, c);
        return row + 1;
    }
}
