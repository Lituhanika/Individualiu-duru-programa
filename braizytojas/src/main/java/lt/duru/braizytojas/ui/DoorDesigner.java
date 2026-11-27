package lt.duru.braizytojas.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Outline.Seg;
import lt.duru.braizytojas.model.Outline.Vertex;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.util.Fmt;

/**
 * Atskiras didelis durų braižymo langas. Režimas „Durų kontūras“ – laisva angos forma: viršūnės tempiamos,
 * pridedamos ir šalinamos, kraštinės gali būti tiesios arba lenktos (lanko pakilimas tempiamas už vidurio
 * rankenėlės). Stakta, varčia ir apvadai perskaičiuojami lygiagrečiai kontūrui. Režimas „Varčios dizainas“ –
 * filingai, stiklai ir frezuoti grioveliai ant varčios.
 *
 * <p>Koordinatės ekrane ir liniuotėse – angos mm (x nuo angos kairiojo krašto, y nuo grindų); dizaino
 * elementų savybės – varčios mm (nuo apatinio kairiojo varčios kampo).
 */
final class DoorDesigner extends JFrame {
    private enum Mode { CONTOUR, DESIGN }

    private enum CTool {
        MOVE("Tempti\ntaškus", Icons.Kind.POINTER, "Tempti kontūro taškus ir lankų rankenėles"),
        ADD("Pridėti\ntašką", Icons.Kind.ADD_POINT, "Spustelėkite kraštinę – įterpiamas naujas taškas"),
        REMOVE("Šalinti\ntašką", Icons.Kind.REMOVE_POINT, "Spustelėkite tašką – jis pašalinamas");

        final String label;
        final Icons.Kind icon;
        final String tip;

        CTool(String label, Icons.Kind icon, String tip) {
            this.label = label;
            this.icon = icon;
            this.tip = tip;
        }
    }

    /** Dizaino įrankiai: rūšis ir forma; {@code null} – pasirinkimas. */
    private enum Tool {
        SELECT("Pasirinkti", null, null, Icons.Kind.POINTER),
        PANEL("Filingas", Kind.PANEL, Shape.RECT, Icons.Kind.PANEL),
        PANEL_ARCH("Filingas\nsu arka", Kind.PANEL, Shape.ARCH, Icons.Kind.PANEL_ARCH),
        GLASS("Stiklas", Kind.GLASS, Shape.RECT, Icons.Kind.GLASS),
        GLASS_ARCH("Stiklas\nsu arka", Kind.GLASS, Shape.ARCH, Icons.Kind.GLASS_ARCH),
        GLASS_CIRCLE("Stiklas\napvalus", Kind.GLASS, Shape.CIRCLE, Icons.Kind.GLASS_CIRCLE),
        GROOVE_LINE("Griovelis\nlinija", Kind.GROOVE, Shape.LINE, Icons.Kind.GROOVE_LINE),
        GROOVE_RECT("Griovelis\nrėmelis", Kind.GROOVE, Shape.RECT, Icons.Kind.GROOVE_RECT),
        GROOVE_CIRCLE("Griovelis\napskritimas", Kind.GROOVE, Shape.CIRCLE, Icons.Kind.GROOVE_CIRCLE);

        final String label;
        final Kind kind;
        final Shape shape;
        final Icons.Kind icon;

        Tool(String label, Kind kind, Shape shape, Icons.Kind icon) {
            this.label = label;
            this.kind = kind;
            this.shape = shape;
            this.icon = icon;
        }

        /** Pavadinimas vienoje eilutėje (užuominoms). */
        String name1() {
            return label.replace("\n", " ");
        }
    }

    /** Atšaukimo taškas: viskas, ką keičia šis langas. */
    private record State(Outline contour, double w, double h, double rise, List<DesignElement> design, Construction c,
                         List<Double> hinges, double hingeCount) {
        static State of(DoorSpec s) {
            return new State(s.contour(), s.get(Param.OPENING_W), s.get(Param.OPENING_H), s.get(Param.ARCH_RISE),
                    List.copyOf(s.design()), s.construction(), List.copyOf(s.hingeHeights()), s.get(Param.HINGE_COUNT));
        }

        void apply(DoorSpec s) {
            s.setHingeHeights(hinges);
            if (hinges.isEmpty()) s.set(Param.HINGE_COUNT, hingeCount);
            s.setConstruction(c);
            s.setDesign(design);
            s.setContour(null);
            s.set(Param.OPENING_W, w);
            s.set(Param.OPENING_H, h);
            s.set(Param.ARCH_RISE, rise);
            if (contour != null) s.setContour(contour);
        }
    }

    private static final Color BG = new Color(0xE6E8EB);
    private static final Color WALL = new Color(0xD5CFC3);
    private static final Color FLOOR = new Color(0xA9A294);
    private static final Color FRAME = new Color(0xC49A68);
    private static final Color LEAF = new Color(0xF3E4C6);
    private static final Color WOOD_EDGE = new Color(0x5D4027);
    private static final Color PANEL_FILL = new Color(0xE2CDA8);
    private static final Color GLASS_FILL = new Color(0xBFE0F2);
    private static final Color GROOVE = new Color(0xA0287A);
    private static final Color EDIT = new Color(0x1565C0);
    private static final Color SELECT = new Color(0xD32F2F);
    private static final Color ERROR_C = new Color(0xE53935);
    private static final Color WARN_C = new Color(0xFB8C00);
    private static final int RULER = 24;
    private static final double HANDLE = 5;

    private final Runnable onChange;
    private DoorSpec spec;
    private Mode mode = Mode.CONTOUR;
    private CTool ctool = CTool.MOVE;
    private Tool tool = Tool.SELECT;

