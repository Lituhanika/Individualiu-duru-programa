package lt.duru.braizytojas.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.List;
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
    /** Pavadinimo plotis: pavadinimas virš lauko per visą skilties plotį, ilgas – laužomas. */
    private static final int LABEL_W = 330;

    private final Runnable onChange;
    private DoorSpec spec;
    private boolean updating;
    private final Map<Param, JSpinner> spinners = new EnumMap<>(Param.class);
    private final Map<Info, javax.swing.JTextArea> texts = new EnumMap<>(Info.class);
    /** Laukų, kurie rodomi pagal slenksčio tipą, komponentai (etiketė, laukas, vienetai). */
    private final Map<Param, List<Component>> rows = new EnumMap<>(Param.class);
    /** Šiame lange nerodomi laukai – jų reikšmės lieka ir naudojamos skaičiavimuose. */
    private static final Set<Param> HIDDEN = Set.of(Param.STOP_W, Param.JAMB_LIP_W, Param.JAMB_LIP_T,
            Param.GAP_SIDE, Param.GAP_TOP, Param.SEAL_GAP,
            Param.LIP_T, Param.PANEL_COUNT, Param.GLASS_REBATE, Param.BEAD_W, Param.BEAD_H);
    /** Filingo storiai, iš kurių renkamasi (įprasti plokščių storiai), mm. */
    static final double[] PANEL_THICKNESSES = {6, 8, 10, 12, 16, 18, 19, 22, 25};
    private final JComboBox<String> panelT = new JComboBox<>();
    /** Laukai po „Slenksčio“ pasirinkimu: rodomi pagal slenksčio tipą. */
    private static final List<Param> THRESHOLD_ROWS = List.of(Param.GAP_FLOOR, Param.THRESHOLD_H, Param.THRESHOLD_GAP);
    private final JComboBox<Construction> construction = new JComboBox<>(Construction.values());
    private final JComboBox<HingeSide> hinge = new JComboBox<>(HingeSide.values());
    private final JComboBox<Architraves> architraves = new JComboBox<>(Architraves.values());
    private final JComboBox<HingeType> hingeType = new JComboBox<>(HingeType.values());
    private final JComboBox<HandleType> handleType = new JComboBox<>(HandleType.values());
    private final JComboBox<LockType> lockType = new JComboBox<>(LockType.values());
    private final JComboBox<LeafType> leafType = new JComboBox<>(LeafType.values());
    private final JComboBox<lt.duru.braizytojas.model.Options.Threshold> threshold = new JComboBox<>(lt.duru.braizytojas.model.Options.Threshold.values());
    private final JComboBox<ArchJoint> jointA = new JComboBox<>(ArchJoint.values());
    private final JComboBox<ArchJoint> jointB = new JComboBox<>(ArchJoint.values());
    private final JLabel derived = new JLabel();
    private final javax.swing.JCheckBox hingeCustom = new javax.swing.JCheckBox("Kiekvienas vyris atskirai");
    private final JTextField hingeField = new JTextField(14);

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
            if (g == Group.TARPAI) continue; // tarpo iki grindų laukas perkeltas į „Staktos“ skiltį
            JPanel sec = section(g.label);
            int row = 0;
            if (g == Group.VARCIA) {
                row = combo(sec, row, "Konstrukcija", construction, v -> spec().setConstruction(v));
                row = combo(sec, row, "Varčios kraštas", leafType, v -> {
                    spec().changeLeafType(v);
                });
                row = combo(sec, row, "Vyrių pusė", hinge, v -> spec().setHingeSide(v));
            }
            if (g == Group.STAKTA) {
                row = combo(sec, row, "Slenkstis", threshold, v -> {
                    spec().setThreshold(v);
                    showThresholdRows();
                });
                // Po slenksčio – tik jam tinkantys laukai (žr. showThresholdRows)
                for (Param p : THRESHOLD_ROWS) row = trackedSpinner(sec, row, p);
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
                if (p.group != g || p.fixed() || HIDDEN.contains(p) || THRESHOLD_ROWS.contains(p)) continue;
                row = p == Param.PANEL_T ? panelThickness(sec, row) : trackedSpinner(sec, row, p);
            }
            if (g == Group.FURNITURA) row = hingeRows(sec, row);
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
            spinners.forEach((p, sp) -> sp.setValue(p == Param.PROFILE ? s.shownFrameWidth() : s.get(p)));
            texts.forEach((i, t) -> t.setText(s.info(i)));
            construction.setSelectedItem(s.construction());
            hinge.setSelectedItem(s.hingeSide());
            architraves.setSelectedItem(s.architraves());
            hingeType.setSelectedItem(s.hingeType());
            handleType.setSelectedItem(s.handleType());
            lockType.setSelectedItem(s.lockType());
            leafType.setSelectedItem(s.leafType());
            threshold.setSelectedItem(s.threshold());
            jointA.setSelectedItem(s.jointA());
            jointB.setSelectedItem(s.jointB());
            loadHinges(s);
            loadPanelThickness(s);
        } finally {
            updating = false;
        }
        showThresholdRows();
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
        Color bg = errors.contains(Param.PANEL_T) ? ERROR_BG : warnings.contains(Param.PANEL_T) ? WARN_BG : null;
        panelT.setBackground(bg != null ? bg : UIManager.getColor("ComboBox.background"));
    }

    void focus(Param p) {
        if (p == Param.PANEL_T) {
            panelT.scrollRectToVisible(panelT.getBounds());
            panelT.requestFocusInWindow();
            return;
        }
        JSpinner sp = spinners.get(p);
        if (sp == null) return;
        sp.scrollRectToVisible(sp.getBounds());
        ((JSpinner.DefaultEditor) sp.getEditor()).getTextField().requestFocusInWindow();
    }

    private void changed() {
        if (updating) return;
        // Staktos plotis priklauso ir nuo varčios krašto bei išlaidos pločio – atnaujinamas
        updating = true;
        try {
            spinners.get(Param.PROFILE).setValue(spec.shownFrameWidth());
        } finally {
            updating = false;
        }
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

    /**
     * Įvedimas kaip „Spaudo“ skiltyje: pavadinimas atskiroje eilutėje, po juo laukas per visą plotį,
     * matavimo vienetas ({@code unit}, jei yra) – dešinėje. Grąžina kitą laisvą eilutę.
     */
    private static int stacked(JPanel sec, int row, JLabel l, JComponent field, String unit) {
        GridBagConstraints lc = full(row);
        lc.insets = new Insets(row == 0 ? 2 : 6, 2, 0, 2);
        sec.add(l, lc);
        GridBagConstraints c = full(row + 1);
        c.weightx = 1;
        c.insets = new Insets(1, 2, 2, 2);
        if (unit != null) {
            c.gridwidth = 2;
            sec.add(field, c);
            GridBagConstraints u = at(2, row + 1);
            u.insets = new Insets(1, 4, 2, 2);
            sec.add(new JLabel(unit), u);
        } else {
            sec.add(field, c);
        }
        return row + 2;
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
        l.setToolTipText(text);
        if (l.getPreferredSize().width > LABEL_W) {
            // Netelpantis užrašas laužomas į kelias eilutes (kaip Excel „Laužyti tekstą“)
            java.awt.FontMetrics fm = l.getFontMetrics(l.getFont());
            List<String> lines = new java.util.ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                String next = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && fm.stringWidth(next) > LABEL_W - 6) {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(next);
                }
            }
            lines.add(line.toString());
            StringBuilder html = new StringBuilder("<html>");
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) html.append("<br>");
                html.append(lines.get(i).replace("&", "&amp;").replace("<", "&lt;"));
            }
            l.setText(html.append("</html>").toString());
            l.setPreferredSize(new Dimension(LABEL_W, lines.size() * fm.getHeight() + 4));
        } else {
            l.setPreferredSize(new Dimension(LABEL_W, l.getPreferredSize().height));
        }
        l.setMinimumSize(l.getPreferredSize());
        return l;
    }

    /** Filingo storis – pasirenkamas iš sąrašo, ne įvedamas. */
    private int panelThickness(JPanel sec, int row) {
        panelT.setToolTipText(Param.PANEL_T.label);
        panelT.addActionListener(e -> {
            if (updating || panelT.getSelectedItem() == null) return;
            spec.set(Param.PANEL_T, Double.parseDouble(panelT.getSelectedItem().toString().replace(',', '.')));
            changed();
        });
        return stacked(sec, row, label(Param.PANEL_T.label), panelT, Param.PANEL_T.unit());
    }

    /** Užpildo storių sąrašą; jei projekte storis ne iš sąrašo, jis įtraukiamas, kad nepasikeistų. */
    private void loadPanelThickness(DoorSpec s) {
        double cur = s.get(Param.PANEL_T);
        java.util.TreeSet<Double> values = new java.util.TreeSet<>();
        for (double v : PANEL_THICKNESSES) values.add(v);
        values.add(cur);
        panelT.removeAllItems();
        for (double v : values) panelT.addItem(Fmt.mm(v));
        panelT.setSelectedItem(Fmt.mm(cur));
    }

    /** Kaip {@link #spinner}, bet įsimena lauko komponentus, kad juos būtų galima slėpti. */
    private int trackedSpinner(JPanel sec, int row, Param p) {
        int from = sec.getComponentCount();
        int next = spinner(sec, row, p);
        rows.put(p, List.of(sec.getComponents()).subList(from, sec.getComponentCount()));
        return next;
    }

    /**
     * Medinis slenkstis – rodomas jo aukštis ir tarpas iki jo; be slenksčio ar su nuleidžiamu –
     * tarpas iki grindų. Paslėptų laukų reikšmės nekeičiamos.
     */
    private void showThresholdRows() {
        boolean wood = spec.threshold() == lt.duru.braizytojas.model.Options.Threshold.WOOD;
        setRowVisible(Param.GAP_FLOOR, !wood);
        setRowVisible(Param.THRESHOLD_H, wood);
        setRowVisible(Param.THRESHOLD_GAP, wood);
        revalidate();
        repaint();
    }

    private void setRowVisible(Param p, boolean visible) {
        for (Component c : rows.getOrDefault(p, List.of())) c.setVisible(visible);
    }

    private int spinner(JPanel sec, int row, Param p) {
        // Staktos plotis rodomas kaip mazge B (lygiai varčiai – su išlaida), ne vidinis profilis
        boolean frame = p == Param.PROFILE;
        JSpinner sp = new JSpinner(new SpinnerNumberModel(p.defaultValue, p.min, frame ? p.max + 40 : p.max, p.step));
        sp.setEditor(new JSpinner.NumberEditor(sp, p.step < 1 ? "0.0" : "0"));
        sp.setPreferredSize(new Dimension(80, sp.getPreferredSize().height));
        sp.setMinimumSize(sp.getPreferredSize());
        sp.setToolTipText(p.label + " (" + Fmt.mm(p.min) + "–" + Fmt.mm(p.max) + " " + p.unit() + ")");
        sp.addChangeListener(e -> {
            if (updating) return;
            double v = ((Number) sp.getValue()).doubleValue();
            if (frame) {
                spec.setShownFrameWidth(v);
            } else if (p == Param.STOP_W) {
                // Keičiant išlaidą staktos plotis lieka – keičiasi tik išfrezavimas
                double w = spec.shownFrameWidth();
                spec.set(p, v);
                spec.setShownFrameWidth(w);
            } else {
                spec.set(p, v);
            }
            if (p == Param.HINGE_COUNT) {
                updating = true;
                try {
                    loadHinges(spec);
                } finally {
                    updating = false;
                }
            }
            changed();
        });
        spinners.put(p, sp);
        return stacked(sec, row, label(frame ? "Staktos plotis (kaip mazge B)" : p.label), sp, p.unit());
    }

    /** Atskiros vyrių padėtys: žymimasis langelis ir aukščių sąrašas (vyrio apačia nuo varčios apačios). */
    private int hingeRows(JPanel sec, int row) {
        GridBagConstraints c = at(0, row);
        c.gridwidth = 3;
        sec.add(hingeCustom, c);
        hingeCustom.setToolTipText("Įjungus kiekvieno vyrio aukštis nurodomas atskirai (galima ir tempti braižymo lange)");
        hingeCustom.addActionListener(e -> {
            if (updating) return;
            if (hingeCustom.isSelected()) {
                // Pradžiai – dabartinės (tolygios) padėtys
                DoorGeometry g = DoorGeometry.of(spec);
                List<Double> h = new java.util.ArrayList<>();
                for (double ctr : g.hingeCenters()) h.add((double) Math.round(ctr - g.hingeLen() / 2 - g.leafBottom()));
                spec.setHingeHeights(h);
            } else {
                spec.setHingeHeights(List.of());
            }
            loadHinges(spec);
            changed();
        });
        JLabel l = label("Vyrių apačios nuo varčios apačios");
        l.setToolTipText("Pvz. „250; 1000; 1750“ – po vieną reikšmę kiekvienam vyriui, mm");
        int next = stacked(sec, row + 1, l, hingeField, "mm");
        hingeField.setToolTipText(l.getToolTipText());
        hingeField.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                if (updating || !hingeCustom.isSelected()) return;
                List<Double> h = parseHeights(hingeField.getText());
                hingeField.setBackground(h == null ? ERROR_BG : UIManager.getColor("TextField.background"));
                if (h == null) return;
                spec.setHingeHeights(h);
                updating = true;
                try {
                    spinners.get(Param.HINGE_COUNT).setValue(spec.get(Param.HINGE_COUNT));
                } finally {
                    updating = false;
                }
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
        return next;
    }

    /** „250; 1000; 1750“ → sąrašas; netinkamas tekstas ar mažiau nei 2 vyriai – {@code null}. */
    static List<Double> parseHeights(String text) {
        List<Double> out = new java.util.ArrayList<>();
        for (String part : text.split("[;\\s]+")) {
            if (part.isBlank()) continue;
            try {
                out.add(Double.parseDouble(part.trim().replace(',', '.')));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return out.size() >= 2 && out.size() <= Param.HINGE_COUNT.max ? out : null;
    }

    /** Vartotojas šiuo metu rašo vyrių aukščius. */
    boolean editingHinges() {
        return hingeField.isFocusOwner();
    }

    /** Atnaujina vyrių laukus pagal duris (pvz., automatiškai pridėjus vyrį). */
    void syncHinges() {
        updating = true;
        try {
            spinners.get(Param.HINGE_COUNT).setValue(spec.get(Param.HINGE_COUNT));
            loadHinges(spec);
        } finally {
            updating = false;
        }
    }

    private void loadHinges(DoorSpec s) {
        boolean custom = !s.hingeHeights().isEmpty();
        hingeCustom.setSelected(custom);
        hingeField.setEnabled(custom);
        hingeField.setBackground(UIManager.getColor("TextField.background"));
        if (custom) {
            String t = String.join("; ", s.hingeHeights().stream().map(Fmt::mm).toList());
            if (!s.hingeHeights().equals(parseHeights(hingeField.getText()))) hingeField.setText(t);
        } else {
            hingeField.setText("");
        }
        // Tolygaus išdėstymo atstumai netaikomi, kai kiekvienas vyris nurodytas atskirai
        spinners.get(Param.HINGE_TOP).setEnabled(!custom);
        spinners.get(Param.HINGE_BOTTOM).setEnabled(!custom);
    }

    private <E> int combo(JPanel sec, int row, String label, JComboBox<E> box, Consumer<E> set) {
        box.addActionListener(e -> {
            if (updating) return;
            @SuppressWarnings("unchecked")
            E v = (E) box.getSelectedItem();
            set.accept(v);
            changed();
        });
        return stacked(sec, row, label(label), box, null);
    }

    /**
     * Spaudo laukas: užrašas virš lauko, laukas per visą skilties plotį. Ilgas tekstas laužomas į kelias
     * eilutes (kaip Excel „Laužyti tekstą“), laukas aukštėja rašant. Enter – pereiti į kitą lauką.
     */
    private int text(JPanel sec, int row, Info i) {
        javax.swing.JTextArea f = new javax.swing.JTextArea(1, 10) {
            /** Formą slinkti tik tada, kai laukas aktyvus (rašant), o ne užpildant formą iš projekto. */
            @Override
            public void scrollRectToVisible(java.awt.Rectangle r) {
                if (isFocusOwner()) super.scrollRectToVisible(r);
            }
        };
        f.setLineWrap(true);
        f.setWrapStyleWord(true);
        f.setFont(UIManager.getFont("TextField.font"));
        f.setBorder(BorderFactory.createCompoundBorder(UIManager.getBorder("TextField.border"),
                BorderFactory.createEmptyBorder(1, 2, 1, 2)));
        f.setToolTipText(i.label);
        // Spaudo reikšmės – vienos eilutės tekstas: Enter ir Tab pereina į kitą lauką
        f.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "kitas");
        f.getActionMap().put("kitas", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                f.transferFocus();
            }
        });
        f.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        f.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        f.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                // Laukas aukštėja kartu su tekstu
                javax.swing.SwingUtilities.invokeLater(() -> {
                    sec.revalidate();
                    sec.repaint();
                });
                if (updating) return;
                spec.setInfo(i, f.getText().replace('\n', ' '));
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
        JLabel l = new JLabel(i.label);
        GridBagConstraints lc = full(row);
        lc.insets = new Insets(row == 0 ? 2 : 6, 2, 0, 2);
        sec.add(l, lc);
        GridBagConstraints c = full(row + 1);
        c.weightx = 1;
        c.insets = new Insets(1, 2, 2, 2);
        sec.add(f, c);
        return row + 2;
    }
}