    /** Tempiamas (dar neįrašytas) kontūras angos koordinatėmis; {@code null} – kaip specifikacijoje. */
    private Outline draft;
    /** Tempiamų vyrių padėtys (vyrio apačia nuo varčios apačios); {@code null} – kaip specifikacijoje. */
    private List<Double> draftHinges;
    private final List<DesignElement> elements = new ArrayList<>();
    private int selected = -1, selVertex = -1, selSeg = -1;
    private final Deque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    private final Canvas canvas = new Canvas();
    private final JCheckBox snap = new JCheckBox("Tinklelis", true);
    private final JCheckBox symmetry = new JCheckBox("Simetrija", true);
    private final JLabel symmetryIcon = new JLabel(Icons.of(Icons.Kind.SYMMETRY, 18));
    private final JSpinner step = new JSpinner(new SpinnerNumberModel(10, 1, 500, 1));
    private final JLabel status = new JLabel(" ");
    private final JLabel issuesLabel = new JLabel(" ");
    /** Patikros pranešimai šoniniame skydelyje; paspaudus – parodoma vieta brėžinyje. */
    private final javax.swing.DefaultListModel<Issue> issueModel = new javax.swing.DefaultListModel<>();
    private final javax.swing.JList<Issue> issueList = new javax.swing.JList<>(issueModel);
    private final JLabel issuesOk = new JLabel("Klaidų nėra – durys tinka gamybai.", new StatusIcon(null), JLabel.LEFT);
    private final JPanel issuesBox = new JPanel(new BorderLayout());
    /** Sąraše pasirinktas pranešimas – jo vieta brėžinyje pažymima ryškiau. */
    private Issue focusedIssue;
    private final CardLayout toolCards = new CardLayout();
    private final JPanel toolPanel = new JPanel(toolCards);
    private final CardLayout propCards = new CardLayout();
    private final JPanel propPanel = new JPanel(propCards);
    private final JPanel banner = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 3));
    private final Map<Tool, JToggleButton> toolButtons = new EnumMap<>(Tool.class);
    private final Map<CTool, JToggleButton> ctoolButtons = new EnumMap<>(CTool.class);
    private final JToggleButton contourMode = new ToolbarKit.AccentToggle("1. Durų\nkontūras", Icons.Kind.MODE_CONTOUR);
    private final JToggleButton designMode = new ToolbarKit.AccentToggle("2. Varčios\ndizainas", Icons.Kind.MODE_DESIGN);
    private final CardLayout actionCards = new CardLayout();
    private final JPanel actionPanel = new JPanel(actionCards);

    // Kontūro savybės
    private boolean updating;
    private final JSpinner vX = num(), vY = num(), sRise = num();
    private final JComboBox<String> sType = new JComboBox<>(new String[] {"Tiesi", "Lenkta (lankas)"});
    private final JLabel sInfo = new JLabel(" "), dims = new JLabel(" ");
    private final JPanel vertexBox = box("Pasirinktas taškas"), segBox = box("Pasirinkta kraštinė");

    // Dizaino elemento savybės
    private final JComboBox<Kind> pKind = new JComboBox<>(Kind.values());
    private final JComboBox<Shape> pShape = new JComboBox<>(Shape.values());
    private final JSpinner pX = num(), pY = num(), pW = num(), pH = num(), pR = num(), pRise = num(), pTool = num(),
            pDepth = num();
    private final JPanel elemBox = box("Pasirinktas elementas");

    /** @param onChange projektas pakeistas (perskaičiuoti brėžinius ir atnaujinti parametrų formą) */
    DoorDesigner(JFrame owner, Runnable onChange) {
        super("Durų braižymas");
        this.onChange = onChange;
        setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        if (owner != null) setIconImages(owner.getIconImages());

        // 1 eilutė: režimai, režimo įrankiai, atšaukimas ir mastelis (dideli mygtukai su piktogramomis)
        JToolBar main = ToolbarKit.bar();
        ButtonGroup modes = new ButtonGroup();
        for (JToggleButton b : new JToggleButton[] {contourMode, designMode}) {
            modes.add(b);
            main.add(b);
            main.add(javax.swing.Box.createHorizontalStrut(4));
        }
        contourMode.setSelected(true);
        contourMode.setToolTipText("Laisva durų (angos) forma: taškai, tiesios ir lenktos kraštinės");
        designMode.setToolTipText("Filingai, stiklai ir frezuoti grioveliai ant varčios");
        contourMode.addActionListener(e -> setMode(Mode.CONTOUR));
        designMode.addActionListener(e -> setMode(Mode.DESIGN));
        main.add(ToolbarKit.gap());
        toolPanel.setOpaque(false);
        toolPanel.add(contourTools(), Mode.CONTOUR.name());
        toolPanel.add(designTools(), Mode.DESIGN.name());
        main.add(toolPanel);
        main.add(javax.swing.Box.createHorizontalGlue());
        main.add(ToolbarKit.button("Atšaukti", Icons.Kind.UNDO, "Atšaukti paskutinį pakeitimą (Ctrl+Z)", this::undo));
        main.add(ToolbarKit.button("Grąžinti", Icons.Kind.REDO, "Grąžinti atšauktą pakeitimą (Ctrl+Y)", this::redo));
        main.add(ToolbarKit.gap());
        main.add(ToolbarKit.button("Nutolinti", Icons.Kind.ZOOM_OUT, "Nutolinti (pelės ratukas)",
                () -> canvas.zoomAt(1 / 1.25, canvas.getWidth() / 2.0, canvas.getHeight() / 2.0)));
        main.add(ToolbarKit.button("Visas\nvaizdas", Icons.Kind.FIT, "Rodyti visas duris (F)", canvas::fit));
        main.add(ToolbarKit.button("Priartinti", Icons.Kind.ZOOM_IN, "Priartinti (pelės ratukas)",
                () -> canvas.zoomAt(1.25, canvas.getWidth() / 2.0, canvas.getHeight() / 2.0)));

        // 2 eilutė: pasirinkto objekto veiksmai (pagal režimą) ir braižymo nustatymai
        actionPanel.add(contourActions(), Mode.CONTOUR.name());
        actionPanel.add(designActions(), Mode.DESIGN.name());
        JPanel options = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 3));
        snap.setFocusable(false);
        snap.setToolTipText("Taškai ir elementai prisitraukia prie tinklelio");
        snap.addActionListener(e -> canvas.repaint());
        options.add(new JLabel(Icons.of(Icons.Kind.GRID, 18)));
        options.add(snap);
        options.add(new JLabel("žingsnis, mm"));
        step.setPreferredSize(new Dimension(64, step.getPreferredSize().height));
        step.addChangeListener(e -> canvas.repaint());
        options.add(step);
        options.add(javax.swing.Box.createHorizontalStrut(10));
        symmetry.setFocusable(false);
        symmetry.setToolTipText("Tempiant ar pridedant tašką, keičiama ir simetriška kontūro pusė");
        symmetry.addActionListener(e -> canvas.repaint());
        options.add(symmetryIcon);
        options.add(symmetry);
        JPanel second = new JPanel(new BorderLayout());
        second.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xD0D4D9)),
                BorderFactory.createEmptyBorder(0, 4, 0, 4)));
        second.add(actionPanel, BorderLayout.WEST);
        second.add(options, BorderLayout.EAST);

        banner.setBackground(new Color(0xFFF4CC));
        banner.add(new JLabel("Konstrukcija nėra „Laisvas dizainas“ – elementai bus naudojami ją pasirinkus."));
        JButton enable = new JButton("Įjungti laisvą dizainą");
        enable.addActionListener(e -> {
            State before = State.of(spec);
            spec.setConstruction(Construction.DIZAINAS);
            pushed(before);
        });
        banner.add(enable);

        JPanel north = new JPanel();
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[] {main, second, banner}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            north.add(c);
        }

        propPanel.add(contourProps(), Mode.CONTOUR.name());
        propPanel.add(designProps(), Mode.DESIGN.name());
        propPanel.setPreferredSize(new Dimension(290, propPanel.getPreferredSize().height));

        JPanel south = new JPanel(new BorderLayout());
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        issuesLabel.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        south.add(status, BorderLayout.CENTER);
        south.add(issuesLabel, BorderLayout.EAST);

        getContentPane().add(north, BorderLayout.NORTH);
        getContentPane().add(canvas, BorderLayout.CENTER);
        JPanel east = new JPanel(new BorderLayout());
        // Savybės slenkamos, jei netelpa virš patikros sąrašo
        javax.swing.JScrollPane propScroll = new javax.swing.JScrollPane(propPanel,
                javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        propScroll.setBorder(BorderFactory.createEmptyBorder());
        propScroll.getVerticalScrollBar().setUnitIncrement(16);
        east.add(propScroll, BorderLayout.CENTER);
        east.add(issuesPanel(), BorderLayout.SOUTH);
        getContentPane().add(east, BorderLayout.EAST);
        getContentPane().add(south, BorderLayout.SOUTH);

        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        key(KeyStroke.getKeyStroke(KeyEvent.VK_Z, mask), "undo", this::undo);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_Y, mask), "redo", this::redo);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_Z, mask | InputEvent.SHIFT_DOWN_MASK), "redo2", this::redo);

        setSize(1400, 900);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(owner);
        setMode(Mode.CONTOUR);
    }

    // ---------- Įrankių juostos ----------

    /** Didelių įrankių perjungiklių grupė. */
    private static JPanel row() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        return p;
    }

    private JPanel contourTools() {
        JPanel p = row();
        ButtonGroup g = new ButtonGroup();
        for (CTool t : CTool.values()) {
            JToggleButton b = ToolbarKit.toggle(t.label, t.icon, t.tip);
            b.setSelected(t == CTool.MOVE);
            b.addActionListener(e -> setCTool(t));
            g.add(b);
            p.add(b);
            ctoolButtons.put(t, b);
        }
        return p;
    }

    private JPanel designTools() {
        JPanel p = row();
        ButtonGroup g = new ButtonGroup();
        for (Tool t : Tool.values()) {
            JToggleButton b = ToolbarKit.toggle(t.label, t.icon,
                    t == Tool.SELECT ? "Pasirinkti, perkelti ir keisti elementų dydį" : "Tempkite ant varčios: " + t.name1().toLowerCase());
            b.setSelected(t == Tool.SELECT);
            b.addActionListener(e -> setTool(t));
            g.add(b);
            p.add(b);
            toolButtons.put(t, b);
            if (t == Tool.SELECT || t == Tool.PANEL_ARCH || t == Tool.GLASS_CIRCLE) p.add(ToolbarKit.gap());
        }
        return p;
    }

    private JPanel contourActions() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
        p.add(new JLabel("Pasirinkta kraštinė:"));
        p.add(ToolbarKit.small("Tiesi", Icons.Kind.STRAIGHT, "Pasirinktą kraštinę padaryti tiesia", () -> setBulge(selSeg, 0)));
        p.add(ToolbarKit.small("Lenkta", Icons.Kind.CURVE, "Pasirinktą kraštinę padaryti lenkta (pakilimas – 1/8 ilgio)", () -> {
            Seg sg = selSeg >= 0 ? contour().seg(selSeg) : null;
            if (sg != null && !sg.arc()) setBulge(selSeg, 0.25);
        }));
        p.add(javax.swing.Box.createHorizontalStrut(14));
        p.add(ToolbarKit.small("Stačiakampė forma", Icons.Kind.RESET_RECT,
                "Grąžinti stačiakampę angą (plotis ir aukštis išlieka)", this::resetRect));
        return p;
    }

    private JPanel designActions() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
        p.add(new JLabel("Pasirinktas elementas:"));
        p.add(ToolbarKit.small("Kopijuoti", Icons.Kind.COPY, "Kopijuoti pasirinktą elementą", this::duplicate));
        p.add(ToolbarKit.small("Veidrodiškai", Icons.Kind.MIRROR, "Atspindėti pasirinktą elementą per varčios vidurį", this::mirror));
        p.add(ToolbarKit.small("Centruoti", Icons.Kind.CENTER, "Centruoti pasirinktą elementą varčios plotyje", this::center));
        p.add(ToolbarKit.small("Šalinti", Icons.Kind.DELETE, "Pašalinti pasirinktą elementą (Delete)", this::deleteSelected));
        p.add(javax.swing.Box.createHorizontalStrut(14));
        p.add(ToolbarKit.small("Išvalyti viską", Icons.Kind.CLEAR, "Pašalinti visus elementus", this::clearAll));
        return p;
    }

    private JPanel contourProps() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        rows(vertexBox, new Object[][] {{"X (nuo durų vidurio)", vX}, {"Y (nuo grindų)", vY}});
        rows(segBox, new Object[][] {{"Forma", sType}, {"Lanko pakilimas", sRise}, {"", sInfo}});
        JPanel dimBox = box("Matmenys");
        dimBox.setLayout(new BorderLayout());
        dimBox.add(dims);
        for (JComponent c : new JComponent[] {vertexBox, segBox, dimBox}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            p.add(c);
        }
        vX.addChangeListener(e -> applyVertex());
        vY.addChangeListener(e -> applyVertex());
        sRise.addChangeListener(e -> applySegment());
        sType.addActionListener(e -> applySegment());
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(p, BorderLayout.NORTH);
        return wrap;
    }

    private JPanel designProps() {
        rows(elemBox, new Object[][] {{"Rūšis", pKind}, {"Forma", pShape}, {"X (nuo varčios kairės)", pX},
            {"Y (nuo varčios apačios)", pY}, {"Plotis", pW}, {"Aukštis", pH}, {"Kampų spindulys", pR},
            {"Arkos pakilimas", pRise}, {"Frezos plotis", pTool}, {"Griovelio gylis", pDepth}});
        pKind.addActionListener(e -> applyElement());
        pShape.addActionListener(e -> applyElement());
        for (JSpinner s : new JSpinner[] {pX, pY, pW, pH, pR, pRise, pTool, pDepth}) s.addChangeListener(e -> applyElement());
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        elemBox.setAlignmentX(LEFT_ALIGNMENT);
        p.add(elemBox);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(p, BorderLayout.NORTH);
        return wrap;
    }

    /** „Patikra“: visi pranešimai su piktograma; paspaudus – pažymima ir parodoma vieta brėžinyje. */
    private JPanel issuesPanel() {
        issuesBox.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder("Patikra"),
                BorderFactory.createEmptyBorder(2, 4, 4, 4)));
        issueList.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        issueList.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                                   boolean sel, boolean focus) {
                Issue i = (Issue) value;
                JLabel l = (JLabel) super.getListCellRendererComponent(list, "", index, sel, focus);
                String where = switch (i.where()) {
                    case ELEMENT -> "elementas " + String.join(", ", i.refs().stream().map(r -> String.valueOf(r + 1)).toList());
                    case CONTOUR -> "kontūras";
                    case HINGES -> "vyriai";
                    case HANDLE -> "rankena, spyna";
                    case LEAF -> "varčia";
                    default -> "";
                };
                l.setText("<html><body style='width:185px'>" + (where.isEmpty() ? "" : "<b>" + where + ":</b> ")
                        + i.message().replace("<", "&lt;") + "</body></html>");
                l.setIcon(new StatusIcon(i));
                l.setVerticalTextPosition(JLabel.TOP);
                l.setBorder(BorderFactory.createEmptyBorder(3, 2, 3, 2));
                return l;
            }
        });
        issueList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updating) focusIssue(issueList.getSelectedValue());
        });
        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(issueList);
        sp.setPreferredSize(new Dimension(280, 210));
        sp.setBorder(BorderFactory.createLineBorder(new Color(0xD0D4D9)));
        issuesOk.setForeground(new Color(0x2E7D32));
        issuesOk.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        issuesBox.add(issuesOk, BorderLayout.NORTH);
        issuesBox.add(sp, BorderLayout.CENTER);
        return issuesBox;
    }

    /** Pasirinkto pranešimo vieta: dizaino elementas pasirenkamas, kontūrui – įjungiamas kontūro režimas. */
    private void focusIssue(Issue i) {
        focusedIssue = i;
        if (i == null) {
            canvas.repaint();
            return;
        }
        switch (i.where()) {
            case ELEMENT -> {
                if (mode != Mode.DESIGN) setMode(Mode.DESIGN);
                int r = i.refs().get(0);
                if (r < elements.size()) {
                    setTool(Tool.SELECT);
                    selected = r;
                    loadProps();
                }
            }
            case CONTOUR -> {
                if (mode != Mode.CONTOUR) setMode(Mode.CONTOUR);
            }
            default -> {
            }
        }
        canvas.repaint();
    }

    /** Klaidos (raudonas apskritimas su „×“), įspėjimo (oranžinis trikampis su „!“) arba „tinka“ (žalia) piktograma. */
    private static final class StatusIcon implements javax.swing.Icon {
        private final Issue issue;

        StatusIcon(Issue issue) {
            this.issue = issue;
        }

        @Override
        public void paintIcon(java.awt.Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(x, y);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (issue == null) {
                g.setColor(new Color(0x43A047));
                g.fill(new Ellipse2D.Double(0, 0, 16, 16));
                g.setColor(Color.WHITE);
                g.draw(new Line2D.Double(4, 8.5, 7, 11.5));
                g.draw(new Line2D.Double(7, 11.5, 12, 5));
            } else if (issue.isError()) {
                g.setColor(ERROR_C);
                g.fill(new Ellipse2D.Double(0, 0, 16, 16));
                g.setColor(Color.WHITE);
                g.draw(new Line2D.Double(5, 5, 11, 11));
                g.draw(new Line2D.Double(11, 5, 5, 11));
            } else {
                Path2D t = new Path2D.Double();
                t.moveTo(8, 0.5);
                t.lineTo(16, 15);
                t.lineTo(0, 15);
                t.closePath();
                g.setColor(WARN_C);
                g.fill(t);
                g.setColor(Color.WHITE);
                g.draw(new Line2D.Double(8, 5.5, 8, 9.5));
                g.fill(new Ellipse2D.Double(7, 11.2, 2, 2));
            }
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }

    private static JPanel box(String title) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(2, 4, 4, 4)));
        return p;
    }

    private static void rows(JPanel p, Object[][] rows) {
        for (int i = 0; i < rows.length; i++) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = i;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(2, 2, 2, 2);
            c.weightx = 1;
            p.add(new JLabel((String) rows[i][0]), c);
            c.gridx = 1;
            c.weightx = 0;
            c.fill = GridBagConstraints.HORIZONTAL;
            p.add((JComponent) rows[i][1], c);
        }
    }

    private static JSpinner num() {
        JSpinner s = new JSpinner(new SpinnerNumberModel(0.0, -10000.0, 10000.0, 1.0));
        s.setEditor(new JSpinner.NumberEditor(s, "0.#"));
        s.setPreferredSize(new Dimension(90, s.getPreferredSize().height));
        return s;
    }


    private void key(KeyStroke ks, String name, Runnable r) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        getRootPane().getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }

    // ---------- Būsena ----------

    /** Naujas arba pakeistas projektas (pozicija). */
    void setSpec(DoorSpec s) {
        boolean other = s != spec;
        spec = s;
        if (other) {
            undo.clear();
            redo.clear();
            selected = selVertex = selSeg = -1;
            canvas.needsFit = true;
        }
        draft = null;
        draftHinges = null;
        if (!elements.equals(s.design())) {
            elements.clear();
            elements.addAll(s.design());
            if (selected >= elements.size()) selected = -1;
        }
        if (selVertex >= contour().size()) selVertex = -1;
        if (selSeg >= contour().size()) selSeg = -1;
        refresh();
    }

    private void setMode(Mode m) {
        mode = m;
        (m == Mode.CONTOUR ? contourMode : designMode).setSelected(true);
        toolCards.show(toolPanel, m.name());
        actionCards.show(actionPanel, m.name());
        symmetryIcon.setVisible(m == Mode.CONTOUR);
        propCards.show(propPanel, m.name());
        symmetry.setVisible(m == Mode.CONTOUR);
        refresh();
    }

    private void setCTool(CTool t) {
        ctool = t;
        ctoolButtons.get(t).setSelected(true);
        canvas.setCursor(Cursor.getPredefinedCursor(t == CTool.MOVE ? Cursor.DEFAULT_CURSOR : Cursor.CROSSHAIR_CURSOR));
        hint(null);
    }

    private void setTool(Tool t) {
        tool = t;
        toolButtons.get(t).setSelected(true);
        canvas.setCursor(Cursor.getPredefinedCursor(t == Tool.SELECT ? Cursor.DEFAULT_CURSOR : Cursor.CROSSHAIR_CURSOR));
        hint(null);
    }

    /** Projekto kopija su tempiamais pakeitimais – vaizdui. */
    private DoorSpec view() {
        DoorSpec c = spec.copy();
        if (draft != null) c.setContour(draft);
        if (draftHinges != null) c.setHingeHeights(draftHinges);
        c.setDesign(elements);
        return c;
    }

    private DoorGeometry geometry() {
        return DoorGeometry.of(view());
    }

    private double mountGap() {
        return spec.get(Param.MOUNT_GAP);
    }

    /** Redaguojamas angos kontūras (angos koordinatėmis). */
    private Outline contour() {
        if (draft != null) return draft;
        if (spec.contour() != null) return spec.contour();
        return DoorGeometry.of(spec).openingOutline().translated(mountGap(), 0);
    }

    /** Durų vidurio x angos koordinatėmis: liniuotėse, žymeklio ir taškų koordinatėse tai – nulis. */
    private double doorCenter() {
        return contour().vertex(1).x() / 2;
    }

    private double stepMm() {
        return ((Number) step.getValue()).doubleValue();
    }

    /** Įrašo pakeitimą į projektą: ankstesnė būsena – atšaukimui. */
    private void pushed(State before) {
        if (before.equals(State.of(spec))) {
            refresh();
            return;
        }
        undo.push(before);
        redo.clear();
        if (undo.size() > 200) undo.removeLast();
        onChange.run();
        refresh();
    }

    private void commitContour(Outline o) {
        State before = State.of(spec);
        draft = null;
        if (o.isRect() && Math.abs(o.vertex(0).x()) < 1e-9) {
            // Stačiakampis kontūras – įprastos durys
            spec.setContour(null);
            spec.set(Param.OPENING_W, o.width());
            spec.set(Param.OPENING_H, o.height());
            spec.set(Param.ARCH_RISE, 0);
        } else {
            spec.setContour(o);
            if (spec.construction() == Construction.REMINE || spec.construction() == Construction.ISTIKLINTA) {
                spec.setConstruction(Construction.DIZAINAS);
                hint("Konstrukcija pakeista į „" + Construction.DIZAINAS.label
                        + "“ – laisvo kontūro varčia gaminama kaip plokštė.");
            }
        }
        pushed(before);
    }

    private void commitDesign() {
        State before = State.of(spec);
        spec.setDesign(elements);
        pushed(before);
    }

    private void undo() {
        if (undo.isEmpty()) return;
        redo.push(State.of(spec));
        undo.pop().apply(spec);
        afterHistory();
    }

    private void redo() {
        if (redo.isEmpty()) return;
        undo.push(State.of(spec));
        redo.pop().apply(spec);
        afterHistory();
    }

    private void afterHistory() {
        draft = null;
        elements.clear();
        elements.addAll(spec.design());
        selected = selVertex = selSeg = -1;
        onChange.run();
        refresh();
    }

    private void refresh() {
        if (spec == null) return;
        banner.setVisible(mode == Mode.DESIGN && !spec.freeDesign());
        loadProps();
        List<Issue> issues = Validator.validate(view());
        updateIssueList(issues);
        long errors = issues.stream().filter(Issue::isError).count();
        Issue first = issues.stream().filter(Issue::isError).findFirst().orElse(issues.isEmpty() ? null : issues.get(0));
        if (first == null) {
            issuesLabel.setForeground(new Color(0x2E7D32));
            issuesLabel.setText("Patikra: klaidų nėra");
        } else {
            issuesLabel.setForeground(errors > 0 ? SELECT : new Color(0xB26A00));
            issuesLabel.setText((errors > 0 ? "Klaidų: " + errors + " – " : "Įspėjimas: ") + first.message());
        }
        hint(null);
        canvas.repaint();
    }

    /** Atnaujina pranešimų sąrašą (klaidos – pirmiau), išlaikant pasirinkimą, jei pranešimas liko. */
    private void updateIssueList(List<Issue> issues) {
        List<Issue> sorted = new ArrayList<>(issues);
        sorted.sort((a, b) -> Boolean.compare(b.isError(), a.isError()));
        List<Issue> current = new ArrayList<>();
        for (int i = 0; i < issueModel.size(); i++) current.add(issueModel.get(i));
        if (!current.equals(sorted)) {
            Issue keep = issueList.getSelectedValue();
            boolean was = updating;
            updating = true;
            try {
                issueModel.clear();
                for (Issue i : sorted) issueModel.addElement(i);
                if (keep != null && sorted.contains(keep)) issueList.setSelectedValue(keep, true);
                else focusedIssue = null;
            } finally {
                updating = was;
            }
        }
        issuesOk.setVisible(sorted.isEmpty());
        long errors = sorted.stream().filter(Issue::isError).count();
        String title = sorted.isEmpty() ? "Patikra" : "Patikra – klaidų: " + errors + ", įspėjimų: " + (sorted.size() - errors);
        ((javax.swing.border.TitledBorder) ((javax.swing.border.CompoundBorder) issuesBox.getBorder()).getOutsideBorder())
                .setTitle(title);
        issuesBox.repaint();
    }

    private String lastHint;

    private void hint(String extra) {
        if (extra != null) {
            lastHint = extra;
            status.setText(extra);
            return;
        }
        String base;
        if (mode == Mode.CONTOUR) {
            base = switch (ctool) {
                case MOVE -> "Tempkite taškus arba kraštinės vidurio rankenėlę (lankas). Spustelėkite kraštinę – pasirinkti.";
                case ADD -> "Spustelėkite kraštinę, kad įterptumėte tašką" + (symmetry.isSelected() ? " (ir simetrišką)." : ".");
                case REMOVE -> "Spustelėkite tašką, kurį norite pašalinti.";
            };
        } else {
            base = tool == Tool.SELECT
                    ? "Spustelėkite elementą – pasirinkti; tempkite – perkelti; kampų rankenėlės – dydis."
                    : "Tempkite ant varčios: " + tool.name1().toLowerCase() + ". Esc – baigti.";
        }
        status.setText(lastHint != null ? lastHint + "   ·   " + base : base);
        lastHint = null;
    }

    // ---------- Kontūro veiksmai ----------

    /** Mažiausias angos plotis redaguojant, mm. */
    private static final double MIN_W = 100;

    /**
     * Durų kontūro taisyklės redaguojant: apačia grindyse, šonai prie apačios vertikalūs (1–4 ir 2–3 taškai
     * vienoje vertikalėje), kiti taškai – tarp šonų. Kairysis kraštas gali būti ne ties x = 0 (įrašant
     * kontūras perstumiamas).
     */
    private static Outline constrain(Outline o) {
        List<Vertex> v = new ArrayList<>(o.vertices());
        int n = v.size();
        double left = v.get(0).x();
        double right = Math.max(left + MIN_W, v.get(1).x());
        v.set(0, new Vertex(left, 0, 0));
        v.set(1, new Vertex(right, 0, 0));
        v.set(2, new Vertex(right, Math.max(1, v.get(2).y()), v.get(2).bulge()));
        Vertex last = v.get(n - 1);
        v.set(n - 1, new Vertex(left, Math.max(1, last.y()), 0));
        for (int i = 3; i < n - 1; i++) {
            Vertex p = v.get(i);
            v.set(i, new Vertex(Math.max(left, Math.min(right, p.x())), Math.max(1, p.y()), p.bulge()));
        }
        return new Outline(v);
    }

    /** Simetriškos viršūnės indeksas (per vertikalią vidurio ašį). */
    private static int mirrorVertex(int i, int n) {
        return Math.floorMod(n + 1 - i, n);
    }

    private static int mirrorSeg(int k, int n) {
        return Math.floorMod(n - k, n);
    }

    private static boolean symmetric(Outline o) {
        int n = o.size();
        double w = o.vertex(1).x();
        for (int i = 0; i < n; i++) {
            Vertex a = o.vertex(i), b = o.vertex(mirrorVertex(i, n));
            if (Math.abs(a.x() - (w - b.x())) > 0.5 || Math.abs(a.y() - b.y()) > 0.5) return false;
            if (Math.abs(o.seg(i).bulge() - o.seg(mirrorSeg(i, n)).bulge()) > 1e-6) return false;
        }
        return true;
    }

    /**
     * Perkelia viršūnę (angos koordinatėmis); simetriškai – ir jos atitikmenį per durų vidurį.
     * <ul>
     * <li>1 ir 2 taškai (apatiniai kampai) – savo pusės plotis: kartu juda visas tos pusės šonas;</li>
     * <li>3 ir paskutinis taškai (šonų viršai) – savo šono aukštis ir tos pusės plotis;</li>
     * <li>kiti taškai – laisvai tarp šonų.</li>
     * </ul>
     * Rezultato kairysis kraštas gali būti ne ties x = 0.
     */
    private Outline moveVertex(Outline o, int i, double x, double y, boolean sym) {
        int n = o.size();
        double left = o.vertex(0).x(), right = o.vertex(1).x(), mid = (left + right) / 2;
        Outline r = o;
        boolean leftSide = i == 0 || i == n - 1, rightSide = i == 1 || i == 2;
        if (leftSide || rightSide) {
            // Šono x: kairysis negali užeiti už dešiniojo ir atvirkščiai (simetriškai – už vidurio)
            double limit = sym ? mid : leftSide ? right : left;
            double sx = leftSide ? Math.min(x, limit - (sym ? MIN_W / 2 : MIN_W)) : Math.max(x, limit + (sym ? MIN_W / 2 : MIN_W));
            r = side(r, leftSide, sx);
            if (sym) r = side(r, !leftSide, 2 * mid - sx);
            if (i == 2 || i == n - 1) {
                r = r.with(i, r.vertex(i).at(r.vertex(i).x(), y));
                if (sym) {
                    int m = mirrorVertex(i, n);
                    r = r.with(m, r.vertex(m).at(r.vertex(m).x(), y));
                }
            }
            return keepRise(o, constrain(r));
        }
        r = r.with(i, r.vertex(i).at(x, y));
        int m = mirrorVertex(i, n);
        if (sym) {
            if (m == i) r = r.with(i, r.vertex(i).at(mid, y));
            else r = r.with(m, r.vertex(m).at(2 * mid - x, y));
        }
        return keepRise(o, constrain(r));
    }

    /** Perstumia visą kairįjį (0 ir paskutinis taškai) arba dešinįjį (1 ir 2 taškai) šoną į {@code x}. */
    private static Outline side(Outline o, boolean left, double x) {
        int a = left ? 0 : 1, b = left ? o.size() - 1 : 2;
        Outline r = o.with(a, o.vertex(a).at(x, o.vertex(a).y()));
        return r.with(b, r.vertex(b).at(x, r.vertex(b).y()));
    }

    /** Įrašo perkeltą kontūrą: perstumia jį į x = 0, o vaizdą – priešingai, kad durys ekrane neperšoktų. */
    private void commitMoved(Outline m) {
        double shift = m.vertex(0).x();
        canvas.ox += shift * canvas.zoom;
        commitContour(m.translated(-shift, 0));
    }

    /** Lenktos kraštinės išlaiko lanko pakilimą (mm), kai keičiasi jų ilgis. */
    private static Outline keepRise(Outline before, Outline after) {
        Outline r = after;
        for (int k = 0; k < after.size(); k++) {
            Seg a = before.seg(k), b = after.seg(k);
            if (!a.arc() || b.chord() < 1e-6 || Math.abs(a.chord() - b.chord()) < 1e-9) continue;
            double bulge = Math.max(-1, Math.min(1, 2 * a.rise() / b.chord()));
            r = r.with(k, r.vertex(k).withBulge(bulge));
        }
        return r;
    }

    private void setBulge(int k, double b) {
        Outline o = contour();
        if (k < 2 || k > o.size() - 2) return;
        Outline r = o.with(k, o.vertex(k).withBulge(b));
        if (symmetry.isSelected() && symmetric(o)) {
            int m = mirrorSeg(k, o.size());
            r = r.with(m, r.vertex(m).withBulge(b));
        }
        commitContour(r);
    }

    private void insertPoint(int k, double t) {
        Outline o = contour();
        if (k == 0) return;
        int n = o.size();
        int m = mirrorSeg(k, n);
        Outline r;
        if (symmetry.isSelected() && symmetric(o) && m != 0) {
            if (m == k) {
                double hi = Math.max(t, 1 - t), lo = Math.min(t, 1 - t);
                r = Math.abs(t - 0.5) < 0.03 ? o.split(k, 0.5) : o.split(k, hi).split(k, lo / hi);
                selVertex = k + 1;
            } else if (m > k) {
                r = o.split(m, 1 - t).split(k, t);
                selVertex = k + 1;
            } else {
                r = o.split(k, t).split(m, 1 - t);
                selVertex = k + 2;
            }
        } else {
            r = o.split(k, t);
            selVertex = k + 1;
        }
        selSeg = -1;
        commitContour(constrain(r));
    }

    private void removePoint(int i) {
        Outline o = contour();
        int n = o.size();
        if (i <= 2 || i >= n - 1) {
            hint("Apatinių kampų ir šonų viršaus taškų šalinti negalima – juos galima perkelti.");
            return;
        }
        int m = mirrorVertex(i, n);
        Outline r;
        if (symmetry.isSelected() && symmetric(o) && m != i && m > 2 && m < n - 1) {
            r = o.remove(Math.max(i, m)).remove(Math.min(i, m));
        } else {
            r = o.remove(i);
        }
        selVertex = selSeg = -1;
        commitContour(constrain(r));
    }

    private void resetRect() {
        Outline o = contour();
        commitContour(Outline.rect(o.vertex(1).x(), o.height()));
        selVertex = selSeg = -1;
    }

    // ---------- Dizaino veiksmai ----------

    private void duplicate() {
        if (selected < 0) return;
        double st = Math.max(stepMm(), 20);
        elements.add(elements.get(selected).moved(st, st));
        selected = elements.size() - 1;
        commitDesign();
    }

    private void mirror() {
        if (selected < 0) return;
        elements.set(selected, elements.get(selected).mirrored(geometry().leafW()));
        commitDesign();
    }

    private void center() {
        if (selected < 0) return;
        DesignElement e = elements.get(selected);
        double[] b = e.bounds();
        elements.set(selected, e.moved(geometry().leafW() / 2 - (b[0] + b[2]) / 2, 0));
        commitDesign();
    }

    private void deleteSelected() {
        if (selected < 0) return;
        elements.remove(selected);
        selected = -1;
        commitDesign();
    }

    private void clearAll() {
        if (elements.isEmpty()) return;
        if (JOptionPane.showConfirmDialog(this, "Pašalinti visus dizaino elementus?", "Dizainas",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        elements.clear();
        selected = -1;
        commitDesign();
    }

    // ---------- Savybės ----------

    private void loadProps() {
        updating = true;
        try {
            Outline o = contour();
            boolean hv = selVertex >= 0 && selVertex < o.size();
            for (java.awt.Component c : vertexBox.getComponents()) c.setEnabled(hv);
            if (hv) {
                Vertex v = o.vertex(selVertex);
                vX.setValue(v.x() - o.vertex(1).x() / 2);
                vY.setValue(v.y());
                vX.setEnabled(true);
                vY.setEnabled(selVertex >= 2);
            }
            boolean hs = selSeg >= 2 && selSeg <= o.size() - 2;
            for (java.awt.Component c : segBox.getComponents()) c.setEnabled(hs);
            if (hs) {
                Seg sg = o.seg(selSeg);
                sType.setSelectedIndex(sg.arc() ? 1 : 0);
                sRise.setValue(sg.rise());
                sRise.setEnabled(sg.arc());
                sInfo.setText("<html>Ilgis " + Fmt.mm(sg.length()) + " mm" + (sg.arc() ? "<br>Spindulys " + Fmt.mm(sg.radius())
                        + " mm, styga " + Fmt.mm(sg.chord()) : "") + "</html>");
            } else {
                sInfo.setText(selSeg >= 0 ? "Apačios ir šonų prie grindų lenkti negalima" : " ");
            }
            DoorGeometry g = geometry();
            dims.setText("<html>Anga: " + Fmt.mm(g.openingW()) + " × " + Fmt.mm(g.openingH()) + " mm<br>"
                    + "Stakta: " + Fmt.mm(g.frameW()) + " × " + Fmt.mm(g.frameH()) + " mm<br>"
                    + "Varčia: " + Fmt.mm(g.leafW()) + " × " + Fmt.mm(g.leafFullH()) + " mm<br>"
                    + "Varčios šonai: " + Fmt.mm(g.leafH()) + " mm<br>"
                    + "Varčios plotas: " + String.format("%.2f", g.leafOutline().area() / 1e6) + " m², masė ~"
                    + Math.round(g.leafMassKg()) + " kg<br>"
                    + "Kontūro taškų: " + o.size() + (symmetric(o) ? ", simetriškas" : "") + "</html>");

            boolean he = selected >= 0 && selected < elements.size();
            for (java.awt.Component c : elemBox.getComponents()) c.setEnabled(he);
            if (he) {
                DesignElement e = elements.get(selected);
                pKind.setSelectedItem(e.kind());
                pShape.setSelectedItem(e.shape());
                pX.setValue(e.x());
                pY.setValue(e.y());
                pW.setValue(e.w());
                pH.setValue(e.h());
                pR.setValue(e.r());
                pRise.setValue(e.rise());
                pTool.setValue(e.tool());
                pDepth.setValue(e.depth());
                pR.setEnabled(e.shape() == Shape.RECT);
                pRise.setEnabled(e.shape() == Shape.ARCH);
                pH.setEnabled(e.shape() != Shape.CIRCLE);
                pTool.setEnabled(e.kind() == Kind.GROOVE);
                pDepth.setEnabled(e.kind() == Kind.GROOVE);
            }
        } finally {
            updating = false;
        }
    }

    private void applyVertex() {
        if (updating || selVertex < 0) return;
        Outline o = contour();
        boolean sym = symmetry.isSelected() && symmetric(o);
        // X įvedamas nuo durų vidurio
        double c = o.vertex(1).x() / 2;
        commitMoved(moveVertex(o, selVertex, d(vX) + c, d(vY), sym));
    }

    private void applySegment() {
        if (updating || selSeg < 2) return;
        Seg sg = contour().seg(selSeg);
        if (sType.getSelectedIndex() == 0) {
            setBulge(selSeg, 0);
        } else {
            double rise = sg.arc() ? d(sRise) : sg.chord() / 8;
            setBulge(selSeg, Math.max(-1, Math.min(1, 2 * rise / sg.chord())));
        }
    }

    private void applyElement() {
        if (updating || selected < 0) return;
        Kind k = (Kind) pKind.getSelectedItem();
        Shape sh = (Shape) pShape.getSelectedItem();
        if (sh == Shape.LINE && k != Kind.GROOVE) sh = Shape.RECT; // linija – tik grioveliui
        DesignElement e = elements.get(selected).with(k, sh, d(pX), d(pY), d(pW), d(pH), d(pR), d(pRise), d(pTool), d(pDepth));
        if (e.shape() == Shape.ARCH && e.rise() == 0) e = e.with(k, sh, e.x(), e.y(), e.w(), e.h(), e.r(),
                Math.min(e.width() / 2, e.height() / 3), e.tool(), e.depth());
        elements.set(selected, e);
        commitDesign();
    }

    private static double d(JSpinner s) {
        return ((Number) s.getValue()).doubleValue();
    }

    // ---------- Piešimo sritis ----------

    /** Visų durų vaizdas su liniuotėmis; pasaulio koordinatės – staktos (x nuo staktos išorės kairėje). */
    private final class Canvas extends JComponent {
        private double zoom = 0.3, ox = 100, oy = 700;
        /** Tempiant kairįjį šoną – vaizdo poslinkis (mm), kad durys ekrane neperšoktų. */
        private double viewShift;
        boolean needsFit = true;
        private DoorGeometry geo;
        // Tempimas
        private int dragVertex = -1, dragSeg = -1, handle = -1, dragHinge = -1;
        private double hingeGrab;
        private Outline dragStart;
        private boolean symAtStart;
        private Point2D.Double pressWorld;
        private DesignElement original;
        private boolean creating, panning;
        private double cx0, cy0, cx1, cy1;
        private int panX, panY;
        private double mouseX = Double.NaN, mouseY = Double.NaN;

        Canvas() {
            setFocusable(true);
            setOpaque(true);
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    if (spec == null) return;
                    geo = DoorGeometry.of(view());
                    if (e.getButton() != MouseEvent.BUTTON1) {
                        panning = true;
                        panX = e.getX();
                        panY = e.getY();
                        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                        return;
                    }
                    if (hingePress(e)) {
                        repaint();
                        return;
                    }
                    if (mode == Mode.CONTOUR) contourPress(e);
                    else designPress(e);
                    repaint();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (panning) {
                        ox += e.getX() - panX;
                        oy += e.getY() - panY;
                        panX = e.getX();
                        panY = e.getY();
                        repaint();
                        return;
                    }
                    track(e);
                    if (dragHinge >= 0) hingeDrag(e);
                    else if (mode == Mode.CONTOUR) contourDrag(e);
                    else designDrag(e);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (panning) {
                        panning = false;
                        setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                        return;
                    }
                    if (dragHinge >= 0) hingeRelease();
                    else if (mode == Mode.CONTOUR) contourRelease();
                    else designRelease();
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    track(e);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    mouseX = Double.NaN;
                    repaint();
                }

                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    zoomAt(Math.pow(1.15, -e.getPreciseWheelRotation()), e.getX(), e.getY());
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            addMouseWheelListener(m);
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    keys(e);
                }
            });
        }

        private void track(MouseEvent e) {
            mouseX = (e.getX() - ox - viewShift * zoom) / zoom + mountGap() - doorCenter();
            mouseY = (oy - e.getY()) / zoom;
            repaint(0, 0, getWidth(), RULER);
            repaint(0, 0, RULER, getHeight());
        }

        void zoomAt(double f, double px, double py) {
            double wx = (px - ox) / zoom, wy = (oy - py) / zoom;
            zoom = Math.max(0.02, Math.min(20, zoom * f));
            ox = px - wx * zoom;
            oy = py + wy * zoom;
            repaint();
        }

        void fit() {
            if (spec == null || getWidth() <= 0) return;
            DoorGeometry g = DoorGeometry.of(view());
            double[] b = g.frameOffset(-mountGap() - 250).bounds();
            double bw = b[2] - b[0], bh = b[3] - b[1] + 150;
            zoom = Math.min((getWidth() - RULER - 60) / bw, (getHeight() - RULER - 60) / bh);
            ox = RULER + (getWidth() - RULER - bw * zoom) / 2 - b[0] * zoom;
            oy = getHeight() - 30 - 150 * zoom;
            needsFit = false;
            repaint();
        }

        // Koordinačių keitimas: pasaulio (staktos) ↔ ekrano; angos x = pasaulio x + montavimo tarpas.
        private Point2D.Double screen(double x, double y) {
            return new Point2D.Double(ox + x * zoom, oy - y * zoom);
        }

        private AffineTransform at() {
            AffineTransform t = new AffineTransform();
            t.translate(ox, oy);
            t.scale(zoom, -zoom);
            return t;
        }

        private double openX(int px) {
            return (px - ox) / zoom + mountGap();
        }

        private double worldY(int py) {
            return (oy - py) / zoom;
        }

        private Point2D.Double openScreen(double x, double y) {
            return screen(x - mountGap(), y);
        }

        private Point2D.Double leafScreen(double x, double y) {
            return screen(x + geo.leafLeft(), y + geo.leafBottom());
        }

        private AffineTransform leafAt() {
            AffineTransform t = at();
            t.translate(geo.leafLeft(), geo.leafBottom());
            return t;
        }

        // ----- Vyriai -----

        /** Vyrio, ant kurio paspausta, indeksas (tik pasirinkimo įrankiu). */
        private int hingeAt(int x, int y) {
            if (geo == null || (mode == Mode.CONTOUR ? ctool != CTool.MOVE : tool != Tool.SELECT)) return -1;
            double hx = geo.hingeEdgeX(), hw = 14;
            List<Double> hc = geo.hingeCenters();
            for (int i = 0; i < hc.size(); i++) {
                Point2D.Double a = screen(geo.hingeLeft() ? hx - 10 : hx - hw, hc.get(i) + geo.hingeLen() / 2);
                Rectangle2D r = new Rectangle2D.Double(a.x - 4, a.y - 2, (hw + 10) * zoom + 8, geo.hingeLen() * zoom + 4);
                if (r.contains(x, y)) return i;
            }
            return -1;
        }

        /** Dabartinės vyrių padėtys: vyrio apačia nuo varčios apačios. */
        private List<Double> hingeBottoms(DoorGeometry g) {
            List<Double> out = new ArrayList<>();
            for (double c : g.hingeCenters()) out.add((double) Math.round(c - g.hingeLen() / 2 - g.leafBottom()));
            return out;
        }

        private boolean hingePress(MouseEvent e) {
            int i = hingeAt(e.getX(), e.getY());
            if (i < 0) return false;
            dragHinge = i;
            draftHinges = hingeBottoms(geo);
            hingeGrab = worldY(e.getY()) - geo.leafBottom() - draftHinges.get(i);
            hint("Vyris " + (i + 1) + ": apačia " + Fmt.mm(draftHinges.get(i)) + " mm nuo varčios apačios");
            return true;
        }

        private void hingeDrag(MouseEvent e) {
            DoorGeometry g = DoorGeometry.of(spec);
            double h = worldY(e.getY()) - g.leafBottom() - hingeGrab;
            h = snap.isSelected() ? Math.round(h / stepMm()) * stepMm() : Math.round(h);
            h = Math.max(0, Math.min(g.leafH() - g.hingeLen(), h));
            List<Double> hs = new ArrayList<>(draftHinges);
            hs.set(dragHinge, h);
            draftHinges = hs;
            String others = "";
            if (dragHinge > 0) others += ", iki žemiau esančio " + Fmt.mm(h - hs.get(dragHinge - 1)) + " mm";
            if (dragHinge < hs.size() - 1) others += ", iki aukščiau esančio " + Fmt.mm(hs.get(dragHinge + 1) - h) + " mm";
            hint("Vyris " + (dragHinge + 1) + ": apačia " + Fmt.mm(h) + " mm nuo varčios apačios" + others);
            repaint();
        }

        private void hingeRelease() {
            List<Double> hs = draftHinges;
            dragHinge = -1;
            draftHinges = null;
            if (hs == null) return;
            State before = State.of(spec);
            spec.setHingeHeights(hs);
            pushed(before);
        }

        // ----- Kontūras -----

        private int vertexAt(Outline o, int x, int y) {
            for (int i = o.size() - 1; i >= 0; i--) {
                Point2D.Double s = openScreen(o.vertex(i).x(), o.vertex(i).y());
                if (Math.abs(s.x - x) <= HANDLE + 3 && Math.abs(s.y - y) <= HANDLE + 3) return i;
            }
            return -1;
        }

        private int midAt(Outline o, int x, int y) {
            for (int k = 2; k <= o.size() - 2; k++) {
                double[] p = o.seg(k).point(0.5);
                Point2D.Double s = openScreen(p[0], p[1]);
                if (Point2D.distance(s.x, s.y, x, y) <= HANDLE + 3) return k;
            }
            return -1;
        }

        private int segAt(Outline o, int x, int y) {
            double px = openX(x), py = worldY(y);
            int best = -1;
            double bd = 8 / zoom;
            for (int k = 0; k < o.size(); k++) {
                double dd = o.seg(k).distance(px, py);
                if (dd < bd) {
                    bd = dd;
                    best = k;
                }
            }
            return best;
        }

        /** Parametras t kraštinėje, artimiausias taškui. */
        private double paramOn(Seg s, double px, double py) {
            int n = 200;
            double best = 0, bd = Double.MAX_VALUE;
            for (int i = 0; i <= n; i++) {
                double[] p = s.point((double) i / n);
                double dd = Math.hypot(p[0] - px, p[1] - py);
                if (dd < bd) {
                    bd = dd;
                    best = (double) i / n;
                }
            }
            return Math.max(0.02, Math.min(0.98, best));
        }

        private double[] snapPoint(Outline o, int skip, double x, double y) {
            double mid = o.vertex(1).x() / 2;
            double sx = snap.isSelected() ? mid + Math.round((x - mid) / stepMm()) * stepMm() : Math.round(x);
            double sy = snap.isSelected() ? Math.round(y / stepMm()) * stepMm() : Math.round(y);
            double tol = 7 / zoom;
            double w = o.vertex(1).x();
            if (Math.abs(x - w / 2) < tol) sx = w / 2;
            int n = o.size();
            boolean sideDrag = skip == 0 || skip == 1 || skip == 2 || skip == n - 1;
            for (int i = 0; i < n; i++) {
                if (i == skip) continue;
                // Tempiant šoną, jo x nepririšamas prie šonų taškų (savo šono partneris juda kartu)
                boolean sidePoint = i == 0 || i == 1 || i == 2 || i == n - 1;
                if (!(sideDrag && sidePoint) && Math.abs(x - o.vertex(i).x()) < tol) sx = o.vertex(i).x();
                if (Math.abs(y - o.vertex(i).y()) < tol) sy = o.vertex(i).y();
            }
            return new double[] {sx, sy};
        }

        private void contourPress(MouseEvent e) {
            Outline o = contour();
            int v = vertexAt(o, e.getX(), e.getY());
            if (ctool == CTool.REMOVE) {
                if (v >= 0) removePoint(v);
                return;
            }
            if (ctool == CTool.ADD) {
                int k = segAt(o, e.getX(), e.getY());
                if (k > 0) insertPoint(k, paramOn(o.seg(k), openX(e.getX()), worldY(e.getY())));
                else if (k == 0) hint("Slenksčio (apačios) dalyti negalima.");
                return;
            }
            dragStart = o;
            symAtStart = symmetry.isSelected() && symmetric(o);
            if (v >= 0) {
                dragVertex = v;
                selVertex = v;
                selSeg = -1;
            } else if ((dragSeg = midAt(o, e.getX(), e.getY())) >= 0) {
                selSeg = dragSeg;
                selVertex = -1;
            } else {
                selSeg = segAt(o, e.getX(), e.getY());
                selVertex = -1;
                dragStart = null;
            }
            loadProps();
        }

        private void contourDrag(MouseEvent e) {
            if (dragStart == null) return;
            double px = openX(e.getX()), py = worldY(e.getY());
            if (dragVertex >= 0) {
                double[] p = snapPoint(dragStart, dragVertex, px, py);
                Outline moved = moveVertex(dragStart, dragVertex, p[0], p[1], symAtStart);
                viewShift = moved.vertex(0).x();
                draft = moved.translated(-viewShift, 0);
                Vertex nv = draft.vertex(dragVertex);
                double w = draft.vertex(1).x();
                hint("Taškas " + (dragVertex + 1) + ": X " + Fmt.mm(nv.x() - w / 2) + " (nuo vidurio), Y " + Fmt.mm(nv.y())
                        + " mm  ·  angos plotis " + Fmt.mm(w) + " mm");
            } else if (dragSeg >= 0) {
                Seg s = dragStart.seg(dragSeg);
                double c = s.chord();
                double ux = (s.x2() - s.x1()) / c, uy = (s.y2() - s.y1()) / c;
                double mx = (s.x1() + s.x2()) / 2, my = (s.y1() + s.y2()) / 2;
                double rise = (px - mx) * uy - (py - my) * ux; // į išorę – dešinėn nuo krypties
                if (snap.isSelected()) rise = Math.round(rise / stepMm()) * stepMm();
                if (Math.abs(rise) * zoom < 5) rise = 0;
                double b = Math.max(-1, Math.min(1, 2 * rise / c));
                Outline r = dragStart.with(dragSeg, dragStart.vertex(dragSeg).withBulge(b));
                if (symAtStart) {
                    int m = mirrorSeg(dragSeg, r.size());
                    r = r.with(m, r.vertex(m).withBulge(b));
                }
                draft = r;
                Seg ns = r.seg(dragSeg);
                hint(ns.arc() ? "Lanko pakilimas " + Fmt.mm(ns.rise()) + " mm, spindulys " + Fmt.mm(ns.radius()) + " mm"
                        : "Tiesi kraštinė " + Fmt.mm(ns.length()) + " mm");
            }
            loadProps();
            repaint();
        }

        private void contourRelease() {
            Outline d = draft;
            dragVertex = dragSeg = -1;
            dragStart = null;
            ox += viewShift * zoom;
            viewShift = 0;
            if (d != null) commitContour(d);
        }

        // ----- Dizainas -----

        private Point2D.Double toLeaf(int x, int y) {
            return new Point2D.Double((x - ox) / zoom - geo.leafLeft(), (oy - y) / zoom - geo.leafBottom());
        }

        private double snapLeafX(double v) {
            if (!snap.isSelected()) return Math.round(v);
            double mid = geo.leafW() / 2;
            if (Math.abs(v - mid) * zoom < 6) return mid;
            // Tinklelis skaičiuojamas nuo durų (varčios) vidurio – kaip liniuotėje
            return mid + Math.round((v - mid) / stepMm()) * stepMm();
        }

        private double snapLeafY(double v) {
            return snap.isSelected() ? Math.round(v / stepMm()) * stepMm() : Math.round(v);
        }

        private double snapDelta(double origin, double delta) {
            if (!snap.isSelected()) return Math.round(delta);
            double st = stepMm();
            return Math.round((origin + delta) / st) * st - origin;
        }

        private void designPress(MouseEvent e) {
            Point2D.Double p = toLeaf(e.getX(), e.getY());
            if (tool != Tool.SELECT) {
                creating = true;
                cx0 = cx1 = snapLeafX(p.x);
                cy0 = cy1 = snapLeafY(p.y);
                return;
            }
            handle = selected >= 0 ? handleAt(e.getX(), e.getY()) : -1;
            if (handle < 0) {
                selected = hit(p);
                loadProps();
            }
            if (selected >= 0) {
                pressWorld = p;
                original = elements.get(selected);
            }
        }

        private void designDrag(MouseEvent e) {
            Point2D.Double p = toLeaf(e.getX(), e.getY());
            if (creating) {
                cx1 = snapLeafX(p.x);
                cy1 = snapLeafY(p.y);
                if (tool.shape == Shape.CIRCLE) {
                    double s = Math.max(Math.abs(cx1 - cx0), Math.abs(cy1 - cy0));
                    cx1 = cx0 + Math.signum(cx1 - cx0 == 0 ? 1 : cx1 - cx0) * s;
                    cy1 = cy0 + Math.signum(cy1 - cy0 == 0 ? 1 : cy1 - cy0) * s;
                }
                hint(tool.name1() + ": " + Fmt.mm(Math.abs(cx1 - cx0)) + " × " + Fmt.mm(Math.abs(cy1 - cy0)) + " mm");
                repaint();
                return;
            }
            if (original == null || pressWorld == null) return;
            double dx = p.x - pressWorld.x, dy = p.y - pressWorld.y;
            DesignElement e2 = handle < 0 ? original.moved(snapDelta(original.x(), dx), snapDelta(original.y(), dy))
                    : resized(original, handle, p);
            elements.set(selected, e2);
            double[] b = e2.bounds();
            hint("X " + Fmt.mm(b[0]) + "  Y " + Fmt.mm(b[1]) + "  ·  " + Fmt.mm(b[2] - b[0]) + " × " + Fmt.mm(b[3] - b[1]) + " mm");
            loadProps();
            repaint();
        }

        private void designRelease() {
            if (creating) {
                creating = false;
                double w = cx1 - cx0, h = cy1 - cy0;
                boolean line = tool.shape == Shape.LINE;
                if ((line && Math.hypot(w, h) >= 20) || (!line && Math.abs(w) >= 20 && Math.abs(h) >= 20)) {
                    elements.add(DesignElement.of(tool.kind, tool.shape, cx0, cy0, w, h));
                    selected = elements.size() - 1;
                    setTool(Tool.SELECT);
                    commitDesign();
                } else {
                    repaint();
                }
                return;
            }
            if (original != null && selected >= 0 && !original.equals(elements.get(selected))) commitDesign();
            original = null;
            pressWorld = null;
            handle = -1;
        }

        private DesignElement resized(DesignElement e, int h, Point2D.Double p) {
            double px = snapLeafX(p.x), py = snapLeafY(p.y);
            if (e.shape() == Shape.LINE) {
                return h == 0 ? e.withBox(px, py, e.x() + e.w() - px, e.y() + e.h() - py) : e.withBox(e.x(), e.y(), px - e.x(), py - e.y());
            }
            double[] b = e.bounds();
            // Rankenėlės: 0 – apačia kairėje, 1 – apačia dešinėje, 2 – viršus dešinėje, 3 – viršus kairėje
            double fx = (h == 0 || h == 3) ? b[2] : b[0];
            double fy = (h == 0 || h == 1) ? b[3] : b[1];
            double w = px - fx, hh = py - fy;
            if (e.shape() == Shape.CIRCLE) {
                double s = Math.max(Math.abs(w), Math.abs(hh));
                w = Math.signum(w == 0 ? 1 : w) * s;
                hh = Math.signum(hh == 0 ? 1 : hh) * s;
            }
            return e.withBox(fx, fy, w, hh);
        }

        private Point2D.Double[] handles(DesignElement e) {
            if (e.shape() == Shape.LINE) {
                return new Point2D.Double[] {leafScreen(e.x(), e.y()), leafScreen(e.x() + e.w(), e.y() + e.h())};
            }
            double[] b = e.bounds();
            return new Point2D.Double[] {leafScreen(b[0], b[1]), leafScreen(b[2], b[1]), leafScreen(b[2], b[3]), leafScreen(b[0], b[3])};
        }

        private int handleAt(int x, int y) {
            Point2D.Double[] hs = handles(elements.get(selected));
            for (int i = 0; i < hs.length; i++) {
                if (Math.abs(hs[i].x - x) <= HANDLE + 2 && Math.abs(hs[i].y - y) <= HANDLE + 2) return i;
            }
            return -1;
        }

        private int hit(Point2D.Double p) {
            double tol = 6 / zoom;
            for (int i = elements.size() - 1; i >= 0; i--) {
                DesignElement e = elements.get(i);
                if (e.kind() == Kind.GROOVE) {
                    if (e.region().intersects(p.x - tol, p.y - tol, 2 * tol, 2 * tol)) return i;
                } else if (e.region().contains(p.x, p.y)) {
                    return i;
                }
            }
            return -1;
        }

        private void nudge(double dx, double dy) {
            elements.set(selected, elements.get(selected).moved(dx, dy));
            commitDesign();
        }

        private void keys(KeyEvent e) {
            int code = e.getKeyCode();
            if (code == KeyEvent.VK_F) {
                fit();
                return;
            }
            if (code == KeyEvent.VK_ESCAPE) {
                creating = false;
                if (mode == Mode.DESIGN) setTool(Tool.SELECT);
                else setCTool(CTool.MOVE);
                repaint();
                return;
            }
            double st = (snap.isSelected() ? stepMm() : 1) * (e.isShiftDown() ? 10 : 1);
            double dx = code == KeyEvent.VK_LEFT ? -st : code == KeyEvent.VK_RIGHT ? st : 0;
            double dy = code == KeyEvent.VK_DOWN ? -st : code == KeyEvent.VK_UP ? st : 0;
            boolean del = code == KeyEvent.VK_DELETE || code == KeyEvent.VK_BACK_SPACE;
            if (mode == Mode.DESIGN && selected >= 0) {
                if (del) deleteSelected();
                else if (dx != 0 || dy != 0) nudge(dx, dy);
            } else if (mode == Mode.CONTOUR && selVertex >= 0) {
                Outline o = contour();
                if (del) {
                    removePoint(selVertex);
                } else if (dx != 0 || dy != 0) {
                    Vertex v = o.vertex(selVertex);
                    commitMoved(moveVertex(o, selVertex, v.x() + dx, v.y() + dy, symmetry.isSelected() && symmetric(o)));
                }
            }
        }

        // ----- Piešimas -----

        @Override
        protected void paintComponent(Graphics g0) {
            if (spec != null && needsFit) fit();
            // Tempiant kairįjį šoną kontūras perstumiamas į x = 0, todėl vaizdas pastumiamas atgal
            double saved = ox;
            ox += viewShift * zoom;
            try {
                paintScene(g0);
            } finally {
                ox = saved;
            }
        }

        private void paintScene(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setColor(BG);
            g.fillRect(0, 0, getWidth(), getHeight());
            if (spec == null) return;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            DoorSpec vs = view();
            geo = DoorGeometry.of(vs);
            AffineTransform at = at();
            Outline opening = geo.openingOutline();

            // Siena aplink angą ir grindys
            double[] ob = opening.bounds();
            double margin = 400;
            Area wall = new Area(new Rectangle2D.Double(ob[0] - margin, 0, ob[2] - ob[0] + 2 * margin, ob[3] + margin));
            wall.subtract(new Area(opening.path()));
            g.setColor(WALL);
            g.fill(at.createTransformedShape(wall));
            Point2D.Double f0 = screen(ob[0] - margin - 600, 0);
            g.setColor(FLOOR);
            g.fill(new Rectangle2D.Double(f0.x, f0.y, (ob[2] - ob[0] + 2 * margin + 1200) * zoom, 80 * zoom));
            g.setColor(Color.DARK_GRAY);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new Line2D.Double(f0.x, f0.y, f0.x + (ob[2] - ob[0] + 2 * margin + 1200) * zoom, f0.y));

            // Tinklelis
            if (snap.isSelected()) grid(g, mode == Mode.DESIGN ? leafAt().createTransformedShape(geo.leafLocal().path()) : null);

            // Stakta
            Area frame = new Area(geo.frameOutline().path());
            frame.subtract(new Area(geo.frameOffset(geo.profile()).path()));
            g.setColor(FRAME);
            g.fill(at.createTransformedShape(frame));
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1f));
            g.draw(at.createTransformedShape(frame));
            // Apvadai (priekinėje pusėje) – permatomi
            if (spec.architraves() != Architraves.NONE) {
                double rv = spec.get(Param.ARCH_REVEAL), aw = spec.get(Param.ARCH_W), p = geo.profile();
                Area arch = new Area(geo.frameOffset(p - rv - aw).path());
                arch.subtract(new Area(geo.frameOffset(p - rv).path()));
                g.setColor(new Color(0x8B, 0x5A, 0x2B, 45));
                g.fill(at.createTransformedShape(arch));
                g.setColor(new Color(0x6D4C41));
                g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(at.createTransformedShape(arch));
            }
            // Varčia
            java.awt.Shape leaf = at.createTransformedShape(geo.leafOutline().path());
            g.setColor(LEAF);
            g.fill(leaf);
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1.6f));
            g.draw(leaf);

            elements(g, mode == Mode.DESIGN);
            hardware(g); // virš elementų, kad vyrių aukščių užrašų neuždengtų stiklai ar filingai
            markIssues(g, Validator.validate(vs));
            if (mode == Mode.CONTOUR) contourOverlay(g);
            else designOverlay(g);

            rulers(g);
            g.dispose();
        }

        /**
         * Pažymi problemų vietas: dizaino elementus, kontūrą, varčią, vyrius ar rankeną – raudonai (klaida) arba
         * oranžine (įspėjimas) spalva su ženkleliu. Tikrinama gyvai, tad žymės juda kartu tempiant.
         */
        private void markIssues(Graphics2D g, List<Issue> issues) {
            List<Issue> order = new ArrayList<>(issues);
            order.sort((a, b) -> Boolean.compare(a.isError(), b.isError())); // klaidos – viršuje
            AffineTransform at = at();
            AffineTransform la = leafAt();
            for (Issue i : order) {
                Color c = i.isError() ? ERROR_C : WARN_C;
                boolean focus = focusedIssue != null && focusedIssue.equals(i);
                BasicStroke line = new BasicStroke(focus ? 5f : 3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
                Color col = new Color(c.getRed(), c.getGreen(), c.getBlue(), focus ? 230 : 170);
                g.setStroke(line);
                g.setColor(col);
                switch (i.where()) {
                    case ELEMENT -> {
                        for (int r : i.refs()) {
                            if (r >= elements.size()) continue;
                            java.awt.Shape sh = la.createTransformedShape(elements.get(r).region());
                            g.setStroke(line); // ženklelis pakeičia spalvą – atstatoma kiekvienam elementui
                            g.setColor(col);
                            g.draw(sh);
                            java.awt.Rectangle b = sh.getBounds();
                            badge(g, i, b.x + b.width, b.y);
                        }
                    }
                    case CONTOUR -> {
                        java.awt.Shape sh = at.createTransformedShape(geo.openingOutline().path());
                        g.draw(sh);
                        java.awt.Rectangle b = sh.getBounds();
                        badge(g, i, b.x + b.width, b.y);
                    }
                    case LEAF -> {
                        java.awt.Shape sh = at.createTransformedShape(geo.leafOutline().path());
                        g.draw(sh);
                        java.awt.Rectangle b = sh.getBounds();
                        badge(g, i, b.x + b.width / 2.0, b.y);
                    }
                    case HINGES -> {
                        double hx = geo.hingeEdgeX(), hw = 14;
                        Point2D.Double last = null;
                        for (double ctr : geo.hingeCenters()) {
                            Point2D.Double p = screen(geo.hingeLeft() ? hx : hx - hw, ctr + geo.hingeLen() / 2);
                            g.draw(new Rectangle2D.Double(p.x - 3, p.y - 3, hw * zoom + 6, geo.hingeLen() * zoom + 6));
                            if (last == null || p.y < last.y) last = p;
                        }
                        if (last != null) badge(g, i, geo.hingeLeft() ? last.x - 6 : last.x + hw * zoom + 6, last.y - 4);
                    }
                    case HANDLE -> {
                        Point2D.Double h = screen(geo.handleX(), geo.handleY());
                        DoorGeometry.Rect body = geo.lockBody();
                        Point2D.Double bt = screen(body.x(), body.top());
                        g.draw(new Rectangle2D.Double(bt.x - 3, bt.y - 3, body.w() * zoom + 6, body.h() * zoom + 6));
                        badge(g, i, h.x + (geo.hingeLeft() ? -1 : 1) * 30, bt.y - 4);
                    }
                    default -> {
                    }
                }
            }
        }

        /** Apvalus ženklelis „×“ (klaida) arba „!“ (įspėjimas) ties problemos vieta. */
        private void badge(Graphics2D g, Issue i, double x, double y) {
            double r = 9;
            g.setColor(i.isError() ? ERROR_C : WARN_C);
            g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (i.isError()) {
                g.draw(new Line2D.Double(x - 3.5, y - 3.5, x + 3.5, y + 3.5));
                g.draw(new Line2D.Double(x + 3.5, y - 3.5, x - 3.5, y + 3.5));
            } else {
                g.draw(new Line2D.Double(x, y - 4.5, x, y + 1));
                g.fill(new Ellipse2D.Double(x - 1.3, y + 2.8, 2.6, 2.6));
            }
        }

        private void grid(Graphics2D g, java.awt.Shape clip) {
            double st = stepMm();
            int skip = (int) Math.ceil(8 / (st * zoom));
            double s = st * skip;
            java.awt.Shape old = g.getClip();
            if (clip != null) g.clip(clip);
            g.setColor(new Color(0, 0, 0, 40));
            double mg = mountGap() - doorCenter(); // pasaulio x → x nuo durų vidurio
            double x0 = Math.floor(((RULER - ox) / zoom + mg) / s) * s, x1 = (getWidth() - ox) / zoom + mg;
            double y0 = Math.floor(((oy - getHeight()) / zoom) / s) * s, y1 = (oy - RULER) / zoom;
            if ((x1 - x0) / s * (y1 - y0) / s > 400_000) {
                g.setClip(old);
                return;
            }
            for (double x = x0; x <= x1; x += s) {
                for (double y = Math.max(0, y0); y <= y1; y += s) {
                    Point2D.Double p = screen(x - mg, y);
                    g.fillRect((int) p.x, (int) p.y, 1, 1);
                }
            }
            g.setClip(old);
        }

        private void hardware(Graphics2D g) {
            g.setColor(new Color(0x546E7A));
            double hx = geo.hingeEdgeX();
            double hw = 14;
            g.setFont(getFont().deriveFont(Font.BOLD, 11f));
            FontMetrics fm = g.getFontMetrics();
            List<Double> hc = geo.hingeCenters();
            for (int i = 0; i < hc.size(); i++) {
                double c = hc.get(i);
                Point2D.Double p = screen(geo.hingeLeft() ? hx : hx - hw, c + geo.hingeLen() / 2);
                g.setColor(i == dragHinge ? SELECT : new Color(0x546E7A));
                g.fill(new Rectangle2D.Double(p.x, p.y, hw * zoom, geo.hingeLen() * zoom));
                // Vyrio apačios aukštis nuo varčios apačios – šalia vyrio, varčios viduje
                String t = Fmt.mm(Math.round(c - geo.hingeLen() / 2 - geo.leafBottom()));
                Point2D.Double q = screen(hx, c - geo.hingeLen() / 2);
                double tx = geo.hingeLeft() ? q.x + hw * zoom + 4 : q.x - hw * zoom - 4 - fm.stringWidth(t);
                g.setColor(new Color(255, 255, 255, 210));
                g.fill(new Rectangle2D.Double(tx - 2, q.y - 12, fm.stringWidth(t) + 4, 14));
                g.setColor(i == dragHinge ? SELECT : new Color(0x37474F));
                g.drawString(t, (float) tx, (float) q.y - 1);
            }
            g.setColor(new Color(0x546E7A));
            Point2D.Double h = screen(geo.handleX(), geo.handleY());
            double r = 28 * zoom;
            g.fill(new Ellipse2D.Double(h.x - r, h.y - r, 2 * r, 2 * r));
            double dir = geo.hingeLeft() ? -1 : 1;
            g.setStroke(new BasicStroke((float) Math.max(2, 20 * zoom), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(h.x, h.y, h.x + dir * 130 * zoom, h.y));
        }

        private void elements(Graphics2D g, boolean editable) {
            AffineTransform la = leafAt();
            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            for (int i = 0; i < elements.size(); i++) {
                DesignElement e = elements.get(i);
                java.awt.Shape sh = la.createTransformedShape(e.region());
                if (e.kind() == Kind.GROOVE) {
                    g.setColor(editable ? GROOVE : new Color(0xA0, 0x28, 0x7A, 120));
                    g.fill(sh);
                } else {
                    g.setColor(e.kind() == Kind.GLASS ? GLASS_FILL : PANEL_FILL);
                    g.fill(sh);
                    g.setColor(WOOD_EDGE);
                    g.setStroke(new BasicStroke(1.2f));
                    g.draw(sh);
                }
                if (editable) {
                    double[] b = e.bounds();
                    Point2D.Double c = leafScreen((b[0] + b[2]) / 2, (b[1] + b[3]) / 2);
                    g.setColor(Color.BLACK);
                    g.drawString(String.valueOf(i + 1), (float) c.x - 4, (float) c.y + 4);
                }
            }
        }

        private void contourOverlay(Graphics2D g) {
            Outline o = contour();
            AffineTransform at = at();
            at.translate(-mountGap(), 0);
            g.setColor(EDIT);
            g.setStroke(new BasicStroke(2.2f));
            g.draw(at.createTransformedShape(o.path()));
            if (symmetry.isSelected()) {
                double w = o.vertex(1).x();
                Point2D.Double a = openScreen(w / 2, -60), b = openScreen(w / 2, o.height() + 120);
                g.setColor(new Color(0x1565C0));
                g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {12, 4, 2, 4}, 0));
                g.draw(new Line2D.Double(a, b));
            }
            // Pasirinkta kraštinė
            if (selSeg >= 0 && selSeg < o.size()) {
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(3.5f));
                Path2D.Double p = new Path2D.Double();
                for (int i = 0; i <= 40; i++) {
                    double[] q = o.seg(selSeg).point(i / 40.0);
                    Point2D.Double s = openScreen(q[0], q[1]);
                    if (i == 0) p.moveTo(s.x, s.y);
                    else p.lineTo(s.x, s.y);
                }
                g.draw(p);
            }
            // Kraštinių ilgiai
            g.setFont(getFont().deriveFont(11f));
            FontMetrics fm = g.getFontMetrics();
            for (int k = 0; k < o.size(); k++) {
                Seg s = o.seg(k);
                double[] mid = s.point(0.5);
                double[] t = s.tangent(0.5);
                // į išorę – dešinėn nuo krypties
                Point2D.Double sp = openScreen(mid[0], mid[1]);
                double nx = t[1], ny = t[0]; // ekrane y žemyn
                String txt = Fmt.mm(s.length()) + (s.arc() ? "  R" + Fmt.mm(s.radius()) : "");
                double tx = sp.x + nx * 22 - fm.stringWidth(txt) / 2.0, ty = sp.y + ny * 22 + 4;
                g.setColor(new Color(255, 255, 255, 200));
                g.fill(new Rectangle2D.Double(tx - 2, ty - 11, fm.stringWidth(txt) + 4, 14));
                g.setColor(new Color(0x0D47A1));
                g.drawString(txt, (float) tx, (float) ty);
            }
            // Kraštinių vidurio rankenėlės (lankui)
            for (int k = 2; k <= o.size() - 2; k++) {
                double[] mid = o.seg(k).point(0.5);
                Point2D.Double s = openScreen(mid[0], mid[1]);
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(s.x - HANDLE, s.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                g.setColor(k == selSeg ? SELECT : EDIT);
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Double(s.x - HANDLE, s.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
            }
            // Viršūnės
            for (int i = 0; i < o.size(); i++) {
                Point2D.Double s = openScreen(o.vertex(i).x(), o.vertex(i).y());
                boolean fixed = i == 0;
                g.setColor(i == selVertex ? SELECT : fixed ? Color.GRAY : EDIT);
                g.fill(new Rectangle2D.Double(s.x - HANDLE - 1, s.y - HANDLE - 1, 2 * HANDLE + 2, 2 * HANDLE + 2));
                g.setColor(Color.WHITE);
                g.setFont(getFont().deriveFont(Font.BOLD, 10f));
                String n = String.valueOf(i + 1);
                g.drawString(n, (float) (s.x - g.getFontMetrics().stringWidth(n) / 2.0), (float) s.y + 4);
            }
            // Bendri matmenys
            g.setFont(getFont().deriveFont(Font.BOLD, 13f));
            g.setColor(new Color(0x263238));
            g.drawString("Anga " + Fmt.mm(o.vertex(1).x()) + " × " + Fmt.mm(o.height()) + " mm", RULER + 10, RULER + 20);
        }

        private void designOverlay(Graphics2D g) {
            AffineTransform la = leafAt();
            Outline leaf = geo.leafLocal();
            // Medienos paraštė ir vidurio linija
            g.setColor(new Color(0x90, 0x98, 0xA0));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {4, 4}, 0));
            g.draw(la.createTransformedShape(leaf.offset(i -> Validator.DESIGN_EDGE).path()));
            Point2D.Double m0 = leafScreen(geo.leafW() / 2, 0), m1 = leafScreen(geo.leafW() / 2, geo.leafFullH());
            g.draw(new Line2D.Double(m0, m1));
            // Spynos zona
            DoorGeometry.Rect body = geo.lockBody();
            Point2D.Double bt = screen(body.x(), body.top());
            g.setColor(new Color(0x60, 0x60, 0x60, 60));
            g.fill(new Rectangle2D.Double(bt.x, bt.y, body.w() * zoom, body.h() * zoom));
            // Pasirinktas elementas
            if (selected >= 0 && selected < elements.size()) {
                DesignElement e = elements.get(selected);
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {5, 3}, 0));
                g.draw(la.createTransformedShape(e.region()));
                g.setStroke(new BasicStroke(1));
                for (Point2D.Double h : handles(e)) {
                    g.setColor(Color.WHITE);
                    g.fill(new Rectangle2D.Double(h.x - HANDLE, h.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                    g.setColor(SELECT);
                    g.draw(new Rectangle2D.Double(h.x - HANDLE, h.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                }
            }
            if (creating) {
                DesignElement preview = DesignElement.of(tool.kind, tool.shape, cx0, cy0, cx1 - cx0, cy1 - cy0);
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(la.createTransformedShape(preview.region()));
            }
            g.setFont(getFont().deriveFont(Font.BOLD, 13f));
            g.setColor(new Color(0x263238));
            g.drawString("Varčia " + Fmt.mm(geo.leafW()) + " × " + Fmt.mm(geo.leafFullH()) + " mm", RULER + 10, RULER + 20);
            g.setFont(getFont().deriveFont(11f));
            g.drawString("Brūkšninė linija – " + Fmt.mm(Validator.DESIGN_EDGE) + " mm paraštė iki krašto, pilka zona – spynos korpusas",
                    RULER + 10, RULER + 36);
        }

        /** Liniuotės angos koordinatėmis (mm) ir žymeklio padėtis. */
        private void rulers(Graphics2D g) {
            g.setColor(new Color(0xF7F7F7));
            g.fillRect(0, 0, getWidth(), RULER);
            g.fillRect(0, 0, RULER, getHeight());
            g.setColor(Color.GRAY);
            g.drawLine(RULER, RULER, getWidth(), RULER);
            g.drawLine(RULER, RULER, RULER, getHeight());
            double[] steps = {1, 2, 5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000};
            double major = steps[steps.length - 1];
            for (double s : steps) {
                if (s * zoom >= 60) {
                    major = s;
                    break;
                }
            }
            double minor = major / (String.valueOf((int) major).startsWith("2") ? 4 : 5);
            g.setFont(getFont().deriveFont(10f));
            double mg = mountGap() - doorCenter(); // pasaulio x → x nuo durų vidurio
            // Horizontali
            double a = Math.floor(((RULER - ox) / zoom + mg) / minor) * minor, b = (getWidth() - ox) / zoom + mg;
            for (double x = a; x <= b; x += minor) {
                double px = ox + (x - mg) * zoom;
                if (px < RULER) continue;
                boolean big = Math.abs(x / major - Math.round(x / major)) < 1e-6;
                g.setColor(Color.GRAY);
                g.drawLine((int) px, RULER - (big ? 10 : 4), (int) px, RULER);
                if (big) {
                    g.setColor(Color.DARK_GRAY);
                    g.drawString(Fmt.mm(Math.round(x)), (int) px + 2, 10);
                }
            }
            // Vertikali
            a = Math.floor(((oy - getHeight()) / zoom) / minor) * minor;
            b = (oy - RULER) / zoom;
            for (double y = a; y <= b; y += minor) {
                double py = oy - y * zoom;
                if (py < RULER) continue;
                boolean big = Math.abs(y / major - Math.round(y / major)) < 1e-6;
                g.setColor(Color.GRAY);
                g.drawLine(RULER - (big ? 10 : 4), (int) py, RULER, (int) py);
                if (big) {
                    g.setColor(Color.DARK_GRAY);
                    Graphics2D r = (Graphics2D) g.create();
                    r.rotate(-Math.PI / 2, 10, py - 2);
                    r.drawString(Fmt.mm(Math.round(y)), 10, (int) py - 2);
                    r.dispose();
                }
            }
            // Žymeklis
            if (!Double.isNaN(mouseX)) {
                g.setColor(SELECT);
                double px = ox + (mouseX - mg) * zoom, py = oy - mouseY * zoom;
                g.drawLine((int) px, 0, (int) px, RULER);
                g.drawLine(0, (int) py, RULER, (int) py);
                String t = "X " + Fmt.mm(Math.round(mouseX)) + "  Y " + Fmt.mm(Math.round(mouseY));
                g.setColor(new Color(0x263238));
                g.setFont(getFont().deriveFont(11f));
                g.drawString(t, getWidth() - g.getFontMetrics().stringWidth(t) - 10, RULER + 16);
            }
            g.setColor(new Color(0xF7F7F7));
            g.fillRect(0, 0, RULER, RULER);
        }
    }
}
