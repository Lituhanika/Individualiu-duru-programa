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
 * Atskiras didelis durų braižymo langas, valdomas pele be režimų: tempiama tai, kas po žymekliu – kontūro
 * taškas, kraštinė (perstumiama), kraštinės vidurio rankenėlė (lankas), dizaino elementas ar jo kampas, vyris.
 * Dvigubas spustelėjimas kraštinėje įterpia tašką, ant taško – pašalina; dešinys spustelėjimas – kontekstinis
 * meniu; ratukas – mastelis; vidurinis ar dešinys mygtukas (arba tarpas) tempiant – vaizdo stumdymas.
 * Stakta, varčia ir apvadai perskaičiuojami lygiagrečiai kontūrui.
 *
 * <p>Koordinatės ekrane ir liniuotėse – angos mm (x nuo angos kairiojo krašto, y nuo grindų); dizaino
 * elementų savybės – varčios mm (nuo apatinio kairiojo varčios kampo).
 */
final class DoorDesigner extends JFrame {
    /** Dizaino įrankiai: rūšis ir forma; {@code null} – pasirinkimas. */
    private enum Tool {
        SELECT("Pasirinkti\nir tempti", null, null, Icons.Kind.POINTER),
        PANEL("Filingas", Kind.PANEL, Shape.RECT, Icons.Kind.PANEL),
        PANEL_ARCH("Filingas\nsu arka", Kind.PANEL, Shape.ARCH, Icons.Kind.PANEL_ARCH),
        GLASS("Stiklas", Kind.GLASS, Shape.RECT, Icons.Kind.GLASS),
        GLASS_ARCH("Stiklas\nsu arka", Kind.GLASS, Shape.ARCH, Icons.Kind.GLASS_ARCH),
        GLASS_CIRCLE("Stiklas\napvalus", Kind.GLASS, Shape.CIRCLE, Icons.Kind.GLASS_CIRCLE),
        GROOVE_LINE("Griovelis\nlinija", Kind.GROOVE, Shape.LINE, Icons.Kind.GROOVE_LINE),
        GROOVE_RECT("Griovelis\nrėmelis", Kind.GROOVE, Shape.RECT, Icons.Kind.GROOVE_RECT),
        GROOVE_CIRCLE("Griovelis\napskritimas", Kind.GROOVE, Shape.CIRCLE, Icons.Kind.GROOVE_CIRCLE),
        // Mygtuke „Daugiau ▾“
        STRIP_H("Juosta horizontali", Kind.STRIP, Shape.RECT, Icons.Kind.STRIP_H, true),
        STRIP_V("Juosta vertikali", Kind.STRIP, Shape.RECT, Icons.Kind.STRIP_V, true),
        PROFILE_RECT("Profilis rėmelis", Kind.PROFILE, Shape.RECT, Icons.Kind.PROFILE, true),
        PROFILE_LINE("Profilis linija", Kind.PROFILE, Shape.LINE, Icons.Kind.PROFILE_LINE, true),
        INSERT_RECT("Įdėklas", Kind.INSERT, Shape.RECT, Icons.Kind.INSERT, true),
        INSERT_CIRCLE("Įdėklas apvalus", Kind.INSERT, Shape.CIRCLE, Icons.Kind.INSERT_CIRCLE, true),
        HANDLE_EXTRA("Papildoma rankena", Kind.HANDLE, Shape.RECT, Icons.Kind.HANDLE_EL, true),
        POLY("Laisva forma (taškais)", Kind.PANEL, Shape.POLY, Icons.Kind.POLY, true);

        final String label;
        final Kind kind;
        final Shape shape;
        final Icons.Kind icon;
        /** Rodomas ne įrankių juostoje, o sąraše „Daugiau ▾“. */
        final boolean more;

        Tool(String label, Kind kind, Shape shape, Icons.Kind icon) {
            this(label, kind, shape, icon, false);
        }

        Tool(String label, Kind kind, Shape shape, Icons.Kind icon, boolean more) {
            this.label = label;
            this.kind = kind;
            this.shape = shape;
            this.icon = icon;
            this.more = more;
        }

        /** Naujas šio įrankio elementas (profiliui – platesnė juosta). */
        DesignElement create(double x, double y, double w, double h) {
            DesignElement e = DesignElement.of(kind, shape, x, y, w, h);
            if (kind == Kind.PROFILE) e = e.with(kind, shape, x, y, w, h, 0, 0, 20, e.depth());
            return e;
        }

        /** Pavadinimas vienoje eilutėje (užuominoms). */
        String name1() {
            return label.replace("\n", " ");
        }
    }

    /** Objekto po pele rūšis. */
    private enum HitKind { NONE, HINGE, VERTEX, HANDLE, MID, BOARD, ELEMENT, EDGE }

    /** Karkaso lentų parametrai, keičiami braižymo lange (ir įrašomi atšaukimo istorijoje). */
    private static final Param[] BOARD_PARAMS = {Param.STILE_W, Param.TOP_RAIL, Param.MID_RAIL, Param.BOTTOM_RAIL, Param.MID_RAIL_Y};

    /** Objektas po pele: rūšis ir indeksas (taško, kraštinės, elemento, rankenėlės ar vyrio). */
    private record Hit(HitKind kind, int index) {
        static final Hit NONE = new Hit(HitKind.NONE, -1);
    }

    /** Paspaudžiamas skaičius brėžinyje: vieta ekrane, reikšmė (mm), pavadinimas ir kaip ją pritaikyti. */
    private record ValueLabel(Rectangle2D box, double value, String title, boolean allowZero,
                              java.util.function.DoubleConsumer apply) {
    }

    /** Atšaukimo taškas: viskas, ką keičia šis langas. */
    private record State(Outline contour, double w, double h, double rise, List<DesignElement> design, Construction c,
                         List<Double> hinges, double hingeCount, List<Double> boards, List<Double> params, List<Object> opts,
                         boolean frame, List<lt.duru.braizytojas.model.InnerBoard> inner, java.util.Set<lt.duru.braizytojas.model.FrameBoard> flat,
                         List<lt.duru.braizytojas.model.WindowUnit> windows) {
        static State of(DoorSpec s) {
            List<Double> b = new ArrayList<>();
            for (Param p : BOARD_PARAMS) b.add(s.get(p));
            List<Double> all = new ArrayList<>();
            for (Param p : Param.values()) all.add(s.get(p));
            return new State(s.contour(), s.get(Param.OPENING_W), s.get(Param.OPENING_H), s.get(Param.ARCH_RISE),
                    List.copyOf(s.design()), s.construction(), List.copyOf(s.hingeHeights()), s.get(Param.HINGE_COUNT),
                    List.copyOf(b), List.copyOf(all), List.of(s.leafType(), s.architraves(), s.hingeType(), s.handleType(),
                            s.lockType(), s.hingeSide(), s.threshold(), s.flatCellsCode(), s.leaves(), s.passiveHandle(),
                            s.otherDesign()), s.designFrame(), List.copyOf(s.innerBoards()),
                    java.util.Set.copyOf(s.flatBoards()), List.copyOf(s.windows()));
        }

        void apply(DoorSpec s) {
            // Durų dalių pasirinkimai ir visi parametrai (keičiami braižymo lange per „Durų dalis“)
            s.setLeafType((lt.duru.braizytojas.model.Options.LeafType) opts.get(0));
            s.setArchitraves((Architraves) opts.get(1));
            s.setHingeType((lt.duru.braizytojas.model.Options.HingeType) opts.get(2));
            s.setHandleType((lt.duru.braizytojas.model.Options.HandleType) opts.get(3));
            s.setLockType((lt.duru.braizytojas.model.Options.LockType) opts.get(4));
            s.setHingeSide((lt.duru.braizytojas.model.Options.HingeSide) opts.get(5));
            s.setThreshold((lt.duru.braizytojas.model.Options.Threshold) opts.get(6));
            s.setFlatCellsCode((String) opts.get(7));
            s.setLeaves((lt.duru.braizytojas.model.Options.Leaves) opts.get(8));
            s.setPassiveHandle((lt.duru.braizytojas.model.Options.PassiveHandle) opts.get(9));
            s.setOtherDesign((lt.duru.braizytojas.model.LeafDesign) opts.get(10));
            Param[] ps = Param.values();
            for (int i = 0; i < ps.length; i++) s.set(ps[i], params.get(i));
            for (int i = 0; i < BOARD_PARAMS.length; i++) s.set(BOARD_PARAMS[i], boards.get(i));
            s.setHingeHeights(hinges);
            if (hinges.isEmpty()) s.set(Param.HINGE_COUNT, hingeCount);
            s.setConstruction(c);
            s.setDesignFrame(frame);
            s.setInnerBoards(inner);
            s.setFlatBoards(flat);
            s.setDesign(design);
            s.setContour(null);
            s.set(Param.OPENING_W, w);
            s.set(Param.OPENING_H, h);
            s.set(Param.ARCH_RISE, rise);
            if (contour != null) s.setContour(contour);
            s.setWindows(windows); // po durų dydžio – kad langai nepasislinktų dar kartą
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
    private static final Color STRIP_FILL = new Color(0xB8895A);
    private static final Color PROFILE_FILL = new Color(0x9C6B3E);
    private static final Color INSERT_FILL = new Color(0xCFC6B4);
    private static final Color HANDLE_FILL = new Color(0x616161);
    private static final Color GROOVE = new Color(0xA0287A);
    private static final Color EDIT = new Color(0x1565C0);
    private static final Color SELECT = new Color(0xD32F2F);
    private static final Color ERROR_C = new Color(0xE53935);
    private static final Color WARN_C = new Color(0xFB8C00);
    private static final int RULER = 24;
    private static final double HANDLE = 5;

    private final Runnable onChange;
    /** Pagrindinis programos langas – į jį grįžtama mygtuku „Baigti“. */
    private final JFrame owner;
    /** Ryški antraštė, kad braižymo langas aiškiai skirtųsi nuo pagrindinio. */
    private static final Color ACCENT = new Color(0x0B5394);
    private final JLabel headerTitle = new JLabel("DURŲ BRAIŽYMAS");
    private DoorSpec spec;
    /** Pagrindinio lango projektas; dvivėrėse redaguojant pasyviąją varčią {@link #spec} – jos vaizdas. */
    private DoorSpec real;
    /** Dvivėrėse redaguojama pasyvioji varčia. */
    private boolean editPassive;
    private String baseTitle = "";
    private final JButton leafButton = ToolbarKit.button("Kita varčia", Icons.Kind.MIRROR,
            "Dvivėrės durys: redaguoti kitos varčios dizainą (arba spustelėkite ant kitos varčios)", this::switchLeaf);
    private Tool tool = Tool.SELECT;

    /** Tempiamas (dar neįrašytas) kontūras angos koordinatėmis; {@code null} – kaip specifikacijoje. */
    private Outline draft;
    /** Tempiamų vyrių padėtys (vyrio apačia nuo varčios apačios); {@code null} – kaip specifikacijoje. */
    private List<Double> draftHinges;
    private final List<DesignElement> elements = new ArrayList<>();
    private int selected = -1, selVertex = -1, selSeg = -1;
    /** Pasirinktas langas ({@code spec.windows()} indeksas) arba -1. */
    private int selWindow = -1;
    /** Tempiami (dar neįrašyti) langai arba {@code null}. */
    private List<lt.duru.braizytojas.model.WindowUnit> draftWindows;
    /** Dekoratyvinės stiklajuostės: pasirinkto lango ir pasirinktų varčios stiklų. */
    private final BarsBox wBars = new BarsBox(), eBars = new BarsBox();
    private final JSpinner wW = num(), wH = num(), wX = num(), wY = num(), wProfile = num(), wRise = num();
    private boolean winUpdating;
    /** Pasirinkto laisvo kontūro lango pasirinktas taškas arba -1. */
    private int winVert = -1;
    private final JButton wFree = new JButton("Laisvas kontūras", Icons.of(Icons.Kind.CURVE, 16)),
            wRect = new JButton("Stačiakampis", Icons.of(Icons.Kind.RESET_RECT, 16));
    private final JButton wCorner = new JButton("Pašalinti kampą ▾", Icons.of(Icons.Kind.REMOVE_POINT, 16));
    /** Papildomai pasirinkti kontūro taškai (be {@code selVertex}). */
    private final java.util.TreeSet<Integer> selVerts = new java.util.TreeSet<>();
    private final Deque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    private final Canvas canvas = new Canvas();
    /** Tinklelis ir simetrija – įjungiami mygtukai įrankių juostoje. */
    private final JToggleButton snap = ToolbarKit.toggle("Tinklelis", Icons.Kind.GRID,
            "Taškai ir elementai prisitraukia prie tinklelio (žingsnis – šalia)");
    private final JToggleButton symmetry = ToolbarKit.toggle("Simetrija", Icons.Kind.SYMMETRY,
            "Tempiant ar pridedant tašką, keičiama ir simetriška kontūro pusė");
    /** Pelės valdymo pagalbos langas (atidaromas mygtuku „Pagalba“ arba F1). */
    private javax.swing.JDialog helpDialog;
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
    private final CardLayout propCards = new CardLayout();
    private final JPanel propPanel = new CardPanel(propCards, 290);

    /**
     * Kortelių skydelis, kurio aukštis – tik rodomos kortelės (ne didžiausios), kad trumpa kortelė nebūtų slenkama
     * per tuščią vietą. {@code width} &gt; 0 – pastovus plotis.
     */
    private static final class CardPanel extends JPanel {
        private final int width;

        CardPanel(CardLayout l, int width) {
            super(l);
            this.width = width;
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            for (java.awt.Component c : getComponents()) {
                if (c.isVisible()) {
                    java.awt.Insets in = getInsets();
                    d = new Dimension(d.width, c.getPreferredSize().height + in.top + in.bottom);
                    break;
                }
            }
            return width > 0 ? new Dimension(width, d.height) : d;
        }
    }
    private final Map<Tool, JToggleButton> toolButtons = new EnumMap<>(Tool.class);
    /** Durų dalis, kurią galima pasirinkti braižymo lange; matmenys – projekto parametrai. */
    private enum Part {
        ANGA("Anga ir siena", Param.OPENING_W, Param.OPENING_H, Param.WALL, Param.ARCH_RISE),
        STAKTA("Stakta", Param.PROFILE, Param.WALL, Param.STOP_W, Param.JAMB_LIP_W, Param.JAMB_LIP_T,
                Param.THRESHOLD_H, Param.THRESHOLD_GAP, Param.THRESHOLD_REBATE, Param.THRESHOLD_STEP_GAP,
                Param.SEAL_GROOVE_W, Param.SEAL_GROOVE_D),
        VARCIA("Varčia", Param.LEAF_GAP, Param.ACTIVE_LEAF_W, Param.LEAF_T, Param.GAP_SIDE, Param.GAP_TOP,
                Param.GAP_FLOOR, Param.SEAL_GAP, Param.LIP_T, Param.PANEL_T, Param.BOARD_BEVEL),
        APVADAI("Apvadai", Param.ARCH_W),
        FURNITURA("Furnitūra", Param.HANDLE_H, Param.LOCK_BACKSET, Param.LOCK_OFFSET, Param.HINGE_COUNT, Param.HINGE_LEN,
                Param.HINGE_TOP, Param.HINGE_BOTTOM);

        final String title;
        final Param[] params;

        Part(String title, Param... params) {
            this.title = title;
            this.params = params;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    /** Pasirinkta durų dalis (null – nėra). */
    private Part part;
    private final CardLayout partLayout = new CardLayout();
    private final JPanel partInner = new CardPanel(partLayout, 0);
    private final JComboBox<Part> partCombo = new JComboBox<>(Part.values());
    /** Dalių laukų atnaujinimas iš projekto. */
    private final List<Runnable> partLoaders = new ArrayList<>();
    private boolean partUpdating;

    /** Kiti kartu pasirinkti elementai (be {@link #selected}, kuris rodomas skydelyje). */
    private final java.util.TreeSet<Integer> multi = new java.util.TreeSet<>();
    /** Nukopijuoti elementai (Ctrl+C) ir kiek kartų jau įklijuota. */
    private final List<DesignElement> clipboard = new ArrayList<>();
    private int pasteCount;
    /** Pasirinktų elementų skaičius skydelyje. */
    private final JLabel selInfo = new JLabel(" ");
    private JButton variantsButton;
    private JButton bgButton;
    /** Fono keitimas pele: tempimas ir dydis ratuku. */
    private boolean bgEdit;
    /** Fono kalibravimas: 0 – ne, 1 – laukiama pirmo taško, 2 – antro. */
    private int bgCalib;
    private Point2D.Double bgP1;
    private java.awt.image.BufferedImage bgImage;
    private String bgImagePath;
    /** Mygtukas „Daugiau ▾“ – papildomi elementai. */
    private JToggleButton moreButton;
    /** Rodoma savybių ir veiksmų kortelė: „CONTOUR“ arba „DESIGN“ (pasirinktas elementas). */
    private String card = "";

    // Kontūro savybės
    private boolean updating;
    private final JSpinner vX = num(), vY = num(), sRise = num();
    private final JComboBox<String> sType = new JComboBox<>(new String[] {"Tiesi", "Lenkta (lankas)"});
    private final JLabel sInfo = new JLabel(" "), dims = new JLabel(" ");
    private final JPanel vertexBox = box("Pasirinktas taškas"), segBox = box("Pasirinkta kraštinė");

    // Dizaino elemento savybės
    private final JComboBox<Kind> pKind = new JComboBox<>(Kind.values());
    private final JComboBox<Shape> pShape = new JComboBox<>(java.util.Arrays.stream(Shape.values())
            .filter(sh -> sh != Shape.PATH).toArray(Shape[]::new));
    private final JSpinner pX = num(), pY = num(), pW = num(), pH = num(), pR = num(), pRise = num(), pTool = num(),
            pDepth = num();
    private final JPanel elemBox = box("Pasirinktas elementas");
    // Papildomos elemento savybės
    /** Teksto laukai laužo ilgą tekstą į kelias eilutes ir aukštėja (kaip pagrindinio lango spaude). */
    private final javax.swing.JTextArea pName = wrapField(), pMat = wrapField();
    private final JSpinner pAngle = num(), pThick = num(), pStroke = num(), pBeadW = num(), pBeadH = num();
    private final JButton pColor = new JButton(" ");
    private final JButton pColorReset = new JButton("Pagal rūšį");
    private final JCheckBox pLocked = new JCheckBox("Užrakinta (pele nejudinama)");
    /** Pasirinktos vidinės lentos ({@code spec.innerBoards()} indeksai; tik laisvame dizaine). */
    private final java.util.TreeSet<Integer> selBoards = new java.util.TreeSet<>();
    private final JPanel boardBox = box("Pasirinktos lentos");
    private final JLabel bInfo = new JLabel(" ");
    private final JSpinner bW = new JSpinner(new SpinnerNumberModel(100.0, lt.duru.braizytojas.model.InnerBoard.MIN_W, lt.duru.braizytojas.model.InnerBoard.MAX_W, 1.0));
    private final JCheckBox bBevel = new JCheckBox("Su nuožulnumu prie užpildo");
    /** Skydelyje parodytos lentų reikšmės – keičiama tik tai, ką vartotojas pakeitė. */
    private double bWShown;
    private boolean bBevelShown;
    /** Pasirinkta elemento spalva (0xRRGGBB) arba −1 – pagal rūšį. */
    private int pColorValue = -1;

    /** @param onChange projektas pakeistas (perskaičiuoti brėžinius ir atnaujinti parametrų formą) */
    DoorDesigner(JFrame owner, Runnable onChange) {
        super("Durų braižymas");
        this.onChange = onChange;
        this.owner = owner;
        setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        if (owner != null) setIconImages(owner.getIconImages());

        // 1 eilutė: pasirinkimas ir elementų braižymas, atšaukimas ir mastelis (dideli mygtukai su piktogramomis)
        JToolBar main = ToolbarKit.bar();
        main.add(designTools());
        main.add(ToolbarKit.gap());
        // Braižymo nustatymai: tinklelis su žingsniu ir simetrija
        snap.setSelected(true);
        snap.setFocusable(false);
        snap.addActionListener(e -> {
            step.setEnabled(snap.isSelected());
            canvas.repaint();
        });
        main.add(snap);
        JPanel stepBox = new JPanel();
        stepBox.setOpaque(false);
        stepBox.setLayout(new BoxLayout(stepBox, BoxLayout.Y_AXIS));
        JLabel stepLabel = new JLabel("žingsnis, mm");
        stepLabel.setFont(stepLabel.getFont().deriveFont(11f));
        stepLabel.setAlignmentX(CENTER_ALIGNMENT);
        step.setToolTipText("Tinklelio žingsnis, mm");
        step.setPreferredSize(new Dimension(64, step.getPreferredSize().height));
        step.setMaximumSize(step.getPreferredSize());
        step.setAlignmentX(CENTER_ALIGNMENT);
        step.addChangeListener(e -> canvas.repaint());
        stepBox.add(javax.swing.Box.createVerticalGlue());
        stepBox.add(step);
        stepBox.add(javax.swing.Box.createVerticalStrut(3));
        stepBox.add(stepLabel);
        stepBox.add(javax.swing.Box.createVerticalGlue());
        stepBox.setMaximumSize(new Dimension(80, 80));
        main.add(stepBox);
        main.add(javax.swing.Box.createHorizontalStrut(6));
        symmetry.setSelected(true);
        symmetry.setFocusable(false);
        symmetry.addActionListener(e -> canvas.repaint());
        main.add(symmetry);
        leafButton.setFocusable(false);
        leafButton.setVisible(false);
        main.add(leafButton);
        main.add(ToolbarKit.gap());
        main.add(javax.swing.Box.createHorizontalGlue());
        main.add(ToolbarKit.button("Atšaukti", Icons.Kind.UNDO, "Atšaukti paskutinį pakeitimą (Ctrl+Z)", this::undo));
        main.add(ToolbarKit.button("Grąžinti", Icons.Kind.REDO, "Grąžinti atšauktą pakeitimą (Ctrl+Y)", this::redo));
        main.add(ToolbarKit.gap());
        main.add(ToolbarKit.button("Nutolinti", Icons.Kind.ZOOM_OUT, "Nutolinti (pelės ratukas)",
                () -> canvas.zoomAt(1 / 1.25, canvas.getWidth() / 2.0, canvas.getHeight() / 2.0)));
        main.add(ToolbarKit.button("Visas\nvaizdas", Icons.Kind.FIT, "Rodyti visas duris (F)", canvas::fit));
        main.add(ToolbarKit.button("Priartinti", Icons.Kind.ZOOM_IN, "Priartinti (pelės ratukas)",
                () -> canvas.zoomAt(1.25, canvas.getWidth() / 2.0, canvas.getHeight() / 2.0)));
        main.add(ToolbarKit.gap());
        bgButton = ToolbarKit.button("Fonas", Icons.Kind.BACKGROUND,
                "Kliento eskizas ar nuotrauka po brėžiniu: įkelti, pritaikyti, kalibruoti mastelį", () -> showBackgroundMenu(bgButton));
        main.add(bgButton);
        main.add(ToolbarKit.button("Ornamentas", Icons.Kind.ORNAMENT,
                "Įkelti ornamentą (raštą) iš DXF ar SVG failo – frezuojamas griovelis", this::importOrnament));
        main.add(ToolbarKit.button("Katalogas", Icons.Kind.CATALOG,
                "Dizainų katalogas: įrašyti dabartinį dizainą, pritaikyti katalogo dizainą šioms durims", this::showCatalog));
        main.add(ToolbarKit.gap());
        variantsButton = ToolbarKit.button("Variantai", Icons.Kind.VARIANTS,
                "Dizaino variantai: išsaugoti dabartinį, palyginti, įkelti kitą", () -> showVariants(variantsButton));
        main.add(variantsButton);
        main.add(ToolbarKit.gap());
        main.add(ToolbarKit.button("Pagalba", Icons.Kind.HELP, "Kaip braižyti pele (F1)", this::showHelp));

        JPanel north = new JPanel();
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[] {main}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            north.add(c);
        }

        propPanel.add(contourProps(), "CONTOUR");
        propPanel.add(designProps(), "DESIGN");
        propPanel.add(partProps(), "PART");
        propPanel.add(windowProps(), "WINDOW");

        JPanel south = new JPanel(new BorderLayout());
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        issuesLabel.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        south.add(status, BorderLayout.CENTER);
        south.add(issuesLabel, BorderLayout.EAST);

        // Antraštė virš įrankių: kur esame ir kaip grįžti
        JPanel top = new JPanel(new BorderLayout());
        top.add(header(), BorderLayout.NORTH);
        top.add(north, BorderLayout.CENTER);
        getContentPane().add(top, BorderLayout.NORTH);
        // Visas langas apvedamas antraštės spalva
        ((JComponent) getContentPane()).setBorder(BorderFactory.createMatteBorder(0, 4, 4, 4, ACCENT));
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
        key(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), "help", this::showHelp);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_C, mask), "copy", this::copySelection);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_V, mask), "paste", this::paste);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_D, mask), "duplicate", this::duplicate);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_A, mask), "selectAll", this::selectAll);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_G, mask), "group", this::group);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_G, mask | InputEvent.SHIFT_DOWN_MASK), "ungroup", this::ungroup);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_L, mask), "lock", this::toggleLock);

        setSize(1400, 900);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(owner);
        showCard();
    }

    /**
     * Spalvota antraštė: „DURŲ BRAIŽYMAS – VD1“, paaiškinimas ir didelis mygtukas grįžti į pagrindinį langą.
     * Pakeitimai įrašomi į projektą iš karto, todėl „Baigti“ tik uždaro langą.
     */
    private JPanel header() {
        JPanel h = new JPanel(new BorderLayout(16, 0));
        h.setBackground(ACCENT);
        h.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 10));
        JLabel icon = new JLabel(Icons.of(Icons.Kind.DRAW, 32));
        h.add(icon, BorderLayout.WEST);
        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        headerTitle.setForeground(Color.WHITE);
        headerTitle.setFont(headerTitle.getFont().deriveFont(Font.BOLD, 20f));
        JLabel sub = new JLabel("Atskiras braižymo langas. Pakeitimai iš karto įrašomi į projektą ir matomi brėžiniuose; "
                + "Ctrl+Z – atšaukti.");
        sub.setForeground(new Color(0xD6E4F5));
        sub.setFont(sub.getFont().deriveFont(12.5f));
        texts.add(headerTitle);
        texts.add(sub);
        h.add(texts, BorderLayout.CENTER);
        JButton done = new JButton("Baigti ir grįžti į projektą", new CheckIcon());
        done.setFont(done.getFont().deriveFont(Font.BOLD, 14f));
        done.setForeground(ACCENT);
        done.setBackground(Color.WHITE);
        done.setFocusPainted(false);
        done.setIconTextGap(8);
        done.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.WHITE, 1),
                BorderFactory.createEmptyBorder(8, 16, 8, 18)));
        done.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        done.setToolTipText("Uždaryti braižymo langą ir grįžti į pagrindinį programos langą (pakeitimai jau įrašyti)");
        done.addActionListener(e -> finish());
        JPanel right = new JPanel(new java.awt.GridBagLayout());
        right.setOpaque(false);
        right.add(done);
        h.add(right, BorderLayout.EAST);
        return h;
    }

    /** Pelės valdymo pagalba atskirame (nemodaliniame) lange – galima laikyti atidarytą braižant. */
    private void showHelp() {
        if (helpDialog == null) {
            helpDialog = new javax.swing.JDialog(this, "Pagalba – kaip braižyti pele", false);
            String row = "<tr><td style='padding:4px 12px 4px 0; vertical-align:top; white-space:nowrap'><b>%s</b></td>"
                    + "<td style='padding:4px 0'>%s</td></tr>";
            StringBuilder h = new StringBuilder("<html><body style='font-family:sans-serif; font-size:11px; width:560px'>"
                    + "<h2 style='margin:0 0 6px 0; color:#0B5394'>Kaip braižyti pele</h2>"
                    + "<p style='margin:0 0 8px 0'>Užvedus pelę objektas paryškinamas oranžine spalva, o žymeklis parodo, "
                    + "ką galima daryti. Pakeitimai iš karto įrašomi į projektą; Ctrl+Z – atšaukti.</p><table>");
            String[][] rows = {
                {"Kairio mygtuko tempimas", "Tempiamas objektas po pele: kontūro taškas, kraštinė (perstumiama lygiagrečiai – "
                    + "šonas keičia plotį, viršus – aukštį), kraštinės vidurio ○ (lankas), elementas, jo kampas (dydis), vyris"},
                {"Dvigubas spustelėjimas", "Kraštinėje – naujas taškas; ant taško – pašalinti; ant elemento – jo matmenų laukai"},
                {"Spustelėjimas ant skaičiaus", "Jo vietoje atsiranda laukas: įrašykite reikšmę ir Enter (Esc – atšaukti). "
                    + "Kraštinių ilgiai, spinduliai, vyrių aukščiai, elemento atstumai iki varčios kraštų, plotis ir aukštis"},
                {"Dešinys spustelėjimas", "Meniu pagal objektą: taškas (šalinti), kraštinė (tiesi / lenkta, įterpti tašką, "
                    + "stačiakampė forma), elementas (kopijuoti, veidrodiškai, centruoti, šalinti), vyris (pridėti, pašalinti, "
                    + "tolygiai); tuščia vieta – „Pridėti čia“, stačiakampė forma, pašalinti visus elementus"},
                {"Karkaso lentos", "Tempkite statramsčio ar skersinio kraštą – keičiamas plotis; "
                    + "vidurinį skersinį tempkite visą – jis perkeliamas (rankena lieka vietoje). Lentų pločiai – spaudžiami skaičiai. "
                    + "Lentos lieka įdėjus elementus ir seka kontūrą. Dešiniu spustelėjimu ant varčios – įdėti horizontalią ar "
                    + "vertikalią vidinę lentą (kiek reikia), ant lentos – išimti ar pasirinkti „Su nuožulnumu“; „Nuožulnumo plotis…“; "
                    + "„Lentų išdėstymas“ – centruoti lentą ar grupę, vienodi tarpai. "
                    + "Lauke tarp lentų – „Užpildyti šį lauką“: tikslaus dydžio stiklo paketas, stiklas ar filingas – jis seka lentas"},
                {"Elemento braižymas", "Pasirinkite elementą įrankių juostoje ir tempkite ant varčios (Esc – baigti)"},
                {"Elemento dydis ir sukimas", "Pasirinkto elemento kampų kvadratėliai keičia dydį, kraštinių vidurio – tik "
                    + "plotį ar aukštį (priešinga pusė lieka vietoje). Apskritimas virš elemento – sukti: kampas kas 1°, su Shift "
                    + "– kas 15°, prie 0°, 45°, 90° prisitraukia. Pasuktą elementą irgi galima tempti už kampų ir kraštinių"},
                {"Fonas", "Mygtukas „Fonas“: kliento eskizas ar nuotrauka po brėžiniu – įkelti, tempti ir keisti dydį ratuku, "
                    + "kalibruoti pagal du taškus (tikras atstumas), permatomumas; brėžiniuose nerodomas"},
                {"Prisitraukimas", "Tempiamo elemento kraštai ir vidurys, o keičiant dydį – tempiamas kraštas prisitraukia prie "
                    + "kitų elementų, lentų ir varčios kraštų bei vidurio (rodoma rausva kreipiamoji); lentos su nuožulnumu – "
                    + "ir prie nuožulnumo vidinės linijos; laikant Alt – laisvai"},
                {"Ornamentas", "Mygtukas „Ornamentas“: raštas iš DXF ar SVG failo įdedamas kaip frezuojamas griovelis "
                    + "(DXF – tikro dydžio, jei telpa; SVG – sutalpinamas); toliau tempiamas, keičiamas dydis, pasukamas"},
                {"Katalogas", "Mygtukas „Katalogas“: įrašyti dabartinį dizainą į katalogą ir pritaikyti katalogo dizainą "
                    + "šioms durims – elementai prisitaiko prie durų dydžio, laukų užpildai užpildo naujus laukus (Ctrl+Z – atšaukti)"},
                {"Variantai", "Mygtukas „Variantai“: išsaugoti dabartinį dizainą (kontūrą, konstrukciją ir elementus), "
                    + "palyginti variantus šalia vienas kito ir įkelti kitą (Ctrl+Z grąžina ankstesnį). Variantai įrašomi projekte"},
                {"Durų dalys", "Spustelėkite staktą, apvadą ar rankeną (dvigubai – tuščią varčios vietą) arba mygtukus "
                    + "„Durų dalys“ dešinėje: rodomi jų matmenys ir parinktys (varčios tipas, apvadai, vyriai, rankena, spyna). "
                    + "Jie susieti su projekto parametrais – keičiasi ir brėžiniai, detalės, kaina"},
                {"Keli elementai", "Shift arba Ctrl + spustelėjimas – pridėti ar išimti; tempimas tuščioje vietoje – rėmelis "
                    + "(pasirenkami visiškai patekę elementai); Ctrl+A – visi. Pasirinkti tempiami, stumiami rodyklėmis ir "
                    + "šalinami kartu. Ctrl+G – grupuoti (spustelėjus vieną pasirenkama visa grupė), Ctrl+Shift+G – išgrupuoti, "
                    + "Ctrl+L – užrakinti / atrakinti"},
                {"Kopijavimas", "Ctrl+C – kopijuoti, Ctrl+V – įklijuoti (kiekvienas įklijavimas pastumiamas), Ctrl+D – dubliuoti"},
                {"Lygiavimas ir tarpai", "Skydelyje „Išdėstymas“ arba dešinio spustelėjimo meniu „Lygiuoti“: keli elementai "
                    + "lygiuojami tarpusavyje, vienas – pagal varčią; „Tarpai“ – vienodi tarpai tarp 3 ir daugiau elementų. "
                    + "Pasirinkus elementą rodomi atstumai iki gretimų elementų (spustelėkite skaičių – įvesti tikslų)"},
                {"Daugiau ▾", "Juostos, dekoratyviniai profiliai (rėmelis ar linija), įdėklai (frezuojama kišenė), "
                    + "papildomos rankenos ir laisva forma. Juostos ir profiliai įtraukiami į detalių sąrašą ir kainą"},
                {"Dekoratyvinės stiklajuostės", "Pasirinkite stiklą ar langą ir dešinėje įveskite langelių skaičių. Juostelę galima "
                    + "tempti pele, spustelėjus atstumą – įvesti tikslų, rodyklėmis – pastumti, Delete – pašalinti; dešinys "
                    + "spustelėjimas ant stiklo – pridėti juostelę čia ar grąžinti vienodus langelius"},
                {"Laisva forma", "Spauskite taškus ant varčios; dvigubas spustelėjimas arba Enter – baigti, Backspace – "
                    + "atšaukti paskutinį tašką, Esc – nutraukti. Pasirinktos formos kiekvieną tašką galima tempti; "
                    + "bet kurį elementą dešinėje galima paversti „Laisva forma“"},
                {"Ratukas", "Mastelis ties žymekliu"},
                {"Vaizdo stumdymas", "Vidurinio arba dešinio mygtuko tempimas, arba tarpas + kairysis mygtukas (durys visada lieka matomos)"},
                {"Klavišai", "F – visas vaizdas; Esc – nuimti pasirinkimą; Delete – šalinti; rodyklės – pastumti "
                    + "(Shift – 10 kartų toliau); Ctrl+Z / Ctrl+Y – atšaukti / grąžinti; F1 – ši pagalba"},
                {"Tinklelis ir simetrija", "Mygtukai įrankių juostoje: tinklelis (su žingsniu) – taškai prisitraukia; "
                    + "simetrija – keičiama ir kita kontūro pusė"},
            };
            for (String[] r : rows) h.append(String.format(row, r[0], r[1]));
            h.append("</table></body></html>");
            JLabel text = new JLabel(h.toString());
            text.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
            JButton close = new JButton("Uždaryti");
            close.addActionListener(e -> helpDialog.setVisible(false));
            JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            south.add(close);
            // Su slinkties juosta – aprašas ilgesnis už ekraną
            JPanel holder = new JPanel(new BorderLayout());
            holder.setBackground(Color.WHITE);
            holder.add(text, BorderLayout.NORTH);
            javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(holder,
                    javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.getVerticalScrollBar().setUnitIncrement(16);
            scroll.setBorder(null);
            helpDialog.getContentPane().add(scroll, BorderLayout.CENTER);
            helpDialog.getContentPane().add(south, BorderLayout.SOUTH);
            helpDialog.getRootPane().registerKeyboardAction(e -> helpDialog.setVisible(false),
                    KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
            helpDialog.pack();
            java.awt.Rectangle scr = getGraphicsConfiguration().getBounds();
            int maxH = (int) (scr.height * 0.8);
            if (helpDialog.getHeight() > maxH) helpDialog.setSize(helpDialog.getWidth() + scroll.getVerticalScrollBar().getPreferredSize().width, maxH);
            helpDialog.setResizable(true);
            helpDialog.setLocationRelativeTo(this);
        }
        helpDialog.setVisible(true);
        helpDialog.toFront();
    }

    /** Uždaro braižymo langą ir parodo pagrindinį. */
    private void finish() {
        setVisible(false);
        if (owner != null) {
            if ((owner.getExtendedState() & JFrame.ICONIFIED) != 0) owner.setExtendedState(owner.getExtendedState() & ~JFrame.ICONIFIED);
            owner.toFront();
            owner.requestFocus();
        }
    }

    @Override
    public void setTitle(String title) {
        baseTitle = title;
        // Antraštėje – tas pats pavadinimas didelėmis raidėmis (pvz., „DURŲ BRAIŽYMAS – VD1“), dvivėrėse – ir varčia
        updateTitle();
    }

    /** Žalia varnelė mygtukui „Baigti“. */
    private static final class CheckIcon implements javax.swing.Icon {
        @Override
        public void paintIcon(java.awt.Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(x, y);
            g.setColor(new Color(0x2E7D32));
            g.fill(new Ellipse2D.Double(0, 0, 20, 20));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(5.5, 10.5, 8.8, 14));
            g.draw(new Line2D.Double(8.8, 14, 15, 6.5));
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return 20;
        }

        @Override
        public int getIconHeight() {
            return 20;
        }
    }

    // ---------- Įrankių juostos ----------

    /** Didelių įrankių perjungiklių grupė. */
    private static JPanel row() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        return p;
    }

    private JPanel designTools() {
        JPanel p = row();
        ButtonGroup g = new ButtonGroup();
        for (Tool t : Tool.values()) {
            if (t.more) continue;
            JToggleButton b = ToolbarKit.toggle(t.label, t.icon,
                    t == Tool.SELECT ? "Pasirinkti ir tempti: kontūro taškus ir kraštines, elementus, vyrius (Esc)"
                            : "Tempkite ant varčios: " + t.name1().toLowerCase() + " (arba dešinys spustelėjimas – „Pridėti čia“)");
            b.setSelected(t == Tool.SELECT);
            b.addActionListener(e -> setTool(t));
            g.add(b);
            p.add(b);
            toolButtons.put(t, b);
            if (t == Tool.SELECT || t == Tool.PANEL_ARCH || t == Tool.GLASS_CIRCLE) p.add(ToolbarKit.gap());
        }
        p.add(ToolbarKit.gap());
        moreButton = ToolbarKit.toggle("Daugiau\n▾", Icons.Kind.MORE,
                "Juostos, dekoratyviniai profiliai, įdėklai, papildomos rankenos, laisva forma");
        g.add(moreButton);
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        for (Tool t : Tool.values()) {
            if (!t.more) continue;
            if (t == Tool.POLY || t == Tool.HANDLE_EXTRA || t == Tool.INSERT_RECT || t == Tool.PROFILE_RECT) menu.addSeparator();
            javax.swing.JMenuItem it = new javax.swing.JMenuItem(t.label, Icons.of(t.icon, 20));
            it.addActionListener(ev -> setTool(t));
            menu.add(it);
        }
        menu.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                // Nieko nepasirinkus – lieka buvęs įrankis
                javax.swing.SwingUtilities.invokeLater(() -> toolButtons.getOrDefault(tool, moreButton).setSelected(true));
            }

            @Override
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
            }
        });
        moreButton.addActionListener(e -> menu.show(moreButton, 0, moreButton.getHeight()));
        p.add(moreButton);
        p.add(ToolbarKit.gap());
        // Langai šalia durų – kaladėlės su savo stakta
        javax.swing.JPopupMenu wm = new javax.swing.JPopupMenu();
        String[] names = {"Viršduris (virš durų)", "Šoninis langas kairėje", "Šoninis langas dešinėje"};
        for (int i = 0; i < names.length; i++) {
            int side = i;
            javax.swing.JMenuItem it = new javax.swing.JMenuItem(names[i]);
            it.addActionListener(ev -> addWindow(side));
            wm.add(it);
        }
        JButton[] wb = new JButton[1];
        wb[0] = ToolbarKit.button("Langas\n▾", Icons.Kind.GLASS,
                "Pridėti langą šalia durų: viršdurį ar šoninį (kiekvienas su savo stakta). Tempkite jį pele, kraštus – dydžiui",
                () -> wm.show(wb[0], 0, wb[0].getHeight()));
        p.add(wb[0]);
        return p;
    }

    // ----- Langai šalia durų -----

    private JPanel windowProps() {
        JPanel box = box("Langas");
        rows(box, new Object[][] {{"Plotis", wW}, {"Aukštis", wH}, {"X nuo durų staktos kairės", wX}, {"Y nuo grindų", wY},
            {"Staktos profilio plotis", wProfile}, {"Arkos pakilimas (0 – stačiakampis)", wRise}});
        JButton del = new JButton("Šalinti langą", Icons.of(Icons.Kind.DELETE, 16));
        del.addActionListener(e -> deleteSelected());
        wFree.setToolTipText("Lango forma keičiama kaip durų kontūras: taškai, lenktos kraštinės");
        wFree.addActionListener(e -> windowToFree());
        wRect.setToolTipText("Grąžinti stačiakampį langą (pagal dabartinius gabaritus)");
        wRect.addActionListener(e -> windowToRect());
        wCorner.setToolTipText("Pašalinti vieną lango kampą – gretimi kampai sujungiami įstriža kraštine");
        wCorner.addActionListener(e -> {
            if (spec == null || selWindow < 0 || selWindow >= spec.windows().size()) return;
            cornerMenu(selWindow).getPopupMenu().show(wCorner, 0, wCorner.getHeight());
        });
        JPanel shapeRow = new JPanel(new java.awt.GridLayout(1, 2, 4, 0));
        shapeRow.add(wFree);
        shapeRow.add(wRect);
        JLabel note = new JLabel("<html><body style='width:195px; color:#555'>Langą galima tempti pele – jis prisitraukia prie "
                + "durų ir kitų langų kraštų; kraštus tempiant keičiamas dydis. Delete – šalinti.<br><br>Laisvo kontūro lange: "
                + "tempkite taškus; kraštinės vidurio rutuliuką – lenkti; dukart ant kraštinės – naujas taškas, ant taško – "
                + "šalinti; Delete – šalinti pasirinktą tašką.</body></html>");
        note.setFont(note.getFont().deriveFont(11f));
        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[] {box, wBars, shapeRow, wCorner, del, note}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            stack.add(c);
        }
        wBars.onChange = this::applyWindowBars;
        for (JSpinner s : new JSpinner[] {wW, wH, wX, wY, wProfile, wRise}) s.addChangeListener(e -> applyWindowProps());
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(stack, BorderLayout.NORTH);
        return wrap;
    }

    private void loadWindowProps() {
        if (spec == null || selWindow < 0 || selWindow >= spec.windows().size()) return;
        lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(selWindow);
        winUpdating = true;
        wW.setValue(u.w());
        wH.setValue(u.h());
        wX.setValue(u.x());
        wY.setValue(u.y());
        wProfile.setValue(u.profile());
        wRise.setValue(u.rise());
        wRise.setEnabled(!u.free());
        wFree.setEnabled(!u.free());
        wRect.setEnabled(u.shaped());
        wCorner.setEnabled(hasRemovableCorner(u));
        wBars.load(u.bars());
        winUpdating = false;
    }

    /** Pasirinktas langas tampa laisvo kontūro (taškai redaguojami). */
    private void windowToFree() {
        if (spec == null || selWindow < 0 || selWindow >= spec.windows().size()) return;
        lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(selWindow);
        if (u.free()) return;
        setWindow(selWindow, u.toFree());
        loadWindowProps();
        hint("Laisvas kontūras: tempkite taškus, kraštinės vidurio rutuliuką – lenkti, dukart ant kraštinės – naujas taškas.");
    }

    private static boolean hasRemovableCorner(lt.duru.braizytojas.model.WindowUnit u) {
        for (int c = 0; c < lt.duru.braizytojas.model.WindowUnit.CORNERS.size(); c++) if (u.withoutCorner(c) != null) return true;
        return false;
    }

    /** Pasirinkimas, kurį lango kampą pašalinti (tik esami kampai). */
    private javax.swing.JMenu cornerMenu(int wi) {
        javax.swing.JMenu m = new javax.swing.JMenu("Pašalinti kampą");
        m.setIcon(Icons.of(Icons.Kind.REMOVE_POINT, 16));
        lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(wi);
        for (int c = 0; c < lt.duru.braizytojas.model.WindowUnit.CORNERS.size(); c++) {
            int corner = c;
            javax.swing.JMenuItem it = new javax.swing.JMenuItem(lt.duru.braizytojas.model.WindowUnit.CORNERS.get(c));
            it.setEnabled(u.withoutCorner(c) != null);
            it.addActionListener(e -> removeWindowCorner(wi, corner));
            m.add(it);
        }
        m.setEnabled(hasRemovableCorner(u));
        return m;
    }

    /** Pašalina lango kampą; langas tampa laisvo kontūro, todėl įstrižainę galima toliau tempti. */
    private void removeWindowCorner(int wi, int corner) {
        lt.duru.braizytojas.model.WindowUnit r = spec.windows().get(wi).withoutCorner(corner);
        if (r == null) return;
        winVert = -1;
        setWindow(wi, r);
        loadWindowProps();
        hint("Kampas pašalintas. Taškus galima tempti, „Stačiakampis“ grąžina visus kampus.");
    }

    /** Pasirinktas langas – vėl stačiakampis (dabartinių gabaritų). */
    private void windowToRect() {
        if (spec == null || selWindow < 0 || selWindow >= spec.windows().size()) return;
        lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(selWindow);
        lt.duru.braizytojas.model.WindowUnit r = new lt.duru.braizytojas.model.WindowUnit(u.x(), u.y(), u.w(), u.h(), 0, u.profile(), null, u.bars());
        if (!placeable(spec, selWindow, r)) {
            hint("Stačiakampis langas persidengtų su durimis ar kitu langu.");
            return;
        }
        winVert = -1;
        setWindow(selWindow, r);
        loadWindowProps();
    }

    private void applyWindowBars(lt.duru.braizytojas.model.GlassBars b) {
        if (spec == null || selWindow < 0 || selWindow >= spec.windows().size()) return;
        lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(selWindow);
        if (u.bars().equals(b)) return;
        setWindow(selWindow, u.withBars(b));
        loadWindowProps();
    }

    /** Dekoratyvinės stiklajuostės visiems pasirinktiems stiklams. */
    private void applyElementBars(lt.duru.braizytojas.model.GlassBars b) {
        boolean changed = false;
        for (int i : selection()) {
            DesignElement e = elements.get(i);
            if (e.kind() != Kind.GLASS || e.attrs().bars().equals(b)) continue;
            elements.set(i, e.withAttrs(e.attrs().withBars(b)));
            changed = true;
        }
        if (changed) commitDesign();
    }

    /** Dešinio spustelėjimo meniu: dažniausi langelių išdėstymai (pločiu × aukščiu). */
    private static javax.swing.JMenu barsMenu(lt.duru.braizytojas.model.GlassBars now,
                                              java.util.function.Consumer<lt.duru.braizytojas.model.GlassBars> apply) {
        javax.swing.JMenu m = new javax.swing.JMenu("Dekoratyvinės stiklajuostės");
        int[][] grids = {{1, 1}, {1, 2}, {1, 3}, {2, 1}, {2, 2}, {2, 3}, {2, 4}, {3, 3}, {3, 4}, {3, 5}};
        for (int[] gr : grids) {
            javax.swing.JRadioButtonMenuItem it = new javax.swing.JRadioButtonMenuItem(
                    gr[0] == 1 && gr[1] == 1 ? "Be juostelių" : gr[0] + " × " + gr[1] + " langeliai",
                    now.cols() == gr[0] && now.rows() == gr[1] && !now.custom());
            it.addActionListener(e -> apply.accept(now.withGrid(gr[0], gr[1]).equalized()));
            m.add(it);
        }
        return m;
    }

    /** Dekoratyvinių stiklajuosčių laukai: langeliai pločiu ir aukščiu, juostelės plotis, storis ir pusės. */
    private static final class BarsBox extends JPanel {
        private final JSpinner cols = count(), rows = count(), width = DoorDesigner.num(), thick = DoorDesigner.num();
        private final javax.swing.JCheckBox both = new javax.swing.JCheckBox("Abiejose stiklo pusėse");
        private final JButton equal = new JButton("Vienodi langeliai");
        private lt.duru.braizytojas.model.GlassBars current = lt.duru.braizytojas.model.GlassBars.NONE;
        private boolean loading;
        java.util.function.Consumer<lt.duru.braizytojas.model.GlassBars> onChange = b -> { };

        BarsBox() {
            super(new GridBagLayout());
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder("Dekoratyvinės stiklajuostės"),
                    BorderFactory.createEmptyBorder(2, 4, 4, 4)));
            load(lt.duru.braizytojas.model.GlassBars.NONE);
            ((SpinnerNumberModel) width.getModel()).setMinimum(3.0);
            ((SpinnerNumberModel) width.getModel()).setMaximum(200.0);
            ((SpinnerNumberModel) thick.getModel()).setMinimum(1.0);
            ((SpinnerNumberModel) thick.getModel()).setMaximum(60.0);
            DoorDesigner.rows(this, new Object[][] {{"Langeliai pločiu", cols}, {"Langeliai aukščiu", rows},
                {"Juostelės plotis", width}, {"Juostelės storis", thick}, {"", both}, {"", equal}});
            cols.setToolTipText("Į kiek langelių stiklas vizualiai dalijamas pločiu (1 – nedalijamas)");
            rows.setToolTipText("Į kiek langelių stiklas vizualiai dalijamas aukščiu (1 – nedalijamas)");
            for (JSpinner s : new JSpinner[] {cols, rows, width, thick}) s.addChangeListener(e -> changed());
            both.addActionListener(e -> changed());
            equal.setToolTipText("Laisvai sudėtas juosteles vėl išdėstyti vienodais tarpais. Juosteles galima tempti pele "
                    + "pasirinktame stikle; dešinys spustelėjimas – pridėti ar pašalinti");
            equal.addActionListener(e -> {
                lt.duru.braizytojas.model.GlassBars b = current.equalized();
                load(b);
                onChange.accept(b);
            });
        }

        private static JSpinner count() {
            return new JSpinner(new SpinnerNumberModel(1, 1, lt.duru.braizytojas.model.GlassBars.MAX, 1));
        }

        private void changed() {
            if (loading) return;
            lt.duru.braizytojas.model.GlassBars b = new lt.duru.braizytojas.model.GlassBars(current.cols(), current.rows(),
                    d(width), d(thick), both.isSelected(), current.xs(), current.ys()).withGrid((int) d(cols), (int) d(rows));
            load(b);
            onChange.accept(b);
        }

        void load(lt.duru.braizytojas.model.GlassBars b) {
            loading = true;
            current = b;
            equal.setEnabled(b.custom());
            cols.setValue(b.cols());
            rows.setValue(b.rows());
            width.setValue(b.width());
            thick.setValue(b.thick());
            both.setSelected(b.both());
            for (JComponent c : new JComponent[] {width, thick, both}) c.setEnabled(b.active());
            loading = false;
        }
    }

    private void applyWindowProps() {
        if (winUpdating || spec == null || selWindow < 0 || selWindow >= spec.windows().size()) return;
        lt.duru.braizytojas.model.WindowUnit old = spec.windows().get(selWindow);
        lt.duru.braizytojas.model.WindowUnit u = old.free()
                ? old.sized(num(wX), num(wY), num(wW), num(wH)).withProfile(num(wProfile))
                : new lt.duru.braizytojas.model.WindowUnit(num(wX), num(wY), num(wW), num(wH), num(wRise), num(wProfile), null, old.bars());
        if (!placeable(spec, selWindow, u)) {
            hint("Langas persidengtų su durimis ar kitu langu – reikšmė nepritaikyta.");
            loadWindowProps();
            return;
        }
        setWindow(selWindow, u);
    }

    private static double num(JSpinner s) {
        return ((Number) s.getValue()).doubleValue();
    }

    /** Durų staktos išorinis kontūras (staktos koordinatėmis). */
    private static Outline doorFrame(DoorSpec s) {
        return DoorGeometry.of(s).frameOutline();
    }

    /** Durų staktos ribos {0, 0, plotis, aukštis}. */
    private static double[] doorBox(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        return new double[] {0, 0, g.frameW(), g.frameOutline().bounds()[3]};
    }

    /** Ar langas {@code u} (vietoje {@code index}, -1 – naujas) nepersidengia su durimis ir kitais langais. */
    private static boolean placeable(DoorSpec s, int index, lt.duru.braizytojas.model.WindowUnit u) {
        if (u.overlaps(doorFrame(s))) return false;
        for (int i = 0; i < s.windows().size(); i++) {
            if (i != index && u.overlaps(s.windows().get(i).outline())) return false;
        }
        return true;
    }

    /** Naujas langas: 0 – virš durų, 1 – kairėje, 2 – dešinėje (už jau esamų langų). */
    private void addWindow(int side) {
        if (spec == null) return;
        double[] d = doorBox(spec);
        double[] all = lt.duru.braizytojas.views.FrontView.windowsBounds(spec, d[0], d[1], d[2], d[3]);
        double prof = spec.get(Param.PROFILE), sz = lt.duru.braizytojas.model.WindowUnit.DEFAULT_SIZE;
        lt.duru.braizytojas.model.WindowUnit u;
        if (side == 0) {
            // Virš durų – virš aukščiausio jau esančio lango durų pločio ruože
            double top = d[3];
            for (lt.duru.braizytojas.model.WindowUnit o : spec.windows()) {
                double[] ob = o.bounds();
                if (ob[0] < d[2] - 0.5 && ob[2] > 0.5) top = Math.max(top, ob[3]);
            }
            u = new lt.duru.braizytojas.model.WindowUnit(0, top, d[2], sz, 0, prof);
        } else if (side == 1) {
            u = new lt.duru.braizytojas.model.WindowUnit(all[0] - sz, 0, sz, d[3], 0, prof);
        } else {
            u = new lt.duru.braizytojas.model.WindowUnit(all[2], 0, sz, d[3], 0, prof);
        }
        State before = State.of(spec);
        List<lt.duru.braizytojas.model.WindowUnit> list = new ArrayList<>(spec.windows());
        list.add(u);
        spec.setWindows(list);
        selected = selVertex = selSeg = -1;
        multi.clear();
        selWindow = list.size() - 1;
        pushed(before);
        canvas.fit();
        hint("Langas pridėtas: tempkite jį pele, kraštus – dydžiui; skaičius spustelėjus – įvesti matmenis.");
    }

    /** Pakeičia langą su atšaukimu. */
    private void setWindow(int i, lt.duru.braizytojas.model.WindowUnit u) {
        State before = State.of(spec);
        List<lt.duru.braizytojas.model.WindowUnit> list = new ArrayList<>(spec.windows());
        list.set(i, u);
        spec.setWindows(list);
        pushed(before);
    }

    /** Naujas lango plotis ({@code w} &gt; 0) ar aukštis ({@code h} &gt; 0): kairėje durų esančio – keičiasi kairysis kraštas. */
    private void resizeWindow(int i, double w, double h) {
        lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(i);
        double nx = u.x(), nw = w > 0 ? w : u.w(), nh = h > 0 ? h : u.h();
        if (w > 0 && u.x() + u.w() <= 0.5) nx = u.x() + u.w() - nw;
        lt.duru.braizytojas.model.WindowUnit n = u.sized(nx, u.y(), nw, nh);
        if (!placeable(spec, i, n)) {
            hint("Langas persidengtų su durimis ar kitu langu.");
            return;
        }
        setWindow(i, n);
    }

    /** Durų dalies kortelė: parinktys ir matmenys, susieti su projekto parametrais. */
    private JPanel partProps() {
        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        JPanel top = box("Durų dalis");
        top.setLayout(new BorderLayout(0, 4));
        top.add(partCombo, BorderLayout.NORTH);
        JLabel note = new JLabel("<html><body style='width:195px; color:#555'>Matmenys susieti su projekto parametrais: "
                + "pakeitus keičiasi brėžiniai, detalių sąrašas ir kaina. Ctrl+Z – atšaukti.</body></html>");
        note.setFont(note.getFont().deriveFont(11f));
        top.add(note, BorderLayout.CENTER);
        partCombo.addActionListener(e -> {
            if (!partUpdating && partCombo.getSelectedItem() != null) selectPart((Part) partCombo.getSelectedItem());
        });
        top.setAlignmentX(LEFT_ALIGNMENT);
        stack.add(top);
        for (Part pt : Part.values()) partInner.add(partPanel(pt), pt.name());
        partInner.setAlignmentX(LEFT_ALIGNMENT);
        stack.add(partInner);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(stack, BorderLayout.NORTH);
        return wrap;
    }

    private JPanel partPanel(Part pt) {
        JPanel b = box(pt.title);
        List<Object[]> rows = new ArrayList<>();
        switch (pt) {
            case VARCIA -> {
                rows.add(new Object[] {"Durys", leavesCombo()});
                rows.add(new Object[] {"Varčios tipas", optCombo(lt.duru.braizytojas.model.Options.LeafType.values(),
                        () -> spec.leafType(), v -> spec.changeLeafType(v))});
                rows.add(new Object[] {"Vyriai", optCombo(lt.duru.braizytojas.model.Options.HingeSide.values(),
                        () -> spec.hingeSide(), v -> spec.setHingeSide(v))});
            }
            case APVADAI -> rows.add(new Object[] {"Apvadai", optCombo(Architraves.values(),
                    () -> spec.architraves(), v -> spec.setArchitraves(v))});
            case STAKTA -> rows.add(new Object[] {"Slenkstis", optCombo(lt.duru.braizytojas.model.Options.Threshold.values(),
                    () -> spec.threshold(), v -> spec.setThreshold(v))});
            case FURNITURA -> {
                rows.add(new Object[] {"Vyrių tipas", optCombo(lt.duru.braizytojas.model.Options.HingeType.values(),
                        () -> spec.hingeType(), v -> spec.setHingeType(v))});
                rows.add(new Object[] {"Rankena", optCombo(lt.duru.braizytojas.model.Options.HandleType.values(),
                        () -> spec.handleType(), v -> spec.setHandleType(v))});
                rows.add(new Object[] {"Spyna", optCombo(lt.duru.braizytojas.model.Options.LockType.values(),
                        () -> spec.lockType(), v -> spec.setLockType(v))});
            }
            default -> {
            }
        }
        for (Param q : pt.params) {
            // Staktos plotis – kaip mazge B (lygiai varčiai su išlaida), ne vidinis profilis
            boolean frame = q == Param.PROFILE;
            JSpinner sp = new JSpinner(new SpinnerNumberModel(q.defaultValue, q.min, frame ? q.max + 40 : q.max, q.step));
            sp.setEditor(new JSpinner.NumberEditor(sp, "0.#"));
            sp.setPreferredSize(new Dimension(80, sp.getPreferredSize().height));
            sp.setToolTipText(q.label + (q == Param.HINGE_COUNT ? ", vnt." : ", mm"));
            sp.addChangeListener(e -> {
                if (partUpdating || spec == null) return;
                double v = ((Number) sp.getValue()).doubleValue();
                if (v == (frame ? spec.shownFrameWidth() : spec.get(q))) return;
                State before = State.of(spec);
                if (frame) {
                    spec.setShownFrameWidth(v);
                } else if (q == Param.STOP_W) {
                    double w = spec.shownFrameWidth(); // staktos plotis lieka – keičiasi tik išfrezavimas
                    spec.set(q, v);
                    spec.setShownFrameWidth(w);
                } else {
                    spec.set(q, v);
                }
                pushed(before);
            });
            partLoaders.add(() -> sp.setValue(frame ? spec.shownFrameWidth() : spec.get(q)));
            if (q == Param.LEAF_GAP || q == Param.ACTIVE_LEAF_W) {
                // Tik dvivėrėms durims
                partLoaders.add(() -> sp.setEnabled(real != null && real.doubleDoor()));
                if (q == Param.ACTIVE_LEAF_W) sp.setToolTipText(q.label + ", mm; matuojama nuo staktos iki varčių susitikimo");
            }
            String l = frame ? "Staktos plotis (kaip mazge B)" : q.label;
            int k = l.indexOf(" (");
            if (k > 0) l = l.substring(0, k);
            JLabel lab = new JLabel(l);
            lab.setToolTipText(q.label);
            rows.add(new Object[] {l, sp});
        }
        rows(b, rows.toArray(new Object[0][]));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(b, BorderLayout.NORTH);
        return wrap;
    }

    /**
     * Viengubės ar dvivėrės durys. Keičiamas visas projektas: jei buvo redaguojama pasyvioji varčia,
     * pirma grįžtama į aktyviąją (atšaukimas tada veikia visam projektui).
     */
    private JComboBox<lt.duru.braizytojas.model.Options.Leaves> leavesCombo() {
        JComboBox<lt.duru.braizytojas.model.Options.Leaves> c =
                new JComboBox<>(lt.duru.braizytojas.model.Options.Leaves.values());
        c.setToolTipText("Viengubės ar dvivėrės durys; dvivėrėms – tarpas tarp varčių ir aktyviosios varčios plotis žemiau");
        c.addActionListener(e -> {
            if (partUpdating || real == null) return;
            var v = (lt.duru.braizytojas.model.Options.Leaves) c.getSelectedItem();
            if (v == null || v == real.leaves()) return;
            if (editPassive) switchLeaf();
            State before = State.of(spec);
            spec.setLeaves(v);
            pushed(before);
            hint(v == lt.duru.braizytojas.model.Options.Leaves.DOUBLE
                    ? "Dvivėrės durys: tarpą tarp varčių ir aktyviosios varčios plotį keiskite žemiau; kitą varčią – mygtuku „Kita varčia“."
                    : "Viengubės durys.");
        });
        partLoaders.add(() -> c.setSelectedItem(real != null ? real.leaves() : null));
        return c;
    }

    /** Parinkties sąrašas, susietas su projektu (pakeitimas – su atšaukimu). */
    private <T> JComboBox<T> optCombo(T[] values, java.util.function.Supplier<T> get, java.util.function.Consumer<T> set) {
        JComboBox<T> c = new JComboBox<>(values);
        c.addActionListener(e -> {
            if (partUpdating || spec == null) return;
            @SuppressWarnings("unchecked")
            T v = (T) c.getSelectedItem();
            if (v == null || v == get.get()) return;
            State before = State.of(spec);
            set.accept(v);
            pushed(before);
        });
        partLoaders.add(() -> c.setSelectedItem(get.get()));
        return c;
    }

    /** Pasirenka durų dalį: dešinėje – jos matmenys, brėžinyje – paryškinama. */
    private void selectPart(Part pt) {
        setTool(Tool.SELECT);
        selected = selVertex = selSeg = -1;
        multi.clear();
        part = pt;
        partLayout.show(partInner, pt.name());
        partInner.revalidate();
        propPanel.revalidate();
        loadProps();
        showCard();
        canvas.repaint();
        hint(pt.title + ": matmenys dešinėje (susieti su projekto parametrais)");
    }

    private void loadPartProps() {
        if (part == null || spec == null) return;
        partUpdating = true;
        try {
            partCombo.setSelectedItem(part);
            for (Runnable r : partLoaders) r.run();
        } finally {
            partUpdating = false;
        }
    }

    private JPanel contourProps() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JPanel parts = box("Durų dalys");
        parts.setLayout(new java.awt.GridLayout(0, 3, 3, 3));
        for (Part pt : Part.values()) {
            JButton b = new JButton(pt.title.replace(" ir siena", ""));
            b.setMargin(new java.awt.Insets(2, 2, 2, 2));
            b.setFont(b.getFont().deriveFont(11f));
            b.setToolTipText(pt.title + " – matmenys ir parinktys (taip pat spustelėjus brėžinyje)");
            b.addActionListener(e -> selectPart(pt));
            parts.add(b);
        }
        parts.setAlignmentX(LEFT_ALIGNMENT);
        p.add(parts);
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
        JPanel colorRow = new JPanel(new java.awt.GridLayout(1, 2, 4, 0));
        colorRow.add(pColor);
        colorRow.add(pColorReset);
        rows(elemBox, new Object[][] {{"Pavadinimas", pName}, {"Rūšis", pKind}, {"Forma", pShape},
            {"X nuo kairės", pX}, {"Y nuo apačios", pY}, {"Plotis", pW}, {"Aukštis", pH},
            {"Kampas, °", pAngle}, {"Storis", pThick}, {"Stiklajuostės plotis (0 – griovelyje)", pBeadW},
            {"Stiklajuostės aukštis", pBeadH}, {"Medžiaga", pMat}, {"Spalva", colorRow},
            {"Kontūras", pStroke}, {"Kampų spindulys", pR}, {"Arkos pakilimas", pRise},
            {"Frezos plotis", pTool}, {"Griovelio gylis", pDepth}, {"", pLocked}});
        pX.setToolTipText("X – nuo varčios kairiojo krašto iki elemento, mm");
        pY.setToolTipText("Y – nuo varčios apačios iki elemento, mm");
        pKind.addActionListener(e -> applyElement());
        pShape.addActionListener(e -> applyElement());
        pBeadW.setToolTipText("Stiklas tvirtinamas stiklajuostėmis vienoje pusėje; 0 – stiklas griovelyje");
        pBeadH.setToolTipText("Stiklajuostės aukštis (storis), mm");
        for (JSpinner s : new JSpinner[] {pX, pY, pW, pH, pR, pRise, pTool, pDepth, pAngle, pThick, pStroke, pBeadW, pBeadH}) {
            s.addChangeListener(e -> applyElement());
        }
        ((SpinnerNumberModel) pAngle.getModel()).setMinimum(-180.0);
        ((SpinnerNumberModel) pAngle.getModel()).setMaximum(180.0);
        pAngle.setToolTipText("Pasukimas apie elemento centrą prieš laikrodžio rodyklę, laipsniais");
        pThick.setToolTipText("Filingo ar stiklo storis; 0 – pagal konstrukciją (filingo storis, stiklas 4 mm)");
        pMat.setToolTipText("Medžiaga detalių sąraše; tuščia – pagal konstrukciją");
        pStroke.setToolTipText("Kontūro linijos storis braižymo lange, mm; 0 – įprastas");
        pName.setToolTipText("Elemento pavadinimas – rodomas brėžinyje ir detalių sąraše");
        // Tekstas pritaikomas paspaudus Enter (pereinama toliau) arba išėjus iš lauko – ne kiekvienu klavišu,
        // kad atšaukimas būtų tvarkingas
        for (javax.swing.JTextArea f : new javax.swing.JTextArea[] {pName, pMat}) {
            f.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    applyElement();
                }
            });
        }
        pColor.setToolTipText("Elemento spalva braižymo lange");
        pColor.addActionListener(e -> {
            if (selected < 0) return;
            Color c = javax.swing.JColorChooser.showDialog(this, "Elemento spalva",
                    pColorValue >= 0 ? new Color(pColorValue) : Color.WHITE);
            if (c == null) return;
            pColorValue = c.getRGB() & 0xFFFFFF;
            applyElement();
        });
        pColorReset.setToolTipText("Spalva pagal rūšį (filingas, stiklas, griovelis)");
        pColorReset.addActionListener(e -> {
            pColorValue = -1;
            applyElement();
        });
        pLocked.addActionListener(e -> applyElement());
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        bInfo.setFont(bInfo.getFont().deriveFont(11f));
        bW.setEditor(new JSpinner.NumberEditor(bW, "0.#"));
        bW.setToolTipText("Visų pasirinktų lentų plotis, mm");
        bBevel.setToolTipText("Visų pasirinktų lentų kraštai prie užpildo – su nuožulnumu arba be jo");
        rows(boardBox, new Object[][] {{"", bInfo}, {"Lentos plotis", bW}, {"", bBevel}});
        bW.addChangeListener(e -> applyBoards());
        bBevel.addActionListener(e -> applyBoards());
        boardBox.setAlignmentX(LEFT_ALIGNMENT);
        boardBox.setVisible(false);
        p.add(boardBox);
        elemBox.setAlignmentX(LEFT_ALIGNMENT);
        p.add(elemBox);
        eBars.setAlignmentX(LEFT_ALIGNMENT);
        eBars.onChange = this::applyElementBars;
        eBars.setVisible(false);
        p.add(eBars);
        JPanel arrange = box("Išdėstymas");
        arrange.setLayout(new BorderLayout(0, 4));
        JPanel grid = new JPanel(new java.awt.GridLayout(0, 4, 3, 3));
        Object[][] acts = {
            {"Kairė", "Lygiuoti kairiuosius kraštus (vienas elementas – prie varčios krašto)", (Runnable) () -> align(0)},
            {"Vid. ↔", "Lygiuoti vidurius horizontaliai (vienas elementas – varčios plotyje)", (Runnable) () -> align(1)},
            {"Dešinė", "Lygiuoti dešiniuosius kraštus", (Runnable) () -> align(2)},
            {"Tarpai ↔", "Vienodi tarpai horizontaliai (bent 3 elementai)", (Runnable) () -> distribute(true)},
            {"Apačia", "Lygiuoti apatinius kraštus", (Runnable) () -> align(3)},
            {"Vid. ↕", "Lygiuoti vidurius vertikaliai (vienas elementas – varčios aukštyje)", (Runnable) () -> align(4)},
            {"Viršus", "Lygiuoti viršutinius kraštus", (Runnable) () -> align(5)},
            {"Tarpai ↕", "Vienodi tarpai vertikaliai (bent 3 elementai)", (Runnable) () -> distribute(false)},
            {"Grupuoti", "Sujungti pasirinktus į grupę – pasirenkami ir tempiami kartu (Ctrl+G)", (Runnable) this::group},
            {"Išgrupuoti", "Išardyti grupę (Ctrl+Shift+G)", (Runnable) this::ungroup},
            {"Dubliuoti", "Sukurti kopiją šalia (Ctrl+D)", (Runnable) this::duplicate},
            {"Šalinti", "Pašalinti pasirinktus (Delete)", (Runnable) this::deleteSelected},
        };
        for (Object[] a : acts) {
            JButton b = new JButton((String) a[0]);
            b.setMargin(new java.awt.Insets(2, 2, 2, 2));
            b.setFont(b.getFont().deriveFont(11f));
            b.setToolTipText((String) a[1]);
            Runnable r = (Runnable) a[2];
            b.addActionListener(e -> r.run());
            grid.add(b);
        }
        selInfo.setFont(selInfo.getFont().deriveFont(11f));
        arrange.add(selInfo, BorderLayout.NORTH);
        arrange.add(grid, BorderLayout.CENTER);
        arrange.setAlignmentX(LEFT_ALIGNMENT);
        p.add(arrange);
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
                int r = i.refs().get(0);
                if (r < elements.size()) {
                    setTool(Tool.SELECT);
                    selected = r;
                    multi.clear();
                    selVertex = selSeg = -1;
                    loadProps();
                    showCard();
                }
            }
            case CONTOUR -> {
                selected = -1;
                multi.clear();
                showCard();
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

    /** Šoninio skydelio užrašų plotis, px: ilgesnis užrašas laužomas į kelias eilutes. */
    private static final int ROW_LABEL_W = 240;

    /**
     * Įvedimo eilutės kaip pagrindiniame lange: pavadinimas atskiroje eilutėje (netelpantis laužomas), laukas – po
     * juo per visą plotį. Tuščias pavadinimas – tik laukas.
     */
    private static void rows(JPanel p, Object[][] rows) {
        int y = 0;
        for (Object[] r : rows) {
            String t = (String) r[0];
            if (!t.isEmpty()) {
                GridBagConstraints lc = new GridBagConstraints();
                lc.gridx = 0;
                lc.gridy = y++;
                lc.anchor = GridBagConstraints.WEST;
                lc.fill = GridBagConstraints.HORIZONTAL;
                lc.weightx = 1;
                lc.insets = new Insets(y == 1 ? 2 : 6, 2, 0, 2);
                p.add(rowLabel(t), lc);
            }
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = y++;
            c.anchor = GridBagConstraints.WEST;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1;
            c.insets = new Insets(1, 2, 2, 2);
            p.add((JComponent) r[1], c);
        }
    }

    /** Užrašas, kuris netelpa į skydelio plotį, laužomas į kelias eilutes. */
    private static JLabel rowLabel(String t) {
        JLabel l = new JLabel(t);
        l.setToolTipText(t);
        if (l.getPreferredSize().width > ROW_LABEL_W) {
            l.setText("<html><body style='width:" + ROW_LABEL_W + "px'>" + t.replace("&", "&amp;").replace("<", "&lt;")
                    + "</body></html>");
        }
        return l;
    }

    /** Teksto laukas, laužantis ilgą tekstą ir aukštėjantis; Enter – pritaikyti ir pereiti toliau. */
    private static javax.swing.JTextArea wrapField() {
        javax.swing.JTextArea f = new javax.swing.JTextArea(1, 10);
        f.setLineWrap(true);
        f.setWrapStyleWord(true);
        f.setFont(javax.swing.UIManager.getFont("TextField.font"));
        f.setBorder(BorderFactory.createCompoundBorder(javax.swing.UIManager.getBorder("TextField.border"),
                BorderFactory.createEmptyBorder(1, 2, 1, 2)));
        f.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "kitas");
        f.getActionMap().put("kitas", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                f.transferFocus();
            }
        });
        f.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        f.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void grow() {
                // Laukas aukštėja kartu su tekstu
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (f.getParent() != null) {
                        f.getParent().revalidate();
                        f.getParent().repaint();
                    }
                });
            }

            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                grow();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                grow();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                grow();
            }
        });
        return f;
    }

    /** Spalvos kvadratėlis mygtukui. */
    private static javax.swing.Icon swatch(Color c) {
        return new javax.swing.Icon() {
            @Override
            public void paintIcon(java.awt.Component comp, Graphics g, int x, int y) {
                g.setColor(c);
                g.fillRect(x, y, 44, 14);
                g.setColor(Color.DARK_GRAY);
                g.drawRect(x, y, 43, 13);
            }

            @Override
            public int getIconWidth() {
                return 44;
            }

            @Override
            public int getIconHeight() {
                return 14;
            }
        };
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
        boolean other = s != real;
        real = s;
        if (!s.doubleDoor()) editPassive = false;
        spec = editPassive ? s.otherLeaf() : s;
        leafButton.setVisible(s.doubleDoor());
        updateTitle();
        if (other) {
            undo.clear();
            redo.clear();
            selected = selVertex = selSeg = selWindow = -1;
            multi.clear();
            canvas.needsFit = true;
        }
        draft = null;
        draftHinges = null;
        draftWindows = null;
        if (selWindow >= s.windows().size()) selWindow = -1;
        if (!elements.equals(s.design())) {
            elements.clear();
            elements.addAll(s.design());
            if (selected >= elements.size()) selected = -1;
        }
        if (selVertex >= contour().size()) selVertex = -1;
        if (selSeg >= contour().size()) selSeg = -1;
        refresh();
    }

    /** Pakeitimas perduodamas pagrindiniam langui (pasyviosios varčios vaizdas – atgal į projektą). */
    private void changed() {
        if (editPassive && real != null) real.assign(spec.otherLeaf());
        onChange.run();
    }

    /** Dvivėrės durys: redaguojama kita varčia (atšaukimo istorija – kiekvienai varčiai atskirai, todėl išvaloma). */
    private void switchLeaf() {
        if (real == null || !real.doubleDoor()) return;
        editPassive = !editPassive;
        spec = editPassive ? real.otherLeaf() : real;
        undo.clear();
        redo.clear();
        selected = selVertex = selSeg = selWindow = -1;
        multi.clear();
        draft = null;
        draftHinges = null;
        draftWindows = null;
        draftBoards.clear();
        draftInner = null;
        elements.clear();
        elements.addAll(spec.design());
        updateTitle();
        refresh();
        hint(editPassive ? "Redaguojama pasyvioji varčia (be spynos, su špingaletais)." : "Redaguojama aktyvioji varčia.");
    }

    private void updateTitle() {
        String t = baseTitle;
        if (real != null && real.doubleDoor()) t += editPassive ? " – pasyvioji varčia" : " – aktyvioji varčia";
        super.setTitle(t);
        if (headerTitle != null) headerTitle.setText(t.toUpperCase(java.util.Locale.forLanguageTag("lt")));
    }

    /** Savybių ir veiksmų kortelė pagal pasirinkimą: elementas – „DESIGN“, kitaip – kontūras. */
    private void showCard() {
        boolean el = selected >= 0 && selected < elements.size(), bd = !boardSelection().isEmpty();
        if (el || bd) part = null;
        if (elemBox.isVisible() != (el || !bd) || boardBox.isVisible() != bd) {
            elemBox.setVisible(el || !bd);
            boardBox.setVisible(bd);
            propPanel.revalidate();
            propPanel.repaint();
        }
        boolean win = !el && !bd && spec != null && selWindow >= 0 && selWindow < spec.windows().size();
        if (win) part = null;
        String c = el || bd ? "DESIGN" : win ? "WINDOW" : part != null ? "PART" : "CONTOUR";
        if (c.equals(card)) return;
        card = c;
        propCards.show(propPanel, c);
        propPanel.revalidate();
    }

    /** Nuima visus pasirinkimus. */
    private void deselect() {
        part = null;
        selected = selVertex = selSeg = selWindow = -1;
        multi.clear();
        selBoards.clear();
        loadProps();
        showCard();
    }

    private void setTool(Tool t) {
        tool = t;
        toolButtons.getOrDefault(t, moreButton).setSelected(true);
        moreButton.setToolTipText(t.more ? "Pasirinkta: " + t.label
                : "Juostos, dekoratyviniai profiliai, įdėklai, papildomos rankenos, laisva forma");
        canvas.polyDraft.clear();
        canvas.setCursor(Cursor.getPredefinedCursor(t == Tool.SELECT ? Cursor.DEFAULT_CURSOR : Cursor.CROSSHAIR_CURSOR));
        hint(t == Tool.POLY ? "Laisva forma: spauskite taškus ant varčios; dvigubas spustelėjimas arba Enter – baigti, "
                + "Backspace – atšaukti tašką, Esc – nutraukti"
                : t.more ? t.label + ": tempkite ant varčios (Esc – baigti)" : null);
        canvas.repaint();
    }

    /** Projekto kopija su tempiamais pakeitimais – vaizdui. */
    /** Tempiamų lentų parametrai (dar neįrašyti į projektą). */
    private final Map<Param, Double> draftBoards = new EnumMap<>(Param.class);
    /** Tempiamos vidinės lentos (dar neįrašytos į projektą) arba {@code null}. */
    private List<lt.duru.braizytojas.model.InnerBoard> draftInner;

    private DoorSpec view() {
        DoorSpec c = spec.copy();
        draftBoards.forEach(c::set);
        if (draftInner != null) c.setInnerBoards(draftInner);
        if (draft != null) c.setContour(draft);
        if (draftHinges != null) c.setHingeHeights(draftHinges);
        if (draftWindows != null) c.setWindows(draftWindows);
        c.setDesign(elements);
        return c;
    }

    private DoorGeometry geometry() {
        return DoorGeometry.of(view());
    }


    /** Redaguojamas angos kontūras (angos koordinatėmis). */
    private Outline contour() {
        if (draft != null) return draft;
        if (spec.contour() != null) return spec.contour();
        return DoorGeometry.of(spec).openingOutline();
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
        changed();
        refresh();
    }

    private void commitContour(Outline o) {
        State before = State.of(spec);
        applyContour(o);
        pushed(before);
    }

    /** Kontūras įrašomas į projektą (be atšaukimo taško): stačiakampis – angos pločiu ir aukščiu. */
    private void applyContour(Outline o) {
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
                keepFrame();
                hint("Konstrukcija pakeista į „" + Construction.DIZAINAS.label
                        + "“ – karkaso lentos lieka ir seka naują kontūrą.");
            }
        }
    }

    /** Pasirinkti kontūro taškai (galiojantys, didėjimo tvarka). */
    private List<Integer> vertexSelection() {
        int n = contour().size();
        java.util.TreeSet<Integer> out = new java.util.TreeSet<>();
        if (selVertex >= 0 && selVertex < n) {
            out.add(selVertex);
            for (int i : selVerts) if (i < n) out.add(i);
        }
        return new ArrayList<>(out);
    }

    /** Ar pasirinkti visi kontūro taškai – tada keičiamas visų durų dydis. */
    private boolean wholeDoor() {
        return spec != null && vertexSelection().size() == contour().size();
    }

    /** Shift ar Ctrl + spustelėjimas ant kontūro taško: pridedamas arba išimamas. */
    private void toggleVertex(int i) {
        selected = -1;
        multi.clear();
        selBoards.clear();
        selSeg = -1;
        if (selVertex < 0 || selVertex >= contour().size()) {
            selVertex = i;
            selVerts.clear();
        } else if (i == selVertex) {
            selVertex = selVerts.isEmpty() ? -1 : selVerts.pollFirst();
        } else if (!selVerts.remove(i)) {
            selVerts.add(i);
        }
        vertexHint();
    }

    private void vertexHint() {
        int n = vertexSelection().size();
        if (n > 1) hint(wholeDoor() ? "Pasirinktos visos durys: oranžinės rankenėlės keičia durų dydį, elementai ir lentos prisitaiko"
                : "Pasirinkta taškų: " + n + "  ·  tempkite kartu, rodyklės – stumti, Delete – šalinti");
    }

    /** Šalina pasirinktus kontūro taškus (apatinių kampų ir šonų viršaus – ne) vienu žingsniu. */
    private void removeVertices(List<Integer> vs) {
        Outline o = contour();
        int n = o.size();
        Outline r = o;
        int removed = 0;
        for (int k = vs.size() - 1; k >= 0; k--) {
            int i = vs.get(k);
            if (i <= 2 || i >= n - 1) continue;
            r = r.remove(i);
            removed++;
        }
        if (removed == 0) {
            hint("Apatinių kampų ir šonų viršaus taškų šalinti negalima – juos galima perkelti.");
            return;
        }
        selVertex = selSeg = -1;
        selVerts.clear();
        commitContour(constrain(r));
        if (removed < vs.size()) hint("Pašalinta taškų: " + removed + " (apatinių kampų ir šonų viršaus taškai lieka).");
    }

    /** Pasirinkti kontūro taškai perstumiami per {@code dx}, {@code dy} (be simetrijos – kiekvienas savo vietoje). */
    private Outline movedVertices(Outline o, List<Integer> vs, double dx, double dy) {
        Outline r = o;
        for (int i : vs) {
            Vertex v = o.vertex(i);
            r = moveVertex(r, i, v.x() + dx, v.y() + dy, false);
        }
        return r;
    }

    private void commitDesign() {
        State before = State.of(spec);
        spec.setDesign(elements);
        if (!elements.isEmpty() && !spec.freeDesign()) {
            // Elementai naudojami tik laisvo dizaino konstrukcijoje – ji įjungiama automatiškai, karkaso lentos lieka
            boolean framed = spec.framedLeaf();
            if (framed) keepFrame();
            else spec.setConstruction(Construction.DIZAINAS);
            hint("Konstrukcija pakeista į „" + Construction.DIZAINAS.label + "“, kad elementai būtų gaminami"
                    + (framed ? " – karkaso lentos lieka." : "."));
        }
        pushed(before);
    }

    /** Rėminė ar įstiklinta varčia tampa laisvu dizainu, karkaso lentos (ir vidurinė – kaip vidinė lenta) lieka. */
    private void keepFrame() {
        List<lt.duru.braizytojas.model.InnerBoard> inner = lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, DoorGeometry.of(spec));
        spec.setConstruction(Construction.DIZAINAS);
        spec.setDesignFrame(true);
        spec.setInnerBoards(inner);
    }

    /**
     * Išima {@code k}-ąją vidinę lentą. Rėminėje varčioje vidurinis skersinis išimamas paliekant vieną filingą,
     * įstiklintoje – varčia tampa laisvu dizainu, stiklas lieka elementu.
     */
    private void removeInner(int k) {
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        if (spec.construction() == Construction.REMINE) {
            if (!spec.hasMidRail()) return;
            spec.set(Param.PANEL_COUNT, 1);
        } else if (spec.construction() == Construction.ISTIKLINTA) {
            DoorGeometry g = DoorGeometry.of(spec);
            DoorGeometry.Rect gl = g.glass();
            keepFrame();
            spec.setInnerBoards(List.of());
            if (gl != null) {
                elements.add(DesignElement.of(Kind.GLASS, Shape.RECT, gl.x() - g.leafLeft(), gl.y() - g.leafBottom(),
                        gl.w(), gl.h()));
                spec.setDesign(elements);
            }
        } else {
            List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
            if (k < 0 || k >= n.size()) return;
            n.remove(k);
            spec.setInnerBoards(n);
        }
        selected = selVertex = selSeg = -1;
        multi.clear();
        refitCells(fc);
        hint("Lenta išimta (Ctrl+Z – grąžinti).");
        pushed(before);
    }

    /**
     * Įdeda vidinę lentą per tašką ({@code x} – nuo varčios kairiojo krašto, {@code y} – nuo grindų). Jei lentų dar
     * nėra – pridedamas ir karkasas; rėminė ar įstiklinta varčia tampa laisvu dizainu su tomis pačiomis lentomis.
     */
    private void addInner(boolean vertical, double x, double y) {
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        if (!spec.framedLeaf()) {
            spec.setConstruction(Construction.DIZAINAS);
            spec.setDesignFrame(true);
            spec.setInnerBoards(List.of());
        } else if (!spec.freeDesign()) {
            keepFrame();
        }
        List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
        n.add(new lt.duru.braizytojas.model.InnerBoard(vertical, Math.round(vertical ? x : y), spec.get(Param.MID_RAIL)));
        spec.setInnerBoards(n);
        refitCells(fc);
        hint((vertical ? "Vertikali" : "Horizontali") + " lenta įdėta – tempkite ją ar jos kraštus, dešiniu spustelėjimu – išimti.");
        pushed(before);
    }

    /** Vidinės lentos padėtis ar plotis, įvesti skaičiumi (rėminėje varčioje – vidurinio skersinio parametrai). */
    private void setInner(int k, lt.duru.braizytojas.model.InnerBoard b) {
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        if (!spec.freeDesign()) {
            spec.set(Param.MID_RAIL, Param.MID_RAIL.clamp(b.width()));
            spec.set(Param.MID_RAIL_Y, Param.MID_RAIL_Y.clamp(Math.max(1, Math.round(b.pos()))));
        } else {
            List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
            if (k < 0 || k >= n.size()) return;
            n.set(k, b);
            spec.setInnerBoards(n);
        }
        refitCells(fc);
        pushed(before);
    }

    /**
     * Užpildo lauką tarp karkaso lentų tiksliai jo dydžio elementu (stiklo paketas, stiklas, filingas): stačiakampiam
     * laukui – stačiakampis, kitokiam (pvz. po arka) – laisva forma pagal lauko kontūrą. Detalių sąraše prie matmenų
     * pridedamas įleidimas į griovelį.
     */
    private void fillCell(int cell, Kind kind, String name) {
        DoorGeometry g = DoorGeometry.of(spec);
        List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, g);
        if (cell < 0 || cell >= cs.size()) return;
        DesignElement e = lt.duru.braizytojas.views.DesignAdapter.cellElement(cs.get(cell), g, kind, new DesignElement.Attrs(name, 0, 0, "", -1, 0, false, 0));
        elements.add(e);
        selected = elements.size() - 1;
        multi.clear();
        commitDesign();
        loadProps();
        showCard();
        hint((name.isEmpty() ? e.title() : name) + " lauke: " + Fmt.mm(e.width()) + " × " + Fmt.mm(e.height())
                + " mm (detalių sąraše – su įleidimu į griovelį).");
    }

    /**
     * Vidinių lentų išdėstymas: 0 – centruoti {@code k}-ąją lentą tarp kaimynių (ar kraštinių lentų), 1 – centruoti
     * visas tos pačios krypties lentas kartu (tarpai tarp jų nekinta), 2 – tos pačios krypties lentos vienodais
     * tarpais. {@code vertical} – kuri kryptis (kai {@code k} < 0).
     */
    private void arrangeBoards(int k, boolean vertical, int mode) {
        DoorGeometry g = DoorGeometry.of(spec);
        Outline in = lt.duru.braizytojas.views.LeafFrame.inner(spec, g);
        List<lt.duru.braizytojas.model.InnerBoard> bs = new ArrayList<>(lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, g));
        if (in == null || bs.isEmpty()) return;
        if (k >= 0 && k < bs.size()) vertical = bs.get(k).vertical();
        double[] b = in.bounds();
        // Lauko ribos lentų kryptimi (vertikalioms – nuo varčios kairiojo krašto)
        double lo = vertical ? b[0] - g.leafLeft() : b[1], hi = vertical ? b[2] - g.leafLeft() : b[3];
        if (!vertical && g.leafApex() - g.leafTop() > 0.5) {
            hi = Math.min(hi, g.leafTop() - spec.get(Param.TOP_RAIL)); // lenktas viršus – iki šonų viršaus
        }
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < bs.size(); i++) if (bs.get(i).vertical() == vertical) idx.add(i);
        idx.sort(java.util.Comparator.comparingDouble(i -> bs.get(i).pos()));
        if (idx.isEmpty()) return;
        if (mode == 0) {
            int at = idx.indexOf(k);
            if (at < 0) return;
            double l = at > 0 ? bs.get(idx.get(at - 1)).pos() + bs.get(idx.get(at - 1)).width() / 2 : lo;
            double r = at < idx.size() - 1 ? bs.get(idx.get(at + 1)).pos() - bs.get(idx.get(at + 1)).width() / 2 : hi;
            bs.set(k, bs.get(k).withPos(Math.round((l + r) / 2 * 10) / 10.0));
        } else if (mode == 1) {
            double a = Double.MAX_VALUE, z = -Double.MAX_VALUE;
            for (int i : idx) {
                a = Math.min(a, bs.get(i).pos() - bs.get(i).width() / 2);
                z = Math.max(z, bs.get(i).pos() + bs.get(i).width() / 2);
            }
            double d = (lo + hi) / 2 - (a + z) / 2;
            for (int i : idx) bs.set(i, bs.get(i).withPos(Math.round((bs.get(i).pos() + d) * 10) / 10.0));
        } else {
            double sum = 0;
            for (int i : idx) sum += bs.get(i).width();
            double gap = (hi - lo - sum) / (idx.size() + 1);
            if (gap <= 0) {
                hint("Lentos netelpa – sumažinkite jų plotį.");
                return;
            }
            double x = lo + gap;
            for (int i : idx) {
                bs.set(i, bs.get(i).withPos(Math.round((x + bs.get(i).width() / 2) * 10) / 10.0));
                x += bs.get(i).width() + gap;
            }
        }
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        if (spec.freeDesign()) {
            spec.setInnerBoards(bs);
        } else {
            spec.set(Param.MID_RAIL_Y, Param.MID_RAIL_Y.clamp(Math.max(1, Math.round(bs.get(0).pos()))));
        }
        refitCells(fc);
        pushed(before);
        hint(switch (mode) {
            case 0 -> "Lenta centruota tarp kaimynių.";
            case 1 -> (vertical ? "Vertikalios" : "Horizontalios") + " lentos centruotos kartu.";
            default -> (vertical ? "Vertikalios" : "Horizontalios") + " lentos išdėstytos vienodais tarpais.";
        });
    }

    /** Meniu „Lentų išdėstymas“ ({@code k} – lenta po pele arba -1). */
    private javax.swing.JMenu arrangeMenu(int k) {
        javax.swing.JMenu m = new javax.swing.JMenu("Lentų išdėstymas");
        List<lt.duru.braizytojas.model.InnerBoard> bs = spec == null ? List.of() : lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, DoorGeometry.of(spec));
        long nv = bs.stream().filter(lt.duru.braizytojas.model.InnerBoard::vertical).count(), nh = bs.size() - nv;
        Object[][] items = {
            {"Centruoti šią lentą (tarp kaimynių)", k >= 0, (Runnable) () -> arrangeBoards(k, false, 0)},
            {"Centruoti vertikalias lentas kartu", nv > 0, (Runnable) () -> arrangeBoards(-1, true, 1)},
            {"Centruoti horizontalias lentas kartu", nh > 0, (Runnable) () -> arrangeBoards(-1, false, 1)},
            {"Vertikalias – vienodais tarpais", nv > 0, (Runnable) () -> arrangeBoards(-1, true, 2)},
            {"Horizontalias – vienodais tarpais", nh > 0, (Runnable) () -> arrangeBoards(-1, false, 2)}};
        for (Object[] it : items) {
            javax.swing.JMenuItem mi = new javax.swing.JMenuItem((String) it[0]);
            mi.setEnabled((Boolean) it[1]);
            Runnable r = (Runnable) it[2];
            mi.addActionListener(e -> r.run());
            m.add(mi);
        }
        m.setEnabled(!bs.isEmpty());
        return m;
    }

    /** Aklinai ar laisvo dizaino plokštei prideda karkaso lentas. */
    private void addFrame() {
        if (spec.framedLeaf()) return;
        State before = State.of(spec);
        spec.setConstruction(Construction.DIZAINAS);
        spec.setDesignFrame(true);
        spec.setInnerBoards(List.of());
        hint("Pridėtos karkaso lentos: statramsčiai, viršutinis ir apatinis skersiniai.");
        pushed(before);
    }

    /** Lentų nusileidimo (profilio prie užpildo) plotis. */
    private void askBevel() {
        String v = JOptionPane.showInputDialog(this, "Lentų nuožulnumo prie užpildo plotis, mm (0 – be nuožulnumo):",
                Fmt.mm(spec.get(Param.BOARD_BEVEL)));
        if (v == null) return;
        try {
            setBoard(Param.BOARD_BEVEL, Param.BOARD_BEVEL.clamp(Double.parseDouble(v.trim().replace(',', '.'))));
        } catch (NumberFormatException e) {
            hint("Neteisingas skaičius: " + v);
        }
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
        draftBoards.clear();
        elements.clear();
        elements.addAll(spec.design());
        selected = selVertex = selSeg = -1;
        multi.clear();
        changed();
        refresh();
    }

    private void refresh() {
        if (spec == null) return;
        loadProps();
        showCard();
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
        String base = tool == Tool.SELECT
                ? "Užveskite pelę ant objekto ir tempkite. Dešinys spustelėjimas – veiksmai su juo."
                : "Tempkite ant varčios: " + tool.name1().toLowerCase() + ". Esc – baigti.";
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
        selVerts.clear();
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

    /**
     * Kraštinės ilgis įvedus skaičių: apačia – angos plotis, šonai – šono aukštis, lenkta kraštinė – spindulys,
     * kitos – ilginamos ar trumpinamos nuo savo vidurio (su simetrija – ir simetriška pusė).
     */
    private void setSegLength(int k, double value) {
        Outline o = contour();
        int n = o.size();
        boolean sym = symmetry.isSelected() && symmetric(o);
        Seg sg = o.seg(k);
        if (sg.arc()) {
            double c = sg.chord();
            if (value < c / 2 + 0.5) {
                hint("Spindulys turi būti ne mažesnis už pusę stygos (" + Fmt.mm(Math.ceil(c / 2)) + " mm).");
                return;
            }
            double rise = value - Math.sqrt(value * value - c * c / 4);
            setBulge(k, Math.signum(sg.bulge()) * Math.min(1, 2 * rise / c));
            return;
        }
        if (k == 0) {
            double left = o.vertex(0).x(), mid = (left + o.vertex(1).x()) / 2;
            commitMoved(moveVertex(o, 1, sym ? mid + value / 2 : left + value, 0, sym));
        } else if (k == 1) {
            commitMoved(moveVertex(o, 2, o.vertex(2).x(), value, sym));
        } else if (k == n - 1) {
            commitMoved(moveVertex(o, n - 1, o.vertex(n - 1).x(), value, sym));
        } else {
            Vertex a = o.vertex(k), b = o.vertex((k + 1) % n);
            double len = sg.length();
            if (len < 1e-6) return;
            double ux = (b.x() - a.x()) / len, uy = (b.y() - a.y()) / len, d = (value - len) / 2;
            Outline r = moveVertex(o, k, a.x() - ux * d, a.y() - uy * d, sym);
            r = moveVertex(r, (k + 1) % n, b.x() + ux * d, b.y() + uy * d, sym);
            commitMoved(r);
        }
    }

    /** Karkaso lentos parametras (plotis ar vidurinio skersinio centras), įvestas skaičiumi ar meniu. */
    private void setBoard(Param p, double value) {
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        spec.set(p, value);
        refitCells(fc);
        pushed(before);
    }

    /**
     * Užpildai (stiklas, filingas), kurie užima visą lauką tarp lentų: elemento indeksas → laukas (staktos
     * koordinatėmis). Naudojama prieš keičiant lentas, kad užpildai sektų lentas.
     */
    private Map<Integer, List<double[]>> filledCells() {
        Map<Integer, List<double[]>> out = new java.util.LinkedHashMap<>();
        flatBefore = null;
        if (spec == null || !spec.framedLeaf()) return out;
        DoorGeometry g = DoorGeometry.of(spec);
        List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, g);
        // Laukai be nuožulnumo – kad po lentų pakeitimo liktų tame pačiame lauke
        if (!spec.flatCells().isEmpty()) {
            flatBefore = new ArrayList<>();
            List<double[]> pts = flatWorld(spec, g);
            for (List<double[]> c : cs) if (lt.duru.braizytojas.views.LeafFrame.flatCell(c, pts)) flatBefore.add(c);
        }
        for (int i = 0; i < elements.size(); i++) {
            DesignElement e = elements.get(i);
            if (e.kind() != Kind.GLASS && e.kind() != Kind.PANEL || e.angle() != 0) continue;
            double[] f = e.footprint();
            for (List<double[]> c : cs) {
                double[] cb = cellBounds(c);
                if (Math.abs(f[0] + g.leafLeft() - cb[0]) < 1 && Math.abs(f[1] + g.leafBottom() - cb[1]) < 1
                        && Math.abs(f[2] + g.leafLeft() - cb[2]) < 1 && Math.abs(f[3] + g.leafBottom() - cb[3]) < 1) {
                    out.put(i, c);
                    break;
                }
            }
        }
        return out;
    }

    /**
     * Po lentų pakeitimo užpildai pritaikomi naujiems laukams (kiekvienas – laukui, su kuriuo labiausiai persidengia).
     * Jei du užpildai patenka į tą patį lauką (išimta lenta tarp jų) – lieka vienas.
     */
    private void refitCells(Map<Integer, List<double[]>> before) {
        if (flatBefore != null) {
            List<List<double[]>> old = flatBefore;
            flatBefore = null;
            DoorGeometry g = DoorGeometry.of(spec);
            List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, g);
            List<double[]> pts = new ArrayList<>();
            for (List<double[]> oc : old) {
                Area o = new Area(cellPath(oc));
                int best = -1;
                double bestA = 0;
                for (int j = 0; j < cs.size(); j++) {
                    Area a = new Area(cellPath(cs.get(j)));
                    a.intersect(o);
                    java.awt.geom.Rectangle2D r = a.getBounds2D();
                    double ar = a.isEmpty() ? 0 : r.getWidth() * r.getHeight();
                    if (ar > bestA) {
                        bestA = ar;
                        best = j;
                    }
                }
                if (best >= 0) {
                    double[] q = interiorPoint(cs.get(best));
                    pts.add(new double[] {(q[0] - g.leafLeft()) / g.leafW(), (q[1] - g.leafBottom()) / g.leafFullH()});
                }
            }
            spec.setFlatCells(pts);
        }
        if (before.isEmpty()) return;
        DoorGeometry g = DoorGeometry.of(spec);
        List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, g);
        Map<Integer, Integer> taken = new java.util.HashMap<>();
        List<Integer> remove = new ArrayList<>();
        for (Map.Entry<Integer, List<double[]>> en : before.entrySet()) {
            Area old = new Area(cellPath(en.getValue()));
            int best = -1;
            double bestA = 0;
            for (int j = 0; j < cs.size(); j++) {
                Area a = new Area(cellPath(cs.get(j)));
                a.intersect(old);
                java.awt.geom.Rectangle2D r = a.getBounds2D();
                double ar = a.isEmpty() ? 0 : r.getWidth() * r.getHeight();
                if (ar > bestA) {
                    bestA = ar;
                    best = j;
                }
            }
            if (best < 0) continue;
            int i = en.getKey();
            if (taken.containsKey(best)) {
                remove.add(i);
                continue;
            }
            taken.put(best, i);
            DesignElement e = elements.get(i);
            elements.set(i, lt.duru.braizytojas.views.DesignAdapter.cellElement(cs.get(best), g, e.kind(), e.attrs()));
        }
        remove.sort(java.util.Comparator.reverseOrder());
        for (int i : remove) elements.remove(i);
        if (!remove.isEmpty()) {
            selected = selVertex = selSeg = -1;
            multi.clear();
        }
        spec.setDesign(elements);
    }

    /** Lauko be nuožulnumo taškai, kurie ankstesnės lentų padėties laukuose (žr. {@link #filledCells()}). */
    private List<List<double[]>> flatBefore;

    /** Laukų be nuožulnumo taškai staktos koordinatėmis. */
    private static List<double[]> flatWorld(DoorSpec s, DoorGeometry g) {
        List<double[]> out = new ArrayList<>();
        for (double[] f : s.flatCells()) out.add(new double[] {g.leafLeft() + f[0] * g.leafW(), g.leafBottom() + f[1] * g.leafFullH()});
        return out;
    }

    /** Taškas lauko viduje (ribų vidurys, o jei jis už lauko – artimiausias vidinis tinklelio taškas). */
    private static double[] interiorPoint(List<double[]> c) {
        Path2D.Double p = cellPath(c);
        double[] b = cellBounds(c);
        double cx = (b[0] + b[2]) / 2, cy = (b[1] + b[3]) / 2;
        if (p.contains(cx, cy)) return new double[] {cx, cy};
        double[] best = null;
        double bd = Double.MAX_VALUE;
        for (int i = 1; i < 20; i++) {
            for (int j = 1; j < 20; j++) {
                double x = b[0] + (b[2] - b[0]) * i / 20, y = b[1] + (b[3] - b[1]) * j / 20;
                if (!p.contains(x, y)) continue;
                double d = Math.hypot(x - cx, y - cy);
                if (d < bd) {
                    bd = d;
                    best = new double[] {x, y};
                }
            }
        }
        return best != null ? best : new double[] {c.get(0)[0], c.get(0)[1]};
    }

    /** Nuožulnumas aplink lauką {@code cell}: įjungiamas arba išjungiamas visoms to lauko sienoms. */
    private void setCellBevel(List<double[]> cell, boolean bevel) {
        setCellsBevel(List.of(cell), bevel, null);
    }

    /**
     * Nuožulnumas aplink laukus: išjungiant – laukai pažymimi „be nuožulnumo“ (visos jų sienos lygios); įjungiant –
     * žymės nuimamos, o {@code boardsOn} grąžina nuožulnumą ir pačioms lentoms. Vienas atšaukimo žingsnis.
     */
    private void setCellsBevel(List<List<double[]>> cells, boolean bevel, Runnable boardsOn) {
        if (cells.isEmpty()) return;
        State before = State.of(spec);
        DoorGeometry g = DoorGeometry.of(spec);
        List<double[]> keep = new ArrayList<>();
        for (double[] f : spec.flatCells()) {
            double[] w = {g.leafLeft() + f[0] * g.leafW(), g.leafBottom() + f[1] * g.leafFullH()};
            boolean in = false;
            for (List<double[]> c : cells) in |= lt.duru.braizytojas.views.LeafFrame.flatCell(c, List.of(w));
            if (!in) keep.add(f);
        }
        if (!bevel) {
            for (List<double[]> c : cells) {
                double[] q = interiorPoint(c);
                keep.add(new double[] {(q[0] - g.leafLeft()) / g.leafW(), (q[1] - g.leafBottom()) / g.leafFullH()});
            }
        } else if (boardsOn != null) {
            boardsOn.run();
        }
        spec.setFlatCells(keep);
        pushed(before);
        String what = cells.size() == 1 ? "lauką" : "laukus (" + cells.size() + ")";
        hint(bevel ? "Nuožulnumas aplink " + what + " grąžintas." : "Be nuožulnumo aplink " + what + " – visos sienos lygios.");
    }

    /** Ar laukas be nuožulnumo (pažymėtas). */
    private boolean cellFlat(List<double[]> cell) {
        return lt.duru.braizytojas.views.LeafFrame.flatCell(cell, flatWorld(spec, DoorGeometry.of(spec)));
    }

    /** Laukai, kurių kraštinė eina vidinės lentos {@code k} kraštu. */
    private List<List<double[]>> cellsAtBoard(int k) {
        List<List<double[]>> out = new ArrayList<>();
        DoorGeometry g = DoorGeometry.of(spec);
        List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(spec, g);
        if (k >= ie.size() || ie.get(k) == null) return out;
        boolean vert = spec.innerBoards().get(k).vertical();
        double lo = vert ? ie.get(k)[0][0] : ie.get(k)[0][1], hi = vert ? ie.get(k)[1][0] : ie.get(k)[1][1];
        for (List<double[]> c : lt.duru.braizytojas.views.LeafFrame.cells(spec, g)) {
            int n = c.size();
            for (int i = 0; i < n; i++) {
                double[] a = c.get(i), b = c.get((i + 1) % n);
                double u = vert ? (a[0] + b[0]) / 2 : (a[1] + b[1]) / 2;
                boolean along = vert ? Math.abs(a[0] - b[0]) < 0.5 : Math.abs(a[1] - b[1]) < 0.5;
                if (along && (Math.abs(u - lo) < 0.5 || Math.abs(u - hi) < 0.5)) {
                    out.add(c);
                    break;
                }
            }
        }
        return out;
    }

    private static double[] cellBounds(List<double[]> c) {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double[] q : c) {
            b[0] = Math.min(b[0], q[0]);
            b[1] = Math.min(b[1], q[1]);
            b[2] = Math.max(b[2], q[0]);
            b[3] = Math.max(b[3], q[1]);
        }
        return b;
    }

    private static Path2D.Double cellPath(List<double[]> c) {
        Path2D.Double p = new Path2D.Double();
        for (int k = 0; k < c.size(); k++) {
            if (k == 0) p.moveTo(c.get(k)[0], c.get(k)[1]);
            else p.lineTo(c.get(k)[0], c.get(k)[1]);
        }
        p.closePath();
        return p;
    }

    /** Vyrio apačios aukštis nuo varčios apačios, įvestas skaičiumi. */
    private void setHinge(int i, double value) {
        DoorGeometry g = DoorGeometry.of(spec);
        List<Double> hs = new ArrayList<>();
        for (double c : g.hingeCenters()) hs.add((double) Math.round(c - g.hingeLen() / 2 - g.leafBottom()));
        if (i >= hs.size()) return;
        hs.set(i, Math.max(0, Math.min(g.leafH() - g.hingeLen(), value)));
        State before = State.of(spec);
        spec.setHingeHeights(hs);
        pushed(before);
    }

    /** Pasirinktas elementas pastumiamas (varčios mm). */
    private void moveSelected(double dx, double dy) {
        if (selected < 0) return;
        elements.set(selected, elements.get(selected).moved(dx, dy));
        commitDesign();
    }

    /** Pasirinkto elemento plotis ir (ar) aukštis; neigiamas – nekeičiamas. Apatinis kairysis kampas lieka vietoje. */
    private void resizeSelected(double w, double h) {
        if (selected < 0) return;
        DesignElement e = elements.get(selected);
        double[] b = e.bounds();
        double nw = w > 0 ? w : b[2] - b[0], nh = h > 0 ? h : b[3] - b[1];
        if (e.shape() == Shape.CIRCLE) nh = nw;
        elements.set(selected, e.withBox(b[0], b[1], nw, nh));
        commitDesign();
    }

    private void resetRect() {
        Outline o = contour();
        commitContour(Outline.rect(o.vertex(1).x(), o.height()));
        selVertex = selSeg = -1;
    }

    // ---------- Dizaino veiksmai ----------

    // ---------- Variantai ----------

    private void showVariants(java.awt.Component anchor) {
        if (spec == null) return;
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        javax.swing.JMenuItem save = new javax.swing.JMenuItem("Išsaugoti dabartinį kaip variantą…", Icons.of(Icons.Kind.VARIANTS, 16));
        save.addActionListener(e -> saveVariant());
        m.add(save);
        List<lt.duru.braizytojas.model.DesignVariant> vs = spec.variants();
        javax.swing.JMenuItem cmp = new javax.swing.JMenuItem("Palyginti variantus…");
        cmp.addActionListener(e -> compareVariants());
        cmp.setEnabled(!vs.isEmpty());
        m.add(cmp);
        if (!vs.isEmpty()) m.addSeparator();
        for (int i = 0; i < vs.size(); i++) {
            int k = i;
            lt.duru.braizytojas.model.DesignVariant v = vs.get(i);
            javax.swing.JMenu sub = new javax.swing.JMenu(v.name() + "  (" + v.design().size() + " el.)");
            sub.setIcon(variantIcon(v, 22, 34));
            javax.swing.JMenuItem load = new javax.swing.JMenuItem("Įkelti (Ctrl+Z – grąžinti dabartinį)");
            load.addActionListener(e -> loadVariant(k));
            javax.swing.JMenuItem over = new javax.swing.JMenuItem("Perrašyti dabartiniu dizainu");
            over.addActionListener(e -> {
                List<lt.duru.braizytojas.model.DesignVariant> n = new ArrayList<>(spec.variants());
                n.set(k, lt.duru.braizytojas.model.DesignVariant.of(v.name(), spec));
                variantsChanged(n, "Variantas „" + v.name() + "“ perrašytas.");
            });
            javax.swing.JMenuItem ren = new javax.swing.JMenuItem("Pervadinti…");
            ren.addActionListener(e -> {
                String name = JOptionPane.showInputDialog(this, "Varianto pavadinimas:", v.name());
                if (name == null || name.isBlank()) return;
                List<lt.duru.braizytojas.model.DesignVariant> n = new ArrayList<>(spec.variants());
                n.set(k, v.withName(name));
                variantsChanged(n, "Variantas pervadintas.");
            });
            javax.swing.JMenuItem del = new javax.swing.JMenuItem("Pašalinti", Icons.of(Icons.Kind.DELETE, 16));
            del.addActionListener(e -> {
                if (JOptionPane.showConfirmDialog(this, "Pašalinti variantą „" + v.name() + "“?", "Variantai",
                        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
                List<lt.duru.braizytojas.model.DesignVariant> n = new ArrayList<>(spec.variants());
                n.remove(k);
                variantsChanged(n, "Variantas pašalintas.");
            });
            sub.add(load);
            sub.add(over);
            sub.add(ren);
            sub.addSeparator();
            sub.add(del);
            m.add(sub);
        }
        m.show(anchor, 0, anchor.getHeight());
    }

    // ---------- Fono paveikslėlis ----------

    /** Fono paveikslėlis (įkeliamas vieną kartą pagal kelią) arba {@code null}. */
    private java.awt.image.BufferedImage bgImage() {
        lt.duru.braizytojas.model.Background b = spec == null ? null : spec.background();
        if (b == null) return null;
        if (!b.path().equals(bgImagePath)) {
            bgImagePath = b.path();
            try {
                bgImage = javax.imageio.ImageIO.read(new java.io.File(b.path()));
            } catch (java.io.IOException | RuntimeException e) {
                bgImage = null;
            }
            if (bgImage == null) hint("Fono paveikslėlis nerastas: " + b.path());
        }
        return bgImage;
    }

    private void applyBackground(lt.duru.braizytojas.model.Background b) {
        spec.setBackground(b);
        changed();
        canvas.repaint();
    }

    private void showBackgroundMenu(java.awt.Component anchor) {
        if (spec == null) return;
        lt.duru.braizytojas.model.Background b = spec.background();
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        javax.swing.JMenuItem load = new javax.swing.JMenuItem("Įkelti paveikslėlį…");
        load.addActionListener(e -> loadBackground());
        m.add(load);
        javax.swing.JMenuItem fit = new javax.swing.JMenuItem("Pritaikyti prie varčios");
        fit.addActionListener(e -> fitBackground());
        javax.swing.JCheckBoxMenuItem edit = new javax.swing.JCheckBoxMenuItem("Tempti ir keisti dydį (pele, ratuku)", bgEdit);
        edit.addActionListener(e -> {
            bgEdit = edit.isSelected();
            bgCalib = 0;
            hint(bgEdit ? "Fonas: tempkite pele, dydis – už kampo arba ratuku (Shift – smulkiau). Baigti – Esc."
                    : "Fono keitimas išjungtas.");
            canvas.repaint();
        });
        javax.swing.JMenuItem cal = new javax.swing.JMenuItem("Kalibruoti pagal du taškus…");
        cal.addActionListener(e -> {
            bgEdit = false;
            bgCalib = 1;
            bgP1 = null;
            hint("Kalibravimas: spustelėkite pirmą paveikslėlio tašką (pvz. durų kairįjį kraštą); Esc – atšaukti.");
            canvas.repaint();
        });
        javax.swing.JMenu op = new javax.swing.JMenu("Permatomumas");
        javax.swing.ButtonGroup grp = new javax.swing.ButtonGroup();
        for (int pct : new int[] {25, 50, 75, 100}) {
            javax.swing.JRadioButtonMenuItem it = new javax.swing.JRadioButtonMenuItem("Matomumas " + pct + " %",
                    b != null && Math.abs(b.opacity() * 100 - pct) < 1);
            it.addActionListener(e -> applyBackground(spec.background().withOpacity(pct / 100.0)));
            grp.add(it);
            op.add(it);
        }
        javax.swing.JCheckBoxMenuItem vis = new javax.swing.JCheckBoxMenuItem("Rodyti", b == null || b.visible());
        vis.addActionListener(e -> applyBackground(spec.background().withVisible(vis.isSelected())));
        javax.swing.JMenuItem del = new javax.swing.JMenuItem("Pašalinti foną", Icons.of(Icons.Kind.DELETE, 16));
        del.addActionListener(e -> {
            bgEdit = false;
            bgCalib = 0;
            applyBackground(null);
            hint("Fonas pašalintas.");
        });
        for (javax.swing.JMenuItem it : new javax.swing.JMenuItem[] {fit, edit, cal, op, vis, del}) it.setEnabled(b != null);
        m.addSeparator();
        m.add(fit);
        m.add(edit);
        m.add(cal);
        m.add(op);
        m.add(vis);
        m.addSeparator();
        m.add(del);
        m.show(anchor, 0, anchor.getHeight());
    }

    private void loadBackground() {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser(LastDir.get(LastDir.Kind.BACKGROUND));
        fc.setDialogTitle("Kliento eskizas ar nuotrauka");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Paveikslėliai (PNG, JPG, BMP, GIF)",
                "png", "jpg", "jpeg", "bmp", "gif"));
        if (fc.showOpenDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        LastDir.remember(LastDir.Kind.BACKGROUND, fc.getSelectedFile());
        String path = fc.getSelectedFile().getAbsolutePath();
        java.awt.image.BufferedImage im;
        try {
            im = javax.imageio.ImageIO.read(fc.getSelectedFile());
        } catch (java.io.IOException e) {
            im = null;
        }
        if (im == null) {
            JOptionPane.showMessageDialog(this, "Nepavyko perskaityti paveikslėlio.", "Fonas", JOptionPane.ERROR_MESSAGE);
            return;
        }
        bgImage = im;
        bgImagePath = path;
        spec.setBackground(new lt.duru.braizytojas.model.Background(path, 0, 0, 100, 0.5, true));
        fitBackground();
        bgEdit = true;
        hint("Fonas įkeltas ir pritaikytas prie varčios. Tempkite pele, dydis – už kampo arba ratuku; tikslus mastelis – „Kalibruoti“.");
    }

    /** Paveikslėlis sutalpinamas į varčią (išlaikant proporcijas, per vidurį). */
    private void fitBackground() {
        java.awt.image.BufferedImage im = bgImage();
        if (im == null) return;
        DoorGeometry g = geometry();
        double W = g.leafW(), H = g.leafFullH(), ar = (double) im.getHeight() / im.getWidth();
        double w = Math.min(W, H / ar), h = w * ar;
        applyBackground(spec.background().placed((W - w) / 2, (H - h) / 2, w));
    }

    /** Kalibravimas: antras taškas ir tikras atstumas – fonas ištempiamas, pirmas taškas lieka vietoje. */
    private void calibrate(Point2D.Double p2) {
        double d = bgP1.distance(p2);
        bgCalib = 0;
        canvas.repaint();
        if (d < 1) {
            hint("Taškai per arti – kalibravimas atšauktas.");
            return;
        }
        String v = JOptionPane.showInputDialog(this, "Tikras atstumas tarp taškų, mm:", Fmt.mm(Math.round(d)));
        if (v == null) return;
        double real;
        try {
            real = Double.parseDouble(v.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            hint("Neteisingas skaičius: " + v);
            return;
        }
        if (real <= 0) return;
        applyCalibration(p2, real);
    }

    /** Fonas ištempiamas, kad atstumas nuo {@code bgP1} iki {@code p2} būtų {@code real} mm; pirmas taškas lieka vietoje. */
    private void applyCalibration(Point2D.Double p2, double real) {
        double d = bgP1.distance(p2), k = real / d;
        lt.duru.braizytojas.model.Background b = spec.background();
        applyBackground(b.placed(bgP1.x - (bgP1.x - b.x()) * k, bgP1.y - (bgP1.y - b.y()) * k, b.w() * k));
        hint("Fonas sukalibruotas: " + Fmt.mm(Math.round(d)) + " → " + Fmt.mm(real) + " mm.");
    }

    // ---------- Ornamentas ----------

    /** Ornamentas iš DXF ar SVG: įdedamas varčios viduryje kaip frezuojamas griovelis. */
    private void importOrnament() {
        if (spec == null) return;
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser(LastDir.get(LastDir.Kind.ORNAMENT));
        fc.setDialogTitle("Ornamentas (raštas)");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Brėžiniai (DXF, SVG)", "dxf", "svg"));
        if (fc.showOpenDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        LastDir.remember(LastDir.Kind.ORNAMENT, fc.getSelectedFile());
        java.nio.file.Path f = fc.getSelectedFile().toPath();
        lt.duru.braizytojas.model.Ornament o;
        try {
            o = lt.duru.braizytojas.io.OrnamentImport.read(f);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Nepavyko perskaityti: " + e.getMessage(), "Ornamentas", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String name = f.getFileName().toString().replaceAll("\\.[^.]*$", "");
        addOrnament(o, name, f.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".dxf"));
    }

    /**
     * Įdeda ornamentą: DXF (mm) – tikro dydžio, jei telpa į varčią (palikus po 50 mm), kitaip – ir SVG – sutalpinamas
     * į 60 % varčios, išlaikant proporcijas; centruojamas varčioje.
     */
    private void addOrnament(lt.duru.braizytojas.model.Ornament o, String name, boolean realSize) {
        DoorGeometry g = geometry();
        double[] b = o.bounds();
        double ow = Math.max(1, b[2] - b[0]), oh = Math.max(1, b[3] - b[1]);
        double W = g.leafW(), H = g.leafFullH();
        double k = realSize && ow <= W - 100 && oh <= H - 100 ? 1 : Math.min(W * 0.6 / ow, H * 0.6 / oh);
        double nw = ow * k, nh = oh * k;
        lt.duru.braizytojas.model.Ornament placed = o.transformed(k, k, (W - nw) / 2 - b[0] * k, (H - nh) / 2 - b[1] * k);
        DesignElement e = DesignElement.ornament(placed, DesignElement.DEFAULT_TOOL, DesignElement.DEFAULT_DEPTH,
                new DesignElement.Attrs(name, 0, 0, "", -1, 0, false, 0));
        elements.add(e);
        selected = elements.size() - 1;
        multi.clear();
        commitDesign();
        loadProps();
        showCard();
        hint("Ornamentas „" + name + "“: " + o.strokes().size() + " linijų, frezavimo ilgis "
                + String.format(java.util.Locale.forLanguageTag("lt"), "%.2f", e.pathLength() / 1000) + " m, dydis "
                + Fmt.mm(Math.round(nw)) + " × " + Fmt.mm(Math.round(nh)) + " mm" + (k == 1 ? " (tikras)" : "")
                + ". Tempkite, keiskite dydį ar pasukite kaip kitus elementus.");
    }

    // ---------- Dizainų katalogas ----------

    /** Katalogo langas: dizainai su miniatiūromis (kaip atrodys ant šių durų), įrašymas, pritaikymas, tvarkymas. */
    private void showCatalog() {
        if (spec == null) return;
        java.nio.file.Path dir = lt.duru.braizytojas.io.CatalogFile.defaultDir();
        javax.swing.JDialog dlg = new javax.swing.JDialog(this, "Dizainų katalogas", true);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        JButton save = new JButton("Įrašyti dabartinį dizainą…", Icons.of(Icons.Kind.CATALOG, 16));
        save.addActionListener(e -> {
            String name = JOptionPane.showInputDialog(dlg, "Dizaino pavadinimas kataloge:", "Dizainas");
            if (name == null || name.isBlank()) return;
            try {
                lt.duru.braizytojas.io.CatalogFile.add(dir, lt.duru.braizytojas.views.DesignAdapter.capture(name, spec));
                dlg.dispose();
                hint("Dizainas „" + name.trim() + "“ įrašytas į katalogą.");
                showCatalog();
            } catch (java.io.IOException ex) {
                JOptionPane.showMessageDialog(dlg, "Nepavyko įrašyti: " + ex.getMessage(), "Katalogas", JOptionPane.ERROR_MESSAGE);
            }
        });
        top.add(save);
        JButton folder = new JButton("Atidaryti aplanką");
        folder.setToolTipText(dir.toString());
        folder.addActionListener(e -> {
            try {
                java.nio.file.Files.createDirectories(dir);
                java.awt.Desktop.getDesktop().open(dir.toFile());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, dir.toString(), "Katalogo aplankas", JOptionPane.INFORMATION_MESSAGE);
            }
        });
        top.add(folder);
        List<lt.duru.braizytojas.io.CatalogFile.Entry> entries = lt.duru.braizytojas.io.CatalogFile.list(dir);
        JLabel info = new JLabel(entries.isEmpty() ? "Katalogas tuščias – įrašykite dabartinį dizainą."
                : "Miniatiūros – kaip dizainas atrodys ant šių durų (" + Fmt.mm(geometry().leafW()) + " × "
                        + Fmt.mm(geometry().leafFullH()) + " mm varčios).");
        top.add(info);
        JPanel grid = new JPanel(new java.awt.GridLayout(0, 4, 10, 10));
        grid.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        for (lt.duru.braizytojas.io.CatalogFile.Entry en : entries) {
            lt.duru.braizytojas.model.DesignTemplate t = en.template();
            DoorSpec preview = spec.copy();
            lt.duru.braizytojas.views.DesignAdapter.apply(t, preview);
            JPanel card = new JPanel(new BorderLayout(0, 4));
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xB0BEC5)),
                    BorderFactory.createEmptyBorder(6, 6, 6, 6)));
            card.add(new JLabel("<html><b>" + t.name().replace("<", "&lt;") + "</b><br>" + t.design().size() + " el."
                    + (t.inner().isEmpty() ? "" : ", lentų " + t.inner().size()) + "<br>nupieštas "
                    + Fmt.mm(t.leafW()) + " × " + Fmt.mm(t.leafH()) + "</html>"), BorderLayout.NORTH);
            JLabel pic = new JLabel(specIcon(preview, 120, 200));
            pic.setHorizontalAlignment(JLabel.CENTER);
            card.add(pic, BorderLayout.CENTER);
            JPanel btns = new JPanel(new java.awt.GridLayout(1, 3, 3, 0));
            JButton use = new JButton("Pritaikyti");
            use.addActionListener(e -> {
                dlg.dispose();
                applyTemplate(t);
            });
            JButton ren = new JButton("Pervadinti");
            ren.addActionListener(e -> {
                String n = JOptionPane.showInputDialog(dlg, "Naujas pavadinimas:", t.name());
                if (n == null || n.isBlank()) return;
                try {
                    lt.duru.braizytojas.io.CatalogFile.save(t.withName(n), en.file());
                    dlg.dispose();
                    showCatalog();
                } catch (java.io.IOException ex) {
                    JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Katalogas", JOptionPane.ERROR_MESSAGE);
                }
            });
            JButton del = new JButton("Šalinti");
            del.addActionListener(e -> {
                if (JOptionPane.showConfirmDialog(dlg, "Pašalinti „" + t.name() + "“ iš katalogo?", "Katalogas",
                        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
                try {
                    java.nio.file.Files.deleteIfExists(en.file());
                    dlg.dispose();
                    showCatalog();
                } catch (java.io.IOException ex) {
                    JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Katalogas", JOptionPane.ERROR_MESSAGE);
                }
            });
            btns.add(use);
            btns.add(ren);
            btns.add(del);
            card.add(btns, BorderLayout.SOUTH);
            grid.add(card);
        }
        JPanel holder = new JPanel(new BorderLayout());
        holder.add(grid, BorderLayout.NORTH);
        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(holder, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        dlg.getContentPane().add(top, BorderLayout.NORTH);
        dlg.getContentPane().add(sp, BorderLayout.CENTER);
        dlg.setSize(Math.min(1100, java.awt.Toolkit.getDefaultToolkit().getScreenSize().width - 100),
                Math.min(entries.isEmpty() ? 160 : 760, java.awt.Toolkit.getDefaultToolkit().getScreenSize().height - 100));
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    /** Pritaiko katalogo dizainą šioms durims (atšaukiama). */
    private void applyTemplate(lt.duru.braizytojas.model.DesignTemplate t) {
        State before = State.of(spec);
        lt.duru.braizytojas.views.DesignAdapter.apply(t, spec);
        draft = null;
        draftBoards.clear();
        draftInner = null;
        elements.clear();
        elements.addAll(spec.design());
        selected = selVertex = selSeg = -1;
        multi.clear();
        part = null;
        pushed(before);
        hint("Pritaikytas dizainas „" + t.name() + "“ (Ctrl+Z – grąžinti ankstesnį).");
    }

    private void variantsChanged(List<lt.duru.braizytojas.model.DesignVariant> n, String msg) {
        spec.setVariants(n);
        changed();
        hint(msg);
    }

    private void saveVariant() {
        String name = JOptionPane.showInputDialog(this, "Varianto pavadinimas:", "Variantas " + (spec.variants().size() + 1));
        if (name == null || name.isBlank()) return;
        List<lt.duru.braizytojas.model.DesignVariant> n = new ArrayList<>(spec.variants());
        n.add(lt.duru.braizytojas.model.DesignVariant.of(name, spec));
        variantsChanged(n, "Išsaugota kaip „" + name.trim() + "“ – variantų: " + n.size());
    }

    /** Įkelia variantą kaip dabartinį dizainą (atšaukiama). */
    private void loadVariant(int k) {
        if (k < 0 || k >= spec.variants().size()) return;
        lt.duru.braizytojas.model.DesignVariant v = spec.variants().get(k);
        State before = State.of(spec);
        v.applyTo(spec);
        draft = null;
        draftBoards.clear();
        elements.clear();
        elements.addAll(spec.design());
        selected = selVertex = selSeg = -1;
        multi.clear();
        part = null;
        canvas.needsFit = true;
        pushed(before);
        hint("Įkeltas variantas „" + v.name() + "“ (Ctrl+Z – grąžinti ankstesnį).");
    }

    /** Varianto miniatiūra: varčios kontūras ir elementai. */
    private javax.swing.ImageIcon variantIcon(lt.duru.braizytojas.model.DesignVariant v, int w, int h) {
        DoorSpec c = spec.copy();
        v.applyTo(c);
        return specIcon(c, w, h);
    }

    /** Varčios miniatiūra: kontūras, karkaso lentos ir elementai. */
    private static javax.swing.ImageIcon specIcon(DoorSpec c, int w, int h) {
        DoorGeometry g = DoorGeometry.of(c);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        Outline leaf = g.leafLocal();
        double[] b = leaf.bounds();
        double sc = Math.min((w - 2) / (b[2] - b[0]), (h - 2) / (b[3] - b[1]));
        AffineTransform at = new AffineTransform();
        at.translate((w - (b[2] - b[0]) * sc) / 2, h - 1 - ((h - 2) - (b[3] - b[1]) * sc) / 2);
        at.scale(sc, -sc);
        at.translate(-b[0], -b[1]);
        java.awt.Shape ls = at.createTransformedShape(leaf.path());
        g2.setColor(LEAF);
        g2.fill(ls);
        // Karkaso lentos (staktos koordinatės → varčios)
        g2.setColor(WOOD_EDGE);
        g2.setStroke(new BasicStroke(0.8f));
        AffineTransform fa = new AffineTransform(at);
        fa.translate(-g.leafLeft(), -g.leafBottom());
        // Rėminės ar įstiklintos varčios filingai ir stiklas
        for (DoorGeometry.Rect r : g.panels()) {
            g2.setColor(PANEL_FILL);
            g2.fill(fa.createTransformedShape(new Rectangle2D.Double(r.x(), r.y(), r.w(), r.h())));
        }
        if (g.glass() != null) {
            g2.setColor(GLASS_FILL);
            g2.fill(fa.createTransformedShape(new Rectangle2D.Double(g.glass().x(), g.glass().y(), g.glass().w(), g.glass().h())));
        }
        g2.setColor(WOOD_EDGE);
        Outline inn = lt.duru.braizytojas.views.LeafFrame.inner(c, g);
        if (inn != null) g2.draw(fa.createTransformedShape(inn.path()));
        List<double[]> bl = new ArrayList<>(lt.duru.braizytojas.views.LeafFrame.boards(c, g));
        bl.addAll(lt.duru.braizytojas.views.LeafFrame.bevel(c, g));
        for (double[] l : bl) g2.draw(fa.createTransformedShape(new Line2D.Double(l[0], l[1], l[2], l[3])));
        for (DesignElement e : c.design()) {
            java.awt.Shape sh = at.createTransformedShape(e.region());
            g2.setColor(switch (e.kind()) {
                case GLASS -> GLASS_FILL;
                case GROOVE -> GROOVE;
                case STRIP -> STRIP_FILL;
                case PROFILE -> PROFILE_FILL;
                case INSERT -> INSERT_FILL;
                case HANDLE -> HANDLE_FILL;
                default -> PANEL_FILL;
            });
            g2.fill(sh);
            g2.setColor(WOOD_EDGE);
            g2.draw(sh);
            for (Area a : e.barAreas()) g2.draw(at.createTransformedShape(a));
        }
        g2.setColor(WOOD_EDGE);
        g2.draw(ls);
        g2.dispose();
        return new javax.swing.ImageIcon(img);
    }

    /** Variantai šalia vienas kito: miniatiūra, pavadinimas, elementų skaičius ir „Įkelti“. */
    private void compareVariants() {
        List<lt.duru.braizytojas.model.DesignVariant> vs = spec.variants();
        if (vs.isEmpty()) return;
        javax.swing.JDialog dlg = new javax.swing.JDialog(this, "Dizaino variantai", true);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
        for (int i = 0; i < vs.size(); i++) {
            int k = i;
            lt.duru.braizytojas.model.DesignVariant v = vs.get(i);
            JPanel card = new JPanel(new BorderLayout(0, 4));
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xB0BEC5)),
                    BorderFactory.createEmptyBorder(6, 6, 6, 6)));
            JLabel pic = new JLabel(variantIcon(v, 120, 200));
            card.add(pic, BorderLayout.CENTER);
            long glass = v.design().stream().filter(e -> e.kind() == Kind.GLASS).count();
            card.add(new JLabel("<html><b>" + v.name().replace("<", "&lt;") + "</b><br>" + v.design().size() + " el., stiklų "
                    + glass + "<br>" + v.construction() + "</html>"), BorderLayout.NORTH);
            JButton load = new JButton("Įkelti");
            load.addActionListener(e -> {
                dlg.dispose();
                loadVariant(k);
            });
            card.add(load, BorderLayout.SOUTH);
            row.add(card);
        }
        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(row, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        sp.setBorder(null);
        dlg.getContentPane().add(sp);
        dlg.pack();
        dlg.setSize(Math.min(dlg.getWidth() + 20, 1200), dlg.getHeight() + 30);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    /** Visi pasirinkti elementai (indeksai didėjimo tvarka). */
    private List<Integer> selection() {
        java.util.TreeSet<Integer> out = new java.util.TreeSet<>();
        if (selected >= 0 && selected < elements.size()) {
            out.add(selected);
            for (int i : multi) {
                if (i < elements.size()) out.add(i);
            }
        }
        return new ArrayList<>(out);
    }

    /** Prie pasirinkimo prideda visus elemento {@code i} grupės narius. */
    private void addGroup(int i) {
        int g = elements.get(i).attrs().group();
        if (g == 0) return;
        for (int k = 0; k < elements.size(); k++) {
            if (k != selected && elements.get(k).attrs().group() == g) multi.add(k);
        }
    }

    /** Pasirenka vieną elementą (su jo grupe). */
    private void selectOne(int i) {
        selected = i;
        multi.clear();
        selBoards.clear();
        selVertex = selSeg = -1;
        addGroup(i);
        selectionHint();
    }

    /** Shift ar Ctrl + spustelėjimas: elementas (su grupe) pridedamas arba išimamas. */
    private void toggleSelect(int i) {
        List<Integer> sel = selection();
        selVertex = selSeg = -1;
        if (sel.contains(i)) {
            int g = elements.get(i).attrs().group();
            List<Integer> drop = new ArrayList<>();
            for (int k : sel) {
                if (k == i || (g != 0 && elements.get(k).attrs().group() == g)) drop.add(k);
            }
            multi.removeAll(drop);
            if (drop.contains(selected)) selected = multi.isEmpty() ? -1 : multi.pollFirst();
        } else if (selected < 0) {
            selected = i; // lentos lieka pasirinktos
            multi.clear();
            addGroup(i);
        } else {
            multi.add(i);
            addGroup(i);
        }
        selectionHint();
    }

    /** Pasirinktos vidinės lentos (galiojantys indeksai didėjimo tvarka); ne laisvame dizaine – nėra. */
    private List<Integer> boardSelection() {
        if (spec == null || !spec.freeDesign()) {
            selBoards.clear();
            return List.of();
        }
        int n = spec.innerBoards().size();
        selBoards.removeIf(k -> k >= n);
        return new ArrayList<>(selBoards);
    }

    /** Shift ar Ctrl + spustelėjimas ant vidinės lentos: pridedama arba išimama. */
    private void toggleBoard(int k) {
        if (!spec.freeDesign()) return;
        if (!selBoards.remove(k)) selBoards.add(k);
        selVertex = selSeg = -1;
        selectionHint();
    }

    /** Skydelio lentų plotis ar nuožulnumas – visoms pasirinktoms lentoms (keičiama tik tai, kas pakeista). */
    private void applyBoards() {
        if (updating) return;
        List<Integer> bs = boardSelection();
        if (bs.isEmpty()) return;
        double w = d(bW);
        boolean bev = bBevel.isSelected();
        boolean wCh = Math.abs(w - bWShown) > 1e-6, bevCh = bev != bBevelShown;
        if (!wCh && !bevCh) return;
        if (bevCh) {
            // Nuožulnumas – visiems laukams prie pasirinktų lentų (visos tų laukų sienos)
            List<List<double[]>> cells = new ArrayList<>();
            for (int k : bs) for (List<double[]> c : cellsAtBoard(k)) {
                if (cells.stream().noneMatch(x -> java.util.Arrays.equals(cellBounds(x), cellBounds(c)))) cells.add(c);
            }
            setCellsBevel(cells, bev, () -> {
                List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
                for (int k : bs) n.set(k, n.get(k).withBevel(true));
                spec.setInnerBoards(n);
            });
            return;
        }
        setBoardsWidth(bs, w);
    }

    /** Lentų {@code bs} plotis – visoms vienodas (centrai lieka vietoje), vienas atšaukimo žingsnis. */
    private void setBoardsWidth(List<Integer> bs, double w) {
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
        for (int k : bs) n.set(k, n.get(k).withWidth(w));
        spec.setInnerBoards(n);
        refitCells(fc);
        pushed(before);
        hint("Lentų plotis " + Fmt.mm(w) + " mm" + (bs.size() > 1 ? " – pakeista lentų: " + bs.size() : ""));
    }

    /** Lentos plotis įvedus skaičių: jei lenta pasirinkta kartu su kitomis – visoms pasirinktoms. */
    private void setInnerWidth(int k, double w) {
        List<Integer> bs = boardSelection();
        if (spec.freeDesign() && bs.contains(k) && bs.size() > 1) setBoardsWidth(bs, w);
        else setInner(k, LeafFrameInner(k).withWidth(w));
    }

    private lt.duru.braizytojas.model.InnerBoard LeafFrameInner(int k) {
        return lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, DoorGeometry.of(spec)).get(k);
    }

    /**
     * Pasirinkti elementai ir lentos pastumiami per {@code dx}, {@code dy} (vienas atšaukimo žingsnis); lentas
     * užpildantys stiklai ir filingai seka lentas.
     */
    private void moveSelection(double dx, double dy) {
        List<Integer> bs = boardSelection();
        if (bs.isEmpty()) return;
        State before = State.of(spec);
        Map<Integer, List<double[]>> fc = filledCells();
        for (int k : selection()) {
            if (!elements.get(k).locked()) elements.set(k, elements.get(k).moved(dx, dy));
        }
        spec.setDesign(elements);
        List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
        for (int k : bs) n.set(k, n.get(k).withPos(n.get(k).pos() + (n.get(k).vertical() ? dx : dy)));
        spec.setInnerBoards(n);
        refitCells(fc);
        pushed(before);
    }

    private void selectionHint() {
        int n = selection().size(), nb = boardSelection().size();
        if (nb > 0) {
            hint((n > 0 ? "Pasirinkta elementų: " + n + ", lentų: " + nb : "Pasirinkta lentų: " + nb)
                    + "  ·  tempkite kartu, rodyklės – stumti, Delete – šalinti; plotis ir nuožulnumas – dešinėje");
            return;
        }
        if (n > 1) hint("Pasirinkta elementų: " + n + "  ·  tempkite kartu, kampai – dydis, rodyklės – stumti, Ctrl+G – grupuoti, Delete – šalinti");
    }

    private void selectAll() {
        if (elements.isEmpty() && (!spec.freeDesign() || spec.innerBoards().isEmpty())) return;
        if (elements.isEmpty()) {
            setTool(Tool.SELECT);
            selected = -1;
            multi.clear();
            for (int k = 0; k < spec.innerBoards().size(); k++) selBoards.add(k);
            selectionHint();
            loadProps();
            showCard();
            canvas.repaint();
            return;
        }
        setTool(Tool.SELECT);
        selected = 0;
        multi.clear();
        for (int i = 1; i < elements.size(); i++) multi.add(i);
        if (spec.freeDesign()) for (int k = 0; k < spec.innerBoards().size(); k++) selBoards.add(k);
        selVertex = selSeg = -1;
        selectionHint();
        loadProps();
        showCard();
        canvas.repaint();
    }

    private int nextGroup() {
        int g = 0;
        for (DesignElement e : elements) g = Math.max(g, e.attrs().group());
        return g + 1;
    }

    /** Įdeda elementų kopijas, pastumtas per dx, dy; grupės gauna naujus numerius. Naujieji pasirenkami. */
    private void pasteElements(List<DesignElement> src, double dx, double dy) {
        if (src.isEmpty()) return;
        Map<Integer, Integer> groups = new java.util.HashMap<>();
        int next = nextGroup();
        multi.clear();
        selected = -1;
        multi.clear();
        for (DesignElement e : src) {
            DesignElement.Attrs a = e.attrs().withLocked(false);
            if (a.group() != 0) {
                Integer ng = groups.get(a.group());
                if (ng == null) {
                    ng = next++;
                    groups.put(a.group(), ng);
                }
                a = a.withGroup(ng);
            }
            elements.add(e.withAttrs(a).moved(dx, dy));
            int i = elements.size() - 1;
            if (selected < 0) selected = i;
            else multi.add(i);
        }
        selVertex = selSeg = -1;
        commitDesign();
        selectionHint();
    }

    private List<DesignElement> selectedElements() {
        List<DesignElement> out = new ArrayList<>();
        for (int k : selection()) out.add(elements.get(k));
        return out;
    }

    private void duplicate() {
        double st = Math.max(stepMm(), 20);
        pasteElements(selectedElements(), st, st);
    }

    private void copySelection() {
        List<DesignElement> src = selectedElements();
        if (src.isEmpty()) return;
        clipboard.clear();
        clipboard.addAll(src);
        pasteCount = 0;
        hint("Nukopijuota elementų: " + src.size() + " – Ctrl+V įklijuoja");
    }

    private void paste() {
        if (clipboard.isEmpty()) {
            hint("Pirmiausia nukopijuokite elementus (Ctrl+C).");
            return;
        }
        pasteCount++;
        double st = Math.max(stepMm(), 20) * pasteCount;
        setTool(Tool.SELECT);
        pasteElements(clipboard, st, st);
    }

    private void group() {
        List<Integer> sel = selection();
        if (sel.size() < 2) {
            hint("Grupei pasirinkite bent du elementus: Shift + spustelėjimas arba rėmelis pele.");
            return;
        }
        int g = nextGroup();
        for (int k : sel) elements.set(k, elements.get(k).withAttrs(elements.get(k).attrs().withGroup(g)));
        commitDesign();
        hint("Sugrupuota elementų: " + sel.size() + " – spustelėjus vieną, pasirenkami visi");
    }

    private void ungroup() {
        List<Integer> sel = selection();
        if (sel.isEmpty()) return;
        for (int k : sel) elements.set(k, elements.get(k).withAttrs(elements.get(k).attrs().withGroup(0)));
        commitDesign();
        hint("Grupė išardyta.");
    }

    private void toggleLock() {
        List<Integer> sel = selection();
        if (sel.isEmpty()) return;
        boolean lock = !elements.get(selected).locked();
        for (int k : sel) elements.set(k, elements.get(k).withAttrs(elements.get(k).attrs().withLocked(lock)));
        commitDesign();
        hint(lock ? "Užrakinta – pele nejudinama (Ctrl+L – atrakinti)." : "Atrakinta.");
    }

    /** Pasirinktų elementų bendros ribos (su pasukimu). */
    private double[] selectionBounds(List<Integer> sel) {
        double[] r = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int k : sel) {
            double[] f = elements.get(k).footprint();
            r[0] = Math.min(r[0], f[0]);
            r[1] = Math.min(r[1], f[1]);
            r[2] = Math.max(r[2], f[2]);
            r[3] = Math.max(r[3], f[3]);
        }
        return r;
    }

    /**
     * Elementas, perkeltas ir ištemptas kartu su ribomis {@code a} → {@code b} (minX, minY, maxX, maxY): centras ir
     * matmenys keičiami tuo pačiu santykiu. Apskritimas lieka apskritimu, pasuktas 90° – plotis ir aukštis sukeičiami.
     */
    private static DesignElement scaledInto(DesignElement e, double[] a, double[] b) {
        double sx = (b[2] - b[0]) / Math.max(1e-9, a[2] - a[0]), sy = (b[3] - b[1]) / Math.max(1e-9, a[3] - a[1]);
        double cx = e.x() + e.w() / 2, cy = e.y() + e.h() / 2;
        double ncx = b[0] + (cx - a[0]) * sx, ncy = b[1] + (cy - a[1]) * sy;
        double ang = Math.abs(e.angle()) % 180;
        boolean swap = ang > 45 && ang < 135;
        double kw = swap ? sy : sx, kh = swap ? sx : sy;
        double nw = e.w() * kw, nh = e.h() * kh;
        if (e.shape() == Shape.CIRCLE) {
            double k = Math.sqrt(sx * sy);
            nw = e.w() * k;
            nh = e.h() * k;
        }
        double nr = e.r() * Math.min(kw, kh), nrise = e.rise() * kh;
        return e.with(e.kind(), e.shape(), ncx - nw / 2, ncy - nh / 2, nw, nh, nr, nrise, e.tool(), e.depth())
                .withAttrs(e.attrs());
    }

    /** Pasirinktų elementų bendros ribos tampa {@code b}: neužrakinti elementai perkeliami ir ištempiami. */
    private boolean scaleSelection(List<Integer> sel, double[] b) {
        double[] a = selectionBounds(sel);
        boolean any = false;
        for (int k : sel) {
            DesignElement e = elements.get(k);
            if (e.locked()) continue;
            elements.set(k, scaledInto(e, a, b));
            any = true;
        }
        return any;
    }

    /**
     * Lygiavimas: 0 – kairė, 1 – vidurys horizontaliai, 2 – dešinė, 3 – apačia, 4 – vidurys vertikaliai, 5 – viršus.
     * Keli elementai lygiuojami tarpusavyje, vienas – pagal varčios kraštus.
     */
    private void align(int mode) {
        List<Integer> sel = selection();
        if (sel.isEmpty()) {
            hint("Pasirinkite elementą ar kelis (Shift + spustelėjimas arba rėmelis pele).");
            return;
        }
        double[] ref;
        if (sel.size() == 1) {
            DoorGeometry g = geometry();
            ref = new double[] {0, 0, g.leafW(), g.leafFullH()};
        } else {
            ref = selectionBounds(sel);
        }
        boolean any = false;
        for (int k : sel) {
            DesignElement e = elements.get(k);
            if (e.locked()) continue;
            double[] f = e.footprint();
            double dx = switch (mode) {
                case 0 -> ref[0] - f[0];
                case 1 -> (ref[0] + ref[2]) / 2 - (f[0] + f[2]) / 2;
                case 2 -> ref[2] - f[2];
                default -> 0;
            };
            double dy = switch (mode) {
                case 3 -> ref[1] - f[1];
                case 4 -> (ref[1] + ref[3]) / 2 - (f[1] + f[3]) / 2;
                case 5 -> ref[3] - f[3];
                default -> 0;
            };
            dx = Math.round(dx * 10) / 10.0;
            dy = Math.round(dy * 10) / 10.0;
            if (dx != 0 || dy != 0) {
                elements.set(k, e.moved(dx, dy));
                any = true;
            }
        }
        if (any) commitDesign();
    }

    /** Vienodi tarpai tarp pasirinktų elementų (kraštiniai lieka vietoje). */
    private void distribute(boolean horiz) {
        List<Integer> sel = new ArrayList<>(selection());
        if (sel.size() < 3) {
            hint("Vienodiems tarpams pasirinkite bent 3 elementus.");
            return;
        }
        int a = horiz ? 0 : 1, b = horiz ? 2 : 3;
        sel.sort(java.util.Comparator.comparingDouble(k -> elements.get(k).footprint()[a]));
        double first = elements.get(sel.get(0)).footprint()[a];
        double last = elements.get(sel.get(sel.size() - 1)).footprint()[b];
        double sum = 0;
        for (int k : sel) {
            double[] f = elements.get(k).footprint();
            sum += f[b] - f[a];
        }
        double gap = (last - first - sum) / (sel.size() - 1);
        double pos = first;
        for (int k : sel) {
            DesignElement e = elements.get(k);
            double[] f = e.footprint();
            double d = Math.round((pos - f[a]) * 10) / 10.0;
            if (!e.locked() && d != 0) elements.set(k, horiz ? e.moved(d, 0) : e.moved(0, d));
            pos += (f[b] - f[a]) + gap;
        }
        commitDesign();
        hint("Tarpai tarp elementų: " + Fmt.mm(Math.round(gap * 10) / 10.0) + " mm");
    }

    private void mirror() {
        List<Integer> sel = selection();
        if (sel.isEmpty()) return;
        for (int k : sel) {
            if (!elements.get(k).locked()) elements.set(k, elements.get(k).mirrored(geometry().leafW()));
        }
        commitDesign();
    }

    private void center() {
        List<Integer> sel = selection();
        if (sel.isEmpty()) return;
        double[] b = selectionBounds(sel);
        double dx = geometry().leafW() / 2 - (b[0] + b[2]) / 2;
        for (int k : sel) {
            if (!elements.get(k).locked()) elements.set(k, elements.get(k).moved(dx, 0));
        }
        commitDesign();
    }

    private void deleteSelected() {
        if (spec != null && selWindow >= 0 && selWindow < spec.windows().size()) {
            State before = State.of(spec);
            List<lt.duru.braizytojas.model.WindowUnit> list = new ArrayList<>(spec.windows());
            list.remove(selWindow);
            spec.setWindows(list);
            selWindow = -1;
            pushed(before);
            showCard();
            return;
        }
        List<Integer> sel = selection();
        List<Integer> bsel = boardSelection();
        if (!bsel.isEmpty()) {
            // Lentos (ir pasirinkti elementai) šalinami vienu žingsniu; lentas užpildžiusieji seka likusias
            State before = State.of(spec);
            int kept = 0;
            for (int k = sel.size() - 1; k >= 0; k--) {
                if (elements.get(sel.get(k)).locked()) kept++;
                else elements.remove((int) sel.get(k));
            }
            spec.setDesign(elements);
            Map<Integer, List<double[]>> fc = filledCells();
            List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
            for (int k = bsel.size() - 1; k >= 0; k--) n.remove((int) bsel.get(k));
            spec.setInnerBoards(n);
            selected = selVertex = selSeg = -1;
            multi.clear();
            selBoards.clear();
            refitCells(fc);
            pushed(before);
            hint("Pašalinta lentų: " + bsel.size() + (sel.size() > kept ? ", elementų: " + (sel.size() - kept) : "")
                    + (kept > 0 ? " (užrakinti elementai liko)" : "") + ". Ctrl+Z – grąžinti.");
            return;
        }
        if (sel.isEmpty()) return;
        int removed = 0;
        for (int k = sel.size() - 1; k >= 0; k--) {
            int i = sel.get(k);
            if (elements.get(i).locked()) continue;
            elements.remove(i);
            removed++;
        }
        selected = -1;
        multi.clear();
        multi.clear();
        if (removed > 0) commitDesign();
        else {
            loadProps();
            showCard();
            canvas.repaint();
        }
        if (removed < sel.size()) hint("Užrakinti elementai nepašalinti (atrakinti – Ctrl+L).");
    }

    private void clearAll() {
        if (elements.isEmpty()) return;
        if (JOptionPane.showConfirmDialog(this, "Pašalinti visus dizaino elementus?", "Dizainas",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        elements.clear();
        selected = -1;
        multi.clear();
        commitDesign();
    }

    // ---------- Savybės ----------

    private void loadProps() {
        loadPartProps();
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

            List<Integer> bsel = boardSelection();
            if (!bsel.isEmpty()) {
                List<lt.duru.braizytojas.model.InnerBoard> ib = spec.innerBoards();
                bWShown = ib.get(bsel.get(0)).width();
                bBevelShown = bsel.stream().allMatch(k -> ib.get(k).bevel() && cellsAtBoard(k).stream().noneMatch(this::cellFlat));
                boolean same = bsel.stream().allMatch(k -> Math.abs(ib.get(k).width() - bWShown) < 1e-6);
                bW.setValue(bWShown);
                bBevel.setSelected(bBevelShown);
                long nv = bsel.stream().filter(k -> ib.get(k).vertical()).count();
                bInfo.setText("<html>Pasirinkta lentų: " + bsel.size() + " (vertikalių " + nv + ", horizontalių "
                        + (bsel.size() - nv) + ")" + (same ? "" : "<br>Pločiai skirtingi – įvestas plotis bus visoms") + "</html>");
            }
            boolean he = selected >= 0 && selected < elements.size();
            for (java.awt.Component c : elemBox.getComponents()) c.setEnabled(he);
            boolean glassSel = he && elements.get(selected).kind() == Kind.GLASS;
            if (glassSel) eBars.load(elements.get(selected).attrs().bars());
            if (eBars.isVisible() != glassSel) {
                eBars.setVisible(glassSel);
                propPanel.revalidate();
            }
            if (he) {
                DesignElement e = elements.get(selected);
                pKind.setSelectedItem(e.kind());
                pShape.setSelectedItem(e.shape());
                pShape.setEnabled(e.shape() != Shape.PATH);
                pX.setValue(e.x());
                pY.setValue(e.y());
                pW.setValue(e.w());
                pH.setValue(e.h());
                pR.setValue(e.r());
                pRise.setValue(e.rise());
                pTool.setValue(e.tool());
                pDepth.setValue(e.depth());
                DesignElement.Attrs a = e.attrs();
                if (!pName.isFocusOwner()) pName.setText(a.name());
                if (!pMat.isFocusOwner()) pMat.setText(a.material());
                pAngle.setValue(a.angle());
                pThick.setValue(a.thickness());
                pBeadW.setValue(a.beadW());
                pBeadH.setValue(a.beadH());
                pStroke.setValue(a.stroke());
                pLocked.setSelected(a.locked());
                pColorValue = a.color();
                pColor.setIcon(a.color() >= 0 ? swatch(new Color(a.color())) : null);
                pColor.setText(a.color() >= 0 ? "" : "rinktis…");
                pR.setEnabled(e.shape() == Shape.RECT);
                pRise.setEnabled(e.shape() == Shape.ARCH);
                pH.setEnabled(e.shape() != Shape.CIRCLE);
                int ns = selection().size();
                int grp = e.attrs().group();
                if (ns > 1) {
                    // Keli elementai: X, Y, plotis, aukštis – bendros ribos
                    double[] u = selectionBounds(selection());
                    pX.setValue(Math.round(u[0] * 10) / 10.0);
                    pY.setValue(Math.round(u[1] * 10) / 10.0);
                    pW.setValue(Math.round((u[2] - u[0]) * 10) / 10.0);
                    pH.setValue(Math.round((u[3] - u[1]) * 10) / 10.0);
                    pH.setEnabled(true);
                    pR.setEnabled(true);
                    pRise.setEnabled(true);
                }
                selInfo.setText(ns > 1 ? "<html>Pasirinkta elementų: " + ns + ". X, Y, plotis ir aukštis – visų kartu; "
                        + "kitos pakeistos savybės – visiems.</html>"
                        : grp != 0 ? "Elementas " + (selected + 1) + " – grupėje " + grp : "Elementas " + (selected + 1));
                pTool.setEnabled(e.kind() == Kind.GROOVE || e.kind() == Kind.PROFILE);
                pTool.setToolTipText(e.kind() == Kind.PROFILE ? "Profilio juostos plotis, mm" : "Frezos plotis, mm");
                pDepth.setEnabled(e.kind() == Kind.GROOVE || e.kind() == Kind.INSERT);
                pBeadW.setEnabled(e.kind() == Kind.GLASS);
                pBeadH.setEnabled(e.kind() == Kind.GLASS && a.beads());
                pDepth.setToolTipText(e.kind() == Kind.INSERT ? "Įdėklo kišenės gylis varčioje, mm" : "Griovelio gylis, mm");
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
        if (selection().size() > 1) {
            applyMulti();
            return;
        }
        Kind k = (Kind) pKind.getSelectedItem();
        Shape sh = elements.get(selected).shape() == Shape.PATH ? Shape.PATH : (Shape) pShape.getSelectedItem();
        if (sh == Shape.LINE && k != Kind.GROOVE && k != Kind.PROFILE) sh = Shape.RECT; // linija – grioveliui ir profiliui
        DesignElement old = elements.get(selected);
        DesignElement.Attrs a = new DesignElement.Attrs(pName.getText().replace('\n', ' '), d(pAngle), d(pThick),
                pMat.getText().replace('\n', ' '), pColorValue,
                d(pStroke), pLocked.isSelected(), old.attrs().group(), k == Kind.GLASS ? d(pBeadW) : 0,
                k == Kind.GLASS && d(pBeadW) > 0 ? (d(pBeadH) > 0 ? d(pBeadH) : 15) : 0,
                k == Kind.GLASS ? old.attrs().bars() : null);
        DesignElement e = old.with(k, sh, d(pX), d(pY), d(pW), d(pH), d(pR), d(pRise), d(pTool), d(pDepth)).withAttrs(a);
        if (e.equals(old)) return;
        if (e.shape() == Shape.ARCH && e.rise() == 0) e = e.with(k, sh, e.x(), e.y(), e.w(), e.h(), e.r(),
                Math.min(e.width() / 2, e.height() / 3), e.tool(), e.depth());
        elements.set(selected, e);
        commitDesign();
    }

    /**
     * Keli pasirinkti elementai: X, Y, plotis ir aukštis – visų bendros ribos (perkeliama ir ištempiama kartu); kitos
     * pakeistos savybės (rūšis, forma, frezos plotis, gylis, medžiaga, spalva, storis…) pritaikomos visiems pasirinktiems.
     * Pavadinimas keičiamas tik skydelyje rodomam elementui.
     */
    private void applyMulti() {
        List<Integer> sel = selection();
        double[] u = selectionBounds(sel);
        double nx = d(pX), ny = d(pY), nw = Math.max(1, d(pW)), nh = Math.max(1, d(pH));
        if (Math.abs(nx - u[0]) > 0.05 || Math.abs(ny - u[1]) > 0.05 || Math.abs(nw - (u[2] - u[0])) > 0.05
                || Math.abs(nh - (u[3] - u[1])) > 0.05) {
            if (scaleSelection(sel, new double[] {nx, ny, nx + nw, ny + nh})) commitDesign();
            else hint("Pasirinkti elementai užrakinti.");
            return;
        }
        DesignElement p = elements.get(selected);
        DesignElement.Attrs pa = p.attrs();
        Kind k = (Kind) pKind.getSelectedItem();
        Shape sh = (Shape) pShape.getSelectedItem();
        boolean kindCh = k != p.kind(), shapeCh = p.shape() != Shape.PATH && sh != p.shape();
        boolean rCh = d(pR) != p.r(), riseCh = d(pRise) != p.rise(), toolCh = d(pTool) != p.tool(), depthCh = d(pDepth) != p.depth();
        boolean angCh = d(pAngle) != pa.angle(), thCh = d(pThick) != pa.thickness(), strokeCh = d(pStroke) != pa.stroke();
        boolean matCh = !pMat.getText().replace('\n', ' ').equals(pa.material()), colCh = pColorValue != pa.color();
        boolean lockCh = pLocked.isSelected() != pa.locked(), bwCh = d(pBeadW) != pa.beadW(), bhCh = d(pBeadH) != pa.beadH();
        boolean nameCh = !pName.getText().replace('\n', ' ').equals(pa.name());
        if (!(kindCh || shapeCh || rCh || riseCh || toolCh || depthCh || angCh || thCh || strokeCh || matCh || colCh || lockCh
                || bwCh || bhCh || nameCh)) return;
        int changed = 0;
        for (int i : sel) {
            DesignElement o = elements.get(i);
            DesignElement.Attrs oa = o.attrs();
            Shape s2 = shapeCh && o.shape() != Shape.PATH ? sh : o.shape();
            Kind k2 = kindCh ? k : o.kind();
            // Linija – tik grioveliui ir profiliui; ornamentas – griovelis
            if (s2 == Shape.LINE && k2 != Kind.GROOVE && k2 != Kind.PROFILE) {
                if (shapeCh && !kindCh) s2 = o.shape();
                else k2 = o.kind();
            }
            if (s2 == Shape.PATH) k2 = o.kind();
            double bw = k2 == Kind.GLASS ? (bwCh ? d(pBeadW) : oa.beadW()) : 0;
            double bh = k2 == Kind.GLASS && bw > 0 ? (bhCh ? d(pBeadH) : oa.beadH() > 0 ? oa.beadH() : 15) : 0;
            DesignElement.Attrs na = new DesignElement.Attrs(i == selected && nameCh ? pName.getText().replace('\n', ' ') : oa.name(),
                    angCh ? d(pAngle) : oa.angle(), thCh ? d(pThick) : oa.thickness(),
                    matCh ? pMat.getText().replace('\n', ' ') : oa.material(), colCh ? pColorValue : oa.color(),
                    strokeCh ? d(pStroke) : oa.stroke(), lockCh ? pLocked.isSelected() : oa.locked(), oa.group(), bw, bh,
                    k2 == Kind.GLASS ? oa.bars() : null);
            DesignElement n = o.with(k2, s2, o.x(), o.y(), o.w(), o.h(), rCh ? d(pR) : o.r(), riseCh ? d(pRise) : o.rise(),
                    toolCh ? d(pTool) : o.tool(), depthCh ? d(pDepth) : o.depth()).withAttrs(na);
            if (n.shape() == Shape.ARCH && n.rise() == 0) n = n.with(n.kind(), n.shape(), n.x(), n.y(), n.w(), n.h(), n.r(),
                    Math.min(n.width() / 2, n.height() / 3), n.tool(), n.depth());
            if (!n.equals(o)) {
                elements.set(i, n);
                changed++;
            }
        }
        if (changed == 0) return;
        commitDesign();
        if (!nameCh || changed > 1) hint("Pakeista elementų: " + changed);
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
        private int dragVertex = -1, dragSeg = -1, dragEdge = -1, handle = -1, dragHinge = -1;
        /** Tempiamas lentos kraštas (žr. {@code LeafFrame.edges}; 6 – visas vidurinis skersinis) arba -1. */
        private int dragBoard = -1;
        /** Vidurinio skersinio kraštai ir paspaudimo atstumas iki jo centro tempimo pradžioje. */
        private double boardMb, boardMt, boardGrab;
        /** Paspaudimo vieta angos koordinatėmis – kraštinės perstūmimui. */
        private double pressX, pressY;
        /** Objektas po žymekliu (paryškinamas). */
        private Hit hover = Hit.NONE;
        /** Laikomas tarpas – kairysis tempimas stumdo vaizdą. */
        private boolean spaceDown;
        /** Dešinys mygtukas: jei tempiama – stumdymas, jei ne – meniu. */
        private boolean rightPress, rightMoved;
        private int pressPX, pressPY;
        /** Paspaudžiami skaičiai brėžinyje (perpiešiant sudaromi iš naujo). */
        private final List<ValueLabel> labels = new ArrayList<>();
        /** Žymeklio vieta ekrane – skaičiaus po pele paryškinimui. */
        private int hoverPX = -1, hoverPY = -1;
        private boolean overLabel;
        /** Skaičiaus įvedimo laukas brėžinyje ir redaguojamas skaičius. */
        private javax.swing.JTextField editor;
        private ValueLabel editing;
        private double hingeGrab;
        private Outline dragStart;
        private boolean symAtStart;
        private Point2D.Double pressWorld;
        private DesignElement original;
        private boolean creating, panning;
        private double cx0, cy0, cx1, cy1;
        private int panX, panY;
        private double mouseX = Double.NaN, mouseY = Double.NaN;
        /** Tempiamas langas ir kaip: 0 – visas, 1 – kairys kraštas, 2 – dešinys, 3 – apačia, 4 – viršus. */
        private int dragWin = -1, winMode, winIdx;
        private lt.duru.braizytojas.model.WindowUnit winStart;
        private State winBefore;

        Canvas() {
            setFocusable(true);
            setOpaque(true);
            setLayout(null); // skaičiaus įvedimo laukas dedamas tiesiai ant brėžinio
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (editor != null) commitEdit();
                    if (editor != null) return; // netinkama reikšmė – laukas lieka
                    requestFocusInWindow();
                    if (spec == null) return;
                    geo = DoorGeometry.of(view());
                    pressPX = e.getX();
                    pressPY = e.getY();
                    if (e.getButton() == MouseEvent.BUTTON3) {
                        rightPress = true;
                        rightMoved = false;
                        panX = e.getX();
                        panY = e.getY();
                        return;
                    }
                    if (e.getButton() == MouseEvent.BUTTON2 || spaceDown) {
                        if (e.getButton() == MouseEvent.BUTTON2 && e.getClickCount() == 2) {
                            fit();
                            return;
                        }
                        startPan(e);
                        return;
                    }
                    if (e.getButton() != MouseEvent.BUTTON1) return;
                    leftPress(e);
                    repaint();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (rightPress && !panning && Point2D.distance(e.getX(), e.getY(), pressPX, pressPY) > 4) {
                        rightMoved = true;
                        startPan(e);
                        panX = pressPX;
                        panY = pressPY;
                    }
                    if (panning) {
                        ox += e.getX() - panX;
                        oy += e.getY() - panY;
                        panX = e.getX();
                        panY = e.getY();
                        clampView();
                        repaint();
                        return;
                    }
                    if (rightPress) return;
                    track(e);
                    if (bgGrab != null) {
                        Point2D.Double p = toLeaf(e.getX(), e.getY());
                        if (bgCorner >= 0) {
                            // Kampas: dydis pagal didesnį poslinkį, proporcijos išlieka, priešingas kampas vietoje
                            java.awt.image.BufferedImage im = bgImage();
                            double ar = (double) im.getHeight() / im.getWidth();
                            double w = Math.max(20, Math.max(Math.abs(p.x - bgAnchor.x), Math.abs(p.y - bgAnchor.y) / ar));
                            double nx = p.x >= bgAnchor.x ? bgAnchor.x : bgAnchor.x - w;
                            double ny = p.y >= bgAnchor.y ? bgAnchor.y : bgAnchor.y - w * ar;
                            spec.setBackground(bgStart.placed(nx, ny, w));
                            hint("Fono plotis " + Fmt.mm(Math.round(w)) + " mm, aukštis " + Fmt.mm(Math.round(w * ar)) + " mm");
                        } else {
                            spec.setBackground(bgStart.moved(bgStart.x() + p.x - bgGrab.x, bgStart.y() + p.y - bgGrab.y));
                        }
                        repaint();
                        return;
                    }
                    if (dragBar != null) barDrag(e);
                    else if (dragWin >= 0) windowDrag(e);
                    else if (doorHandle >= 0) doorDrag(e);
                    else if (dragHinge >= 0) hingeDrag(e);
                    else if (dragBoard >= 0) boardDrag(e);
                    else if (dragStart != null) contourDrag(e);
                    else designDrag(e);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (rightPress && e.getButton() == MouseEvent.BUTTON3) {
                        rightPress = false;
                        boolean moved = rightMoved;
                        if (panning) {
                            panning = false;
                            updateHover(e.getX(), e.getY());
                        }
                        if (!moved) showMenu(e.getX(), e.getY());
                        return;
                    }
                    if (panning) {
                        panning = false;
                        updateHover(e.getX(), e.getY());
                        return;
                    }
                    if (bgGrab != null) {
                        bgGrab = null;
                        bgCorner = -1;
                        changed();
                        return;
                    }
                    if (dragBar != null) barRelease();
                    else if (dragWin >= 0) windowRelease();
                    else if (doorHandle >= 0) doorRelease();
                    else if (dragHinge >= 0) hingeRelease();
                    else if (dragBoard >= 0) boardRelease();
                    else if (dragStart != null || draft != null) contourRelease();
                    else designRelease();
                    updateHover(e.getX(), e.getY());
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    track(e);
                    if (spec != null) updateHover(e.getX(), e.getY());
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    mouseX = Double.NaN;
                    repaint();
                }

                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    if (bgEdit && spec != null && spec.background() != null) {
                        // Fono dydis ratuku apie žymeklį (Shift – smulkiau)
                        double k = Math.pow(e.isShiftDown() ? 1.01 : 1.05, -e.getPreciseWheelRotation());
                        Point2D.Double p = toLeaf(e.getX(), e.getY());
                        lt.duru.braizytojas.model.Background b = spec.background();
                        spec.setBackground(b.placed(p.x - (p.x - b.x()) * k, p.y - (p.y - b.y()) * k, b.w() * k));
                        changed();
                        repaint();
                        return;
                    }
                    zoomAt(Math.pow(1.15, -e.getPreciseWheelRotation()), e.getX(), e.getY());
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            addMouseWheelListener(m);
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                        if (!spaceDown) {
                            spaceDown = true;
                            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                        }
                        return;
                    }
                    keys(e);
                }

                @Override
                public void keyReleased(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                        spaceDown = false;
                        setCursor(Cursor.getDefaultCursor());
                    }
                }
            });
        }

        private void startPan(MouseEvent e) {
            panning = true;
            panX = e.getX();
            panY = e.getY();
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        }

        // ----- Objektas po žymekliu -----

        /** Kas po žymekliu: vyris, kontūro taškas, elemento rankenėlė, lanko rankenėlė, elementas, kraštinė. */
        private Hit hitAt(int x, int y) {
            if (spec == null || geo == null) return Hit.NONE;
            int h = hingeAt(x, y);
            if (h >= 0) return new Hit(HitKind.HINGE, h);
            Outline o = contour();
            int v = vertexAt(o, x, y);
            if (v >= 0) return new Hit(HitKind.VERTEX, v);
            int dhi = doorHandleAt(x, y);
            if (dhi >= 0) return new Hit(HitKind.HANDLE, 100 + dhi);
            if (selected >= 0 && selected < elements.size()) {
                int hd = handleAt(x, y);
                if (hd >= 0) return new Hit(HitKind.HANDLE, hd);
            }
            int m = midAt(o, x, y);
            if (m >= 0) return new Hit(HitKind.MID, m);
            int bd = boardAt(x, y);
            if (bd >= 0) return new Hit(HitKind.BOARD, bd);
            int el = hit(toLeaf(x, y));
            if (el >= 0) return new Hit(HitKind.ELEMENT, el);
            int k = segAt(o, x, y);
            if (k >= 0) return new Hit(HitKind.EDGE, k);
            return Hit.NONE;
        }

        // ----- Paspaudžiami skaičiai -----

        /** Užregistruoja paspaudžiamą skaičių (ekrano stačiakampis, reikšmė, pavadinimas, pritaikymas). */
        private void valueLabel(Rectangle2D box, double value, String title, boolean allowZero,
                                java.util.function.DoubleConsumer apply) {
            labels.add(new ValueLabel(box, value, title, allowZero, apply));
        }

        /**
         * Kontūro taškas, lanko rankenėlė ar elemento rankenėlė po pele svarbesnė už skaičių: išlenkus staktą jos
         * ilgio ar spindulio užrašas atsiduria ant taško, o taškas turi likti tempiamas.
         */
        private boolean grabsBeforeLabel(Hit h) {
            return h.kind() == HitKind.VERTEX || h.kind() == HitKind.MID || h.kind() == HitKind.HANDLE;
        }

        private ValueLabel labelAt(int x, int y) {
            if (tool != Tool.SELECT) return null;
            for (int i = labels.size() - 1; i >= 0; i--) {
                Rectangle2D b = labels.get(i).box();
                if (new Rectangle2D.Double(b.getX() - 2, b.getY() - 2, b.getWidth() + 4, b.getHeight() + 4).contains(x, y)) {
                    return labels.get(i);
                }
            }
            return null;
        }

        /** Atidaro įvedimo lauką skaičiaus vietoje: Enter – pritaikyti, Esc – atšaukti. */
        private void startEdit(ValueLabel l) {
            cancelEdit();
            editing = l;
            editor = new javax.swing.JTextField(Fmt.mm(Math.round(l.value() * 10) / 10.0));
            editor.setFont(getFont().deriveFont(Font.BOLD, 12f));
            editor.setHorizontalAlignment(javax.swing.JTextField.CENTER);
            editor.setToolTipText(l.title() + ", mm – Enter pritaiko, Esc atšaukia");
            editor.setBorder(BorderFactory.createLineBorder(EDIT, 2));
            Rectangle2D b = l.box();
            int w = (int) Math.max(76, b.getWidth() + 24), h = 24;
            editor.setBounds((int) (b.getCenterX() - w / 2.0), (int) (b.getCenterY() - h / 2.0), w, h);
            editor.addActionListener(ev -> commitEdit());
            editor.addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                        cancelEdit();
                        e.consume();
                    }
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
            hint(l.title() + ": įveskite naują reikšmę (mm) ir spauskite Enter. Esc – atšaukti.");
            repaint();
        }

        /** Pritaiko įvestą skaičių; netinkamas – laukas lieka atidarytas ir paraudonuoja. */
        private void commitEdit() {
            if (editor == null || editing == null) return;
            double v;
            try {
                v = Double.parseDouble(editor.getText().trim().replace(',', '.').replace(" ", ""));
            } catch (NumberFormatException ex) {
                editor.setBackground(new Color(0xFFCDD2));
                return;
            }
            if (!Double.isFinite(v) || v < 0 || (v == 0 && !editing.allowZero())) {
                editor.setBackground(new Color(0xFFCDD2));
                return;
            }
            ValueLabel l = editing;
            closeEditor();
            if (Math.abs(v - l.value()) > 0.05) l.apply().accept(v);
            requestFocusInWindow();
        }

        private void cancelEdit() {
            if (editor == null) return;
            closeEditor();
            requestFocusInWindow();
            hint(null);
        }

        private void closeEditor() {
            javax.swing.JTextField f = editor;
            editor = null;
            editing = null;
            remove(f);
            repaint();
        }

        // ----- Karkaso lentos -----

        /**
         * Lenta po pele: 0–3 – kraštinių lentų kraštai (žr. {@code LeafFrame.edges}); vidinei lentai {@code k} –
         * 10 + 3k (apatinis / kairysis kraštas), 11 + 3k (viršutinis / dešinysis), 12 + 3k (visa lenta); -1 – nieko.
         */
        private int boardAt(int x, int y) {
            if (geo == null || tool != Tool.SELECT) return -1;
            DoorSpec vs = view();
            List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(vs, geo);
            for (int k = 0; k < ie.size(); k++) {
                double[][] l = ie.get(k);
                if (l == null) continue;
                for (int j = 0; j < 2; j++) {
                    Point2D.Double a = screen(l[j][0], l[j][1]), b = screen(l[j][2], l[j][3]);
                    if (new Line2D.Double(a, b).ptSegDist(x, y) <= 5) return 10 + 3 * k + j;
                }
                Point2D.Double a = screen(Math.min(l[0][0], l[1][0]), Math.max(l[0][3], l[1][3]));
                Point2D.Double b = screen(Math.max(l[0][2], l[1][2]), Math.min(l[0][1], l[1][1]));
                if (x > a.x && x < b.x && y > a.y && y < b.y) return 12 + 3 * k;
            }
            double[][] e = lt.duru.braizytojas.views.LeafFrame.edges(vs, geo);
            for (int i = 0; i < e.length; i++) {
                if (e[i] == null) continue;
                Point2D.Double a = screen(e[i][0], e[i][1]), b = screen(e[i][2], e[i][3]);
                if (new Line2D.Double(a, b).ptSegDist(x, y) <= 5) return i;
            }
            return -1;
        }

        /** Atstumo užrašas, paspaustas ant lentos: atleidus nepatempus – jo įvedimas. */
        private ValueLabel pendingLabel;

        /** Tempimo pradžioje – vidinės lentos. */
        private List<lt.duru.braizytojas.model.InnerBoard> boardStart = List.of();

        private void boardPress(int idx, MouseEvent e) {
            int bk = idx >= 10 ? (idx - 10) / 3 : -1;
            if (bk >= 0 && spec.freeDesign() && (e.isShiftDown() || e.isControlDown())) {
                toggleBoard(bk);
                return;
            }
            if (bk >= 0 && (idx - 10) % 3 == 2 && boardSelection().contains(bk)
                    && boardSelection().size() + selection().size() > 1) {
                // Pasirinkta lenta tempiama kartu su kitais pasirinktais
                startGroupMove(e, bk);
                return;
            }
            if (bk >= 0 && spec.freeDesign() && boardSelection().contains(bk) && (idx - 10) % 3 != 2) {
                // Pasirinktos lentos kraštas: plotis keičiamas visoms pasirinktoms, pasirinkimas lieka
                selected = -1;
                multi.clear();
            } else if (bk >= 0 && spec.freeDesign()) {
                selBoards.clear();
                selBoards.add(bk);
            } else {
                selBoards.clear();
            }
            dragBoard = idx;
            draftBoards.clear();
            draftInner = null;
            DoorGeometry g = DoorGeometry.of(spec);
            boardStart = new ArrayList<>(lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, g));
            int k = (idx - 10) / 3;
            if (idx >= 10 && k < boardStart.size()) {
                lt.duru.braizytojas.model.InnerBoard b = boardStart.get(k);
                double c = b.vertical() ? (e.getX() - ox) / zoom - g.leafLeft() : worldY(e.getY());
                boardGrab = c - b.pos();
            }
            // Pasirinkimas nuimamas tik tempiant (spustelėjus atstumo užrašą – jis įvedamas pasirinktam elementui)
            if (pendingLabel == null) {
                selected = selVertex = selSeg = -1;
                multi.clear();
            }
        }

        private double snapMm(double v) {
            return snap.isSelected() ? Math.round(v / stepMm()) * stepMm() : Math.round(v);
        }

        private void boardDrag(MouseEvent e) {
            if (pendingLabel != null) {
                pendingLabel = null;
                selected = selVertex = selSeg = -1;
                multi.clear();
            }
            DoorGeometry g = DoorGeometry.of(spec);
            double wx = (e.getX() - ox) / zoom, wy = worldY(e.getY());
            draftBoards.clear();
            if (dragBoard >= 10) {
                innerDrag(g, wx, wy);
                return;
            }
            String txt;
            switch (dragBoard) {
                case 0, 1 -> {
                    double v = Param.STILE_W.clamp(snapMm(dragBoard == 0 ? wx - g.leafLeft() : g.leafRight() - wx));
                    draftBoards.put(Param.STILE_W, v);
                    txt = "Statramsčių plotis " + Fmt.mm(v) + " mm";
                }
                case 2 -> {
                    double v = Param.TOP_RAIL.clamp(snapMm(g.leafApex() - wy));
                    draftBoards.put(Param.TOP_RAIL, v);
                    txt = "Viršutinio skersinio plotis " + Fmt.mm(v) + " mm";
                }
                case 3 -> {
                    double v = Param.BOTTOM_RAIL.clamp(snapMm(wy - g.leafBottom()));
                    draftBoards.put(Param.BOTTOM_RAIL, v);
                    txt = "Apatinio skersinio plotis " + Fmt.mm(v) + " mm";
                }
                default -> txt = "";
            }
            hint(txt);
            repaint();
        }

        /** Vidinės lentos tempimas: visa lenta perkeliama, kraštas – keičia plotį (kitas kraštas lieka vietoje). */
        private void innerDrag(DoorGeometry g, double wx, double wy) {
            int k = (dragBoard - 10) / 3, j = (dragBoard - 10) % 3;
            if (k >= boardStart.size()) return;
            lt.duru.braizytojas.model.InnerBoard b = boardStart.get(k);
            double c = b.vertical() ? wx - g.leafLeft() : wy;
            double pos = b.pos(), w = b.width();
            if (j == 2) {
                pos = snapMm(c - boardGrab);
            } else {
                double fixed = j == 0 ? b.pos() + b.width() / 2 : b.pos() - b.width() / 2;
                w = Math.max(lt.duru.braizytojas.model.InnerBoard.MIN_W, Math.min(lt.duru.braizytojas.model.InnerBoard.MAX_W, Math.abs(snapMm(c) - fixed)));
                pos = j == 0 ? fixed - w / 2 : fixed + w / 2;
            }
            lt.duru.braizytojas.model.InnerBoard nb = b.withPos(pos).withWidth(w);
            if (spec.freeDesign()) {
                List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(boardStart);
                n.set(k, nb);
                List<Integer> bsel = boardSelection();
                if (j != 2 && bsel.contains(k)) {
                    // Kitoms pasirinktoms lentoms – tas pats plotis, ta pati pusė lieka vietoje
                    for (int m : bsel) {
                        if (m == k || m >= n.size()) continue;
                        lt.duru.braizytojas.model.InnerBoard o = boardStart.get(m);
                        double fx = j == 0 ? o.pos() + o.width() / 2 : o.pos() - o.width() / 2;
                        n.set(m, o.withWidth(w).withPos(j == 0 ? fx - w / 2 : fx + w / 2));
                    }
                }
                draftInner = n;
            } else {
                draftBoards.put(Param.MID_RAIL, Param.MID_RAIL.clamp(nb.width()));
                draftBoards.put(Param.MID_RAIL_Y, Param.MID_RAIL_Y.clamp(Math.max(1, Math.round(nb.pos()))));
            }
            hint((b.vertical() ? "Vertikali lenta: plotis " : "Horizontali lenta: plotis ") + Fmt.mm(nb.width()) + " mm, vidurys "
                    + Fmt.mm(Math.round(nb.pos())) + (b.vertical() ? " mm nuo varčios kairės" : " mm nuo grindų"));
            repaint();
        }

        private void boardRelease() {
            dragBoard = -1;
            if (draftInner != null) {
                pendingLabel = null;
                State before = State.of(spec);
                Map<Integer, List<double[]>> fc = filledCells();
                spec.setInnerBoards(draftInner);
                draftInner = null;
                refitCells(fc);
                pushed(before);
                return;
            }
            if (draftBoards.isEmpty()) {
                if (pendingLabel != null) startEdit(pendingLabel);
                pendingLabel = null;
                return;
            }
            pendingLabel = null;
            State before = State.of(spec);
            Map<Integer, List<double[]>> fc = filledCells();
            draftBoards.forEach(spec::set);
            draftBoards.clear();
            refitCells(fc);
            pushed(before);
        }

        private int boardCursor(int idx) {
            if (idx <= 1) return Cursor.E_RESIZE_CURSOR;
            if (idx < 10) return Cursor.N_RESIZE_CURSOR;
            if ((idx - 10) % 3 == 2) return Cursor.MOVE_CURSOR;
            List<lt.duru.braizytojas.model.InnerBoard> bs = lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, geo);
            int k = (idx - 10) / 3;
            return k < bs.size() && bs.get(k).vertical() ? Cursor.E_RESIZE_CURSOR : Cursor.N_RESIZE_CURSOR;
        }

        /** Atnaujina paryškinimą ir žymeklį pagal objektą po pele. */
        private void updateHover(int x, int y) {
            if (geo == null) geo = DoorGeometry.of(view());
            hoverPX = x;
            hoverPY = y;
            if (bgCalib > 0 || bgEdit) {
                // Fono kalibravimas ar tempimas: staktos taškai, kraštinės ir elementai nepaimami
                if (hover.kind() != HitKind.NONE) {
                    hover = Hit.NONE;
                    repaint();
                }
                int bc = bgCalib > 0 ? -1 : bgCornerAt(x, y);
                if (!spaceDown) setCursor(Cursor.getPredefinedCursor(bgCalib > 0 ? Cursor.CROSSHAIR_CURSOR
                        : bc == 0 || bc == 2 ? Cursor.NE_RESIZE_CURSOR : bc == 1 || bc == 3 ? Cursor.NW_RESIZE_CURSOR
                        : Cursor.MOVE_CURSOR));
                if (bgCalib > 0) repaint(); // kryželis seka pelę
                return;
            }
            boolean onLabel = labelAt(x, y) != null && doorHandleAt(x, y) < 0 && !grabsBeforeLabel(hitAt(x, y));
            if (onLabel != overLabel) {
                overLabel = onLabel;
                repaint();
            }
            if (onLabel) {
                if (!spaceDown) setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                if (hover.kind() != HitKind.NONE) {
                    hover = Hit.NONE;
                    repaint();
                }
                return;
            }
            int[] ws = tool == Tool.SELECT ? winShapeAt(x, y) : null;
            if (ws != null) {
                if (!spaceDown) setCursor(Cursor.getPredefinedCursor(ws[0] == 5 ? Cursor.MOVE_CURSOR : Cursor.HAND_CURSOR));
                if (hover.kind() != HitKind.NONE) {
                    hover = Hit.NONE;
                    repaint();
                }
                return;
            }
            Hit h = tool == Tool.SELECT ? hitAt(x, y) : Hit.NONE;
            BarRef br = barUnder(h, x, y);
            if (br != null) {
                if (!spaceDown) setCursor(Cursor.getPredefinedCursor(br.vertical() ? Cursor.E_RESIZE_CURSOR : Cursor.N_RESIZE_CURSOR));
                if (hover.kind() != HitKind.NONE) {
                    hover = Hit.NONE;
                    repaint();
                }
                return;
            }
            int[] wh = tool == Tool.SELECT && (h.kind() == HitKind.NONE || h.kind() == HitKind.EDGE) ? windowAt(x, y) : null;
            if (wh != null) {
                if (!spaceDown) setCursor(Cursor.getPredefinedCursor(wh[1] == 0 ? Cursor.MOVE_CURSOR
                        : wh[1] <= 2 ? Cursor.E_RESIZE_CURSOR : Cursor.N_RESIZE_CURSOR));
                h = Hit.NONE;
            } else if (!spaceDown) setCursor(Cursor.getPredefinedCursor(cursorFor(h)));
            if (!h.equals(hover)) {
                hover = h;
                repaint();
            }
        }

        private int cursorFor(Hit h) {
            if (tool != Tool.SELECT) return Cursor.CROSSHAIR_CURSOR;
            int n = contour().size();
            return switch (h.kind()) {
                case HINGE -> Cursor.N_RESIZE_CURSOR;
                case BOARD -> boardCursor(h.index());
                case VERTEX, ELEMENT -> Cursor.MOVE_CURSOR;
                case HANDLE -> handleCursor(h.index());
                case MID -> Cursor.HAND_CURSOR;
                case EDGE -> h.index() == 0 ? Cursor.DEFAULT_CURSOR
                        : h.index() == 1 || h.index() == n - 1 ? Cursor.E_RESIZE_CURSOR
                        : contour().seg(h.index()).horizontal() ? Cursor.N_RESIZE_CURSOR : Cursor.MOVE_CURSOR;
                default -> Cursor.DEFAULT_CURSOR;
            };
        }

        /** Kairysis paspaudimas: braižymas, dvigubas spustelėjimas arba objekto po pele tempimas. */
        private void leftPress(MouseEvent e) {
            if (bgCalib > 0 && spec.background() != null) {
                Point2D.Double p = toLeaf(e.getX(), e.getY());
                if (bgCalib == 1) {
                    bgP1 = p;
                    bgCalib = 2;
                    hint("Kalibravimas: spustelėkite antrą tašką (pvz. durų dešinįjį kraštą); Esc – atšaukti.");
                    repaint();
                } else {
                    calibrate(p);
                }
                return;
            }
            if (bgEdit && spec.background() != null) {
                bgGrab = toLeaf(e.getX(), e.getY());
                bgStart = spec.background();
                bgCorner = bgCornerAt(e.getX(), e.getY());
                if (bgCorner >= 0) {
                    // Priešingas kampas – tiksliai iš fono reikšmių
                    double h = bgStart.w() * bgImage().getHeight() / bgImage().getWidth();
                    int oc = (bgCorner + 2) % 4;
                    bgAnchor = new Point2D.Double(oc == 0 || oc == 3 ? bgStart.x() : bgStart.x() + bgStart.w(),
                            oc == 0 || oc == 1 ? bgStart.y() : bgStart.y() + h);
                }
                return;
            }
            if (tool == Tool.SELECT && spec.doubleDoor()) {
                // Spustelėta ant kitos dvivėrių durų varčios – ji tampa redaguojama
                DoorGeometry og = DoorGeometry.of(view().otherLeaf());
                double wx = (e.getX() - ox) / zoom, wy = (oy - e.getY()) / zoom;
                boolean onEdited = geo.visibleOutline().contains(wx, wy);
                if (!onEdited && og.visibleOutline().contains(wx, wy)) {
                    switchLeaf();
                    return;
                }
            }
            if (tool == Tool.POLY) {
                Point2D.Double p = toLeaf(e.getX(), e.getY());
                if (e.getClickCount() >= 2) {
                    finishPoly();
                } else {
                    polyDraft.add(new double[] {snapLeafX(p.x), snapLeafY(p.y)});
                    hint("Laisva forma: " + polyDraft.size() + " tšk. – dvigubas spustelėjimas arba Enter užbaigia");
                    repaint();
                }
                return;
            }
            if (tool != Tool.SELECT) {
                Point2D.Double p = toLeaf(e.getX(), e.getY());
                creating = true;
                cx0 = cx1 = snapLeafX(p.x);
                cy0 = cy1 = snapLeafY(p.y);
                return;
            }
            if (selWindow >= 0 && selWindow < spec.windows().size()) {
                int[] wv = winShapeAt(e.getX(), e.getY());
                if (wv != null) {
                    if (e.getClickCount() == 2 && wv[0] == 5) removeWindowVertex(selWindow, wv[1]);
                    else if (e.getClickCount() == 2) insertWindowVertex(selWindow, wv[1], e.getX(), e.getY());
                    else windowShapePress(wv, e);
                    return;
                }
                if (e.getClickCount() == 2) {
                    int seg = windowEdgeAt(spec.windows().get(selWindow).outline(), e.getX(), e.getY());
                    if (seg >= 0) {
                        insertWindowVertex(selWindow, seg, e.getX(), e.getY());
                        return;
                    }
                }
            }
            Hit h = hitAt(e.getX(), e.getY());
            ValueLabel vl = doorHandleAt(e.getX(), e.getY()) >= 0 || grabsBeforeLabel(h) ? null : labelAt(e.getX(), e.getY());
            // Pasirinkto elemento atstumo užrašas ant lentos: tempiant – tempiama lenta, spustelėjus – įvedamas atstumas
            pendingLabel = vl != null && h.kind() == HitKind.BOARD && vl.title().startsWith("Atstumas") ? vl : null;
            if (vl != null && pendingLabel == null) {
                startEdit(vl);
                return;
            }
            BarRef br = e.isShiftDown() || e.isControlDown() ? null : barUnder(h, e.getX(), e.getY());
            if (br != null) {
                barPress(br, e);
                return;
            }
            selBar = null;
            if (h.kind() == HitKind.NONE || h.kind() == HitKind.EDGE) {
                int[] wh = windowAt(e.getX(), e.getY());
                if (wh != null) {
                    windowPress(wh[0], wh[1], e);
                    return;
                }
            }
            if (selWindow >= 0) {
                selWindow = -1;
                showCard();
            }
            Outline o = contour();
            part = null;
            if (e.getClickCount() == 2) {
                switch (h.kind()) {
                    case VERTEX -> removePoint(h.index());
                    case EDGE, MID -> {
                        if (h.index() > 0) insertPoint(h.index(), paramOn(o.seg(h.index()), openX(e.getX()), worldY(e.getY())));
                        else hint("Slenksčio (apačios) dalyti negalima.");
                    }
                    case ELEMENT -> {
                        pW.requestFocusInWindow();
                        hint("Elemento matmenis galima įvesti dešinėje.");
                    }
                    case NONE -> {
                        // Dvigubas spustelėjimas tuščioje varčios vietoje – varčios matmenys
                        Point2D.Double q = toLeaf(e.getX(), e.getY());
                        if (geo.leafLocal().contains(q.x, q.y)) selectPart(Part.VARCIA);
                    }
                    default -> {
                    }
                }
                return;
            }
            switch (h.kind()) {
                case HINGE -> {
                    hingePress(e);
                    return;
                }
                case BOARD -> {
                    boardPress(h.index(), e);
                    loadProps();
                    showCard();
                    return;
                }
                case VERTEX -> {
                    int vi = h.index();
                    if (e.isShiftDown() || e.isControlDown()) {
                        toggleVertex(vi);
                        break;
                    }
                    selected = -1;
                    multi.clear();
                    selBoards.clear();
                    selSeg = -1;
                    List<Integer> vs = vertexSelection();
                    if (vs.contains(vi) && vs.size() > 1) {
                        // Keli taškai tempiami kartu
                        dragVerts = vs;
                        pressX = openX(e.getX());
                        pressY = worldY(e.getY());
                    } else {
                        selVertex = vi;
                        selVerts.clear();
                        dragVertex = vi;
                    }
                    startContourDrag(o);
                }
                case MID -> {
                    selected = -1;
                    multi.clear();
                    selSeg = dragSeg = h.index();
                    selVertex = -1;
                    startContourDrag(o);
                }
                case EDGE -> {
                    selected = -1;
                    multi.clear();
                    selSeg = h.index();
                    selVertex = -1;
                    if (h.index() > 0) {
                        dragEdge = h.index();
                        pressX = openX(e.getX());
                        pressY = worldY(e.getY());
                        startContourDrag(o);
                    }
                }
                case HANDLE, ELEMENT -> {
                    if (h.kind() == HitKind.HANDLE && h.index() >= 100) {
                        startDoorResize(h.index() - 100, e);
                        return;
                    }
                    selVertex = selSeg = -1;
                    selVerts.clear();
                    if (h.kind() == HitKind.ELEMENT) {
                        int i = h.index();
                        if (e.isShiftDown() || e.isControlDown()) {
                            toggleSelect(i);
                            loadProps();
                            showCard();
                            repaint();
                            return;
                        }
                        if (selection().contains(i)) { // tempiami visi pasirinkti; spustelėtas tampa pagrindiniu
                            multi.add(selected);
                            multi.remove(i);
                            selected = i;
                        }
                        else selectOne(i);
                    }
                    handle = h.kind() == HitKind.HANDLE ? h.index() : -1;
                    originals.clear();
                    groupFrom = null;
                    if (handle >= 0 && selection().size() > 1) {
                        // Kelių elementų dydis – už bendrų ribų rankenėlės
                        pressWorld = toLeaf(e.getX(), e.getY());
                        original = elements.get(selected);
                        groupFrom = selectionBounds(selection());
                        for (int k : selection()) originals.put(k, elements.get(k));
                    } else if (handle < 0 && !boardSelection().isEmpty()) {
                        startGroupMove(e, -1);
                    } else if (handle < 0 && selection().size() > 1) {
                        pressWorld = toLeaf(e.getX(), e.getY());
                        original = elements.get(selected);
                        for (int k : selection()) originals.put(k, elements.get(k));
                    } else if (elements.get(selected).locked()) {
                        hint("Elementas užrakintas – pele nejudinamas (atrakinti – dešinėje, „Užrakinta“).");
                    } else {
                        pressWorld = toLeaf(e.getX(), e.getY());
                        original = elements.get(selected);
                    }
                }
                default -> {
                    Part pt = partAt(e.getX(), e.getY());
                    if (pt != null) {
                        selectPart(pt);
                        return;
                    }
                    if (!(e.isShiftDown() || e.isControlDown())) {
                        selected = selVertex = selSeg = -1;
                        multi.clear();
                        selBoards.clear();
                    }
                    // Rėmelis pele – pasirinkti kelis elementus
                    bandFrom = bandTo = toLeaf(e.getX(), e.getY());
                    bandAdd = e.isShiftDown() || e.isControlDown();
                }
            }
            loadProps();
            showCard();
        }

        /** Durų dalis po žymekliu: rankena – furnitūra, stakta, apvadai (varčios viduje – nėra). */
        private Part partAt(int x, int y) {
            if (geo == null) return null;
            Point2D.Double hp = screen(geo.handleX(), geo.handleY());
            double dir = geo.hingeLeft() ? -1 : 1;
            if (hp.distance(x, y) < Math.max(8, 32 * zoom) || (Math.abs(y - hp.y) < Math.max(5, 14 * zoom)
                    && (x - hp.x) * dir >= 0 && Math.abs(x - hp.x) <= 130 * zoom + 4)) return Part.FURNITURA;
            Rectangle2D r = new Rectangle2D.Double(x - 3, y - 3, 6, 6);
            java.awt.Shape st = partShape(Part.STAKTA);
            if (st != null && st.intersects(r)) return Part.STAKTA;
            java.awt.Shape ap = partShape(Part.APVADAI);
            if (ap != null && ap.contains(x, y)) return Part.APVADAI;
            return null;
        }

        /** Durų dalies kontūras ekrane (paryškinimui ir spustelėjimui). */
        private java.awt.Shape partShape(Part pt) {
            AffineTransform at = at();
            switch (pt) {
                case ANGA -> {
                    return at.createTransformedShape(geo.openingOutline().path());
                }
                case STAKTA -> {
                    Area a = new Area(geo.frameOutline().path());
                    a.subtract(new Area(geo.frameOffset(geo.profile()).path()));
                    return at.createTransformedShape(a);
                }
                case APVADAI -> {
                    if (spec.architraves() == Architraves.NONE) return null;
                    double rv = DoorGeometry.leafSideReveal(spec), aw = spec.get(Param.ARCH_W), p = geo.profile();
                    Area a = new Area(geo.frameOffset(p - rv - aw).path());
                    a.subtract(new Area(geo.frameOffset(p - rv).path()));
                    return at.createTransformedShape(a);
                }
                case VARCIA -> {
                    return at.createTransformedShape(geo.leafOutline().path());
                }
                default -> {
                    Path2D.Double path = new Path2D.Double();
                    Point2D.Double h = screen(geo.handleX(), geo.handleY());
                    double r = Math.max(9, 36 * zoom), dir = geo.hingeLeft() ? -1 : 1;
                    path.append(new Ellipse2D.Double(h.x - r, h.y - r, 2 * r, 2 * r), false);
                    double x0 = Math.min(h.x, h.x + dir * 140 * zoom), x1 = Math.max(h.x, h.x + dir * 140 * zoom);
                    path.append(new Rectangle2D.Double(x0, h.y - Math.max(4, 14 * zoom), x1 - x0, 2 * Math.max(4, 14 * zoom)), false);
                    double hx = geo.hingeEdgeX(), hw = 14;
                    for (double ctr : geo.hingeCenters()) {
                        Point2D.Double q = screen(geo.hingeLeft() ? hx : hx - hw, ctr + geo.hingeLen() / 2);
                        path.append(new Rectangle2D.Double(q.x - 3, q.y - 3, hw * zoom + 6, geo.hingeLen() * zoom + 6), false);
                    }
                    return path;
                }
            }
        }

        /** Pasirinktos durų dalies paryškinimas. */
        private void partOverlay(Graphics2D g) {
            if (part == null || selected >= 0) return;
            java.awt.Shape sh = partShape(part);
            if (sh == null) return;
            if (part == Part.STAKTA || part == Part.APVADAI) {
                g.setColor(new Color(0xFF, 0x8F, 0x00, 70));
                g.fill(sh);
            }
            g.setColor(SELECT);
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(sh);
        }

        /** Pasirinkimo rėmelis (varčios mm); {@code bandAdd} – pridedama prie esamo pasirinkimo. */
        private Point2D.Double bandFrom, bandTo;
        private boolean bandAdd;
        /** Kartu tempiamų elementų pradinės padėtys. */
        private final Map<Integer, DesignElement> originals = new java.util.HashMap<>();
        /** Kelių elementų dydžio keitimas: ribos tempimo pradžioje (minX, minY, maxX, maxY) arba null. */
        private double[] groupFrom;

        /** Baigia rėmelį: pasirenkami elementai, visiškai patekę į jį. */
        private void finishBand() {
            Point2D.Double a = bandFrom, b = bandTo;
            bandFrom = bandTo = null;
            if (a == null || b == null || Math.abs(a.x - b.x) * zoom < 4 && Math.abs(a.y - b.y) * zoom < 4) {
                repaint();
                return;
            }
            double x0 = Math.min(a.x, b.x), x1 = Math.max(a.x, b.x), y0 = Math.min(a.y, b.y), y1 = Math.max(a.y, b.y);
            if (!bandAdd) {
                selected = -1;
                multi.clear();
                selBoards.clear();
                selVertex = -1;
                selVerts.clear();
            }
            // Kontūro taškai rėmelyje
            Point2D.Double sa = leafScreen(x0, y1), sb = leafScreen(x1, y0);
            Outline co = contour();
            for (int i = 0; i < co.size(); i++) {
                Point2D.Double q = openScreen(co.vertex(i).x(), co.vertex(i).y());
                if (q.x < sa.x - 0.5 || q.x > sb.x + 0.5 || q.y < sa.y - 0.5 || q.y > sb.y + 0.5) continue;
                if (selVertex < 0) selVertex = i;
                else if (i != selVertex) selVerts.add(i);
            }
            for (int k = 0; k < elements.size(); k++) {
                double[] f = elements.get(k).footprint();
                if (f[0] >= x0 && f[2] <= x1 && f[1] >= y0 && f[3] <= y1 && !selection().contains(k)) {
                    if (selected < 0) {
                        selected = k; // pasirinktos lentos lieka
                        multi.clear();
                        addGroup(k);
                    } else {
                        multi.add(k);
                        addGroup(k);
                    }
                }
            }
            // Vidinės lentos, visiškai patekusios į rėmelį
            if (spec.freeDesign()) {
                List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(view(), geo);
                for (int k = 0; k < ie.size(); k++) {
                    double[][] l = ie.get(k);
                    if (l == null) continue;
                    double bx0 = Math.min(Math.min(l[0][0], l[0][2]), Math.min(l[1][0], l[1][2])) - geo.leafLeft();
                    double bx1 = Math.max(Math.max(l[0][0], l[0][2]), Math.max(l[1][0], l[1][2])) - geo.leafLeft();
                    double by0 = Math.min(Math.min(l[0][1], l[0][3]), Math.min(l[1][1], l[1][3])) - geo.leafBottom();
                    double by1 = Math.max(Math.max(l[0][1], l[0][3]), Math.max(l[1][1], l[1][3])) - geo.leafBottom();
                    if (bx0 >= x0 - 0.5 && bx1 <= x1 + 0.5 && by0 >= y0 - 0.5 && by1 <= y1 + 0.5) selBoards.add(k);
                }
            }
            selSeg = -1;
            selectionHint();
            if (selected < 0 && boardSelection().isEmpty()) vertexHint();
            else if (wholeDoor()) hint("Pasirinktos visos durys: oranžinės rankenėlės keičia durų dydį, elementai ir lentos prisitaiko");
            loadProps();
            showCard();
            repaint();
        }

        /** Tempiami keli kontūro taškai arba {@code null}. */
        private List<Integer> dragVerts;
        /** Visų durų dydžio keitimas: rankenėlė (0–7) arba -1, pradžios kontūras, dizainas ir būsena. */
        private int doorHandle = -1;
        private Outline doorStart;
        private lt.duru.braizytojas.model.DesignTemplate doorTpl;
        private State doorState;
        private List<DesignElement> doorElements;

        /** Visų durų rankenėlės ekrane – aplink angą (kaip elemento: 0–3 kampai, 4–7 kraštinių viduriai). */
        private Point2D.Double[] doorHandles() {
            double[] b = contour().bounds();
            Point2D.Double a = openScreen(b[0], b[1]), c = openScreen(b[2], b[3]);
            double off = 14, x0 = a.x - off, x1 = c.x + off, y0 = a.y + off, y1 = c.y - off, mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
            return new Point2D.Double[] {new Point2D.Double(x0, y0), new Point2D.Double(x1, y0), new Point2D.Double(x1, y1),
                new Point2D.Double(x0, y1), new Point2D.Double(mx, y0), new Point2D.Double(x1, my), new Point2D.Double(mx, y1),
                new Point2D.Double(x0, my)};
        }

        /** Visų durų rankenėlė po žymekliu arba -1 (pirmesnė už matmenų užrašus). */
        private int doorHandleAt(int x, int y) {
            if (!wholeDoor() || tool != Tool.SELECT) return -1;
            Point2D.Double[] dh = doorHandles();
            for (int i = 0; i < dh.length; i++) {
                if (Math.abs(dh[i].x - x) <= HANDLE + 2 && Math.abs(dh[i].y - y) <= HANDLE + 2) return i;
            }
            return -1;
        }

        private void startDoorResize(int h, MouseEvent e) {
            doorHandle = h;
            doorStart = contour();
            doorState = State.of(spec);
            doorTpl = lt.duru.braizytojas.views.DesignAdapter.capture("", spec);
            doorElements = new ArrayList<>(elements);
            pressX = openX(e.getX());
            pressY = worldY(e.getY());
            draftInner = null;
        }

        /** Naujas kontūras pagal rankenėlės poslinkį (apačia ties grindimis lieka). */
        private Outline doorOutline(double px, double py) {
            double[] b = doorStart.bounds();
            double w0 = b[2] - b[0], h0 = b[3] - b[1];
            int hd = doorHandle;
            boolean left = hd == 0 || hd == 3 || hd == 7, right = hd == 1 || hd == 2 || hd == 5, top = hd == 2 || hd == 3 || hd == 6;
            double dx = snapMm(px - pressX), dy = snapMm(py - pressY);
            double w = Param.OPENING_W.clamp(w0 + (right ? dx : left ? -dx : 0));
            double h = Param.OPENING_H.clamp(h0 + (top ? dy : 0));
            return doorStart.scaled(w / w0, h / h0);
        }

        /** Projekto kopija su nauju dydžiu: parametrinėms durims – angos plotis, aukštis ir arkos pakilimas. */
        private void resizeSpec(DoorSpec c, Outline o) {
            double[] b0 = doorStart.bounds();
            double sy = o.height() / (b0[3] - b0[1]);
            if (c.contour() == null) {
                c.set(Param.OPENING_W, Math.round(o.width()));
                c.set(Param.OPENING_H, Math.round(o.height()));
                if (c.get(Param.ARCH_RISE) > 0) c.set(Param.ARCH_RISE, Math.round(c.get(Param.ARCH_RISE) * sy));
            } else {
                c.setContour(o);
            }
        }

        private void doorDrag(MouseEvent e) {
            Outline o = doorOutline(openX(e.getX()), worldY(e.getY()));
            boolean left = doorHandle == 0 || doorHandle == 3 || doorHandle == 7;
            // Tempiant kairę – dešinysis kraštas ekrane lieka vietoje
            viewShift = left ? doorStart.width() - o.width() : 0;
            DoorSpec c = spec.copy();
            resizeSpec(c, o);
            lt.duru.braizytojas.views.DesignAdapter.apply(doorTpl, c);
            draft = o;
            elements.clear();
            elements.addAll(c.design());
            draftInner = c.innerBoards();
            hint("Durys: anga " + Fmt.mm(o.width()) + " × " + Fmt.mm(o.height()) + " mm  ·  elementai ir lentos prisitaiko");
            repaint();
        }

        private void doorRelease() {
            Outline o = draft;
            doorHandle = -1;
            ox += viewShift * zoom;
            viewShift = 0;
            draft = null;
            draftInner = null;
            elements.clear();
            elements.addAll(doorElements);
            if (o == null || o.equals(doorStart)) {
                refresh();
                return;
            }
            boolean param = spec.contour() == null;
            resizeSpec(spec, o);
            if (!param) applyContour(o);
            lt.duru.braizytojas.views.DesignAdapter.apply(doorTpl, spec);
            elements.clear();
            elements.addAll(spec.design());
            if (selected >= elements.size()) selected = -1;
            pushed(doorState);
            hint("Durų dydis pakeistas: anga " + Fmt.mm(o.width()) + " × " + Fmt.mm(o.height()) + " mm (Ctrl+Z – grąžinti).");
        }

        private void startContourDrag(Outline o) {
            dragStart = o;
            symAtStart = symmetry.isSelected() && symmetric(o);
        }

        // ----- Kontekstinis meniu -----

        private javax.swing.JMenuItem item(javax.swing.JPopupMenu m, String text, Icons.Kind icon, Runnable r) {
            javax.swing.JMenuItem it = new javax.swing.JMenuItem(text, icon == null ? null : Icons.of(icon, 16));
            it.addActionListener(ev -> r.run());
            m.add(it);
            return it;
        }

        /** Dešinio spustelėjimo meniu pagal objektą po pele. */
        private void showMenu(int x, int y) {
            geo = DoorGeometry.of(view());
            if (windowMenu(x, y)) return;
            Hit h = hitAt(x, y);
            Outline o = contour();
            int n = o.size();
            javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
            switch (h.kind()) {
                case VERTEX -> {
                    int i = h.index();
                    selected = -1;
                    multi.clear();
                    selVertex = i;
                    selSeg = -1;
                    item(m, "Pašalinti tašką " + (i + 1), Icons.Kind.REMOVE_POINT, () -> removePoint(i)).setEnabled(i > 2 && i < n - 1);
                    item(m, "Įvesti koordinates…", null, vX::requestFocusInWindow);
                }
                case EDGE, MID -> {
                    int k = h.index();
                    selected = -1;
                    multi.clear();
                    selSeg = k;
                    selVertex = -1;
                    double t = paramOn(o.seg(k), openX(x), worldY(y));
                    item(m, "Įterpti tašką čia", Icons.Kind.ADD_POINT, () -> insertPoint(k, t)).setEnabled(k > 0);
                    boolean bendable = k >= 2 && k <= n - 2;
                    item(m, "Padaryti tiesia", Icons.Kind.STRAIGHT, () -> setBulge(k, 0)).setEnabled(bendable && o.seg(k).arc());
                    item(m, "Padaryti lenkta", Icons.Kind.CURVE, () -> setBulge(k, 0.25)).setEnabled(bendable && !o.seg(k).arc());
                    m.addSeparator();
                    item(m, "Stačiakampė forma", Icons.Kind.RESET_RECT, DoorDesigner.this::resetRect);
                }
                case ELEMENT, HANDLE -> {
                    if (h.kind() == HitKind.ELEMENT && !selection().contains(h.index())) selectOne(h.index());
                    selVertex = selSeg = -1;
                    int n2 = selection().size();
                    item(m, "Dubliuoti (Ctrl+D)", Icons.Kind.COPY, DoorDesigner.this::duplicate);
                    item(m, "Kopijuoti (Ctrl+C)", null, DoorDesigner.this::copySelection);
                    item(m, "Įklijuoti (Ctrl+V)", null, DoorDesigner.this::paste).setEnabled(!clipboard.isEmpty());
                    item(m, "Veidrodiškai", Icons.Kind.MIRROR, DoorDesigner.this::mirror);
                    item(m, "Centruoti varčios plotyje", Icons.Kind.CENTER, DoorDesigner.this::center);
                    javax.swing.JMenu al = new javax.swing.JMenu(n2 > 1 ? "Lygiuoti tarpusavyje" : "Lygiuoti pagal varčią");
                    String[] names = {"Kairė", "Vidurys horizontaliai", "Dešinė", "Apačia", "Vidurys vertikaliai", "Viršus"};
                    for (int k = 0; k < names.length; k++) {
                        int mode = k;
                        javax.swing.JMenuItem it = new javax.swing.JMenuItem(names[k]);
                        it.addActionListener(ev -> align(mode));
                        al.add(it);
                    }
                    al.addSeparator();
                    javax.swing.JMenuItem dh = new javax.swing.JMenuItem("Vienodi tarpai horizontaliai");
                    dh.addActionListener(ev -> distribute(true));
                    dh.setEnabled(n2 >= 3);
                    al.add(dh);
                    javax.swing.JMenuItem dv = new javax.swing.JMenuItem("Vienodi tarpai vertikaliai");
                    dv.addActionListener(ev -> distribute(false));
                    dv.setEnabled(n2 >= 3);
                    al.add(dv);
                    m.add(al);
                    if (elements.get(selected).kind() == Kind.GLASS) {
                        m.add(barItems(barsMenu(elements.get(selected).attrs().bars(), DoorDesigner.this::applyElementBars), x, y));
                    }
                    m.addSeparator();
                    item(m, "Grupuoti (Ctrl+G)", null, DoorDesigner.this::group).setEnabled(n2 > 1);
                    item(m, "Išgrupuoti (Ctrl+Shift+G)", null, DoorDesigner.this::ungroup)
                            .setEnabled(selection().stream().anyMatch(k -> elements.get(k).attrs().group() != 0));
                    item(m, elements.get(selected).locked() ? "Atrakinti (Ctrl+L)" : "Užrakinti (Ctrl+L)", null,
                            DoorDesigner.this::toggleLock);
                    m.addSeparator();
                    item(m, n2 > 1 ? "Šalinti pasirinktus (" + n2 + ")" : "Šalinti", Icons.Kind.DELETE, DoorDesigner.this::deleteSelected);
                }
                case BOARD -> {
                    if (h.index() >= 10) {
                        int k = (h.index() - 10) / 3;
                        item(m, "Išimti šią lentą", Icons.Kind.DELETE, () -> removeInner(k));
                        m.addSeparator();
                    }
                    m.add(bevelItem(h.index(), x, y));
                    m.add(arrangeMenu(h.index() >= 10 ? (h.index() - 10) / 3 : -1));
                    item(m, "Nuožulnumo plotis… (" + Fmt.mm(spec.get(Param.BOARD_BEVEL)) + " mm)", null, DoorDesigner.this::askBevel);
                    item(m, "Vidurinį skersinį – rankenos aukštyje", null, () -> setBoard(Param.MID_RAIL_Y, 0))
                            .setEnabled(spec.get(Param.MID_RAIL_Y) > 0 && spec.hasMidRail());
                    item(m, "Lentų dydžiai – numatytieji", null, () -> {
                        State before = State.of(spec);
                        for (Param p : BOARD_PARAMS) spec.set(p, p.defaultValue);
                        pushed(before);
                    });
                }
                case HINGE -> {
                    item(m, "Išdėstyti vyrius tolygiai", null, () -> hinges(List.of(), spec.hingeCount()))
                            .setEnabled(!spec.hingeHeights().isEmpty());
                    item(m, "Pridėti vyrį", Icons.Kind.ADD_POINT, () -> hinges(List.of(), spec.hingeCount() + 1))
                            .setEnabled(spec.hingeCount() < Param.HINGE_COUNT.max);
                    item(m, "Pašalinti vyrį", Icons.Kind.REMOVE_POINT, () -> hinges(List.of(), spec.hingeCount() - 1))
                            .setEnabled(spec.hingeCount() > Param.HINGE_COUNT.min);
                }
                default -> {
                    selected = selVertex = selSeg = -1;
                    multi.clear();
                    Point2D.Double p = toLeaf(x, y);
                    if (geo.leafLocal().contains(p.x, p.y)) {
                        javax.swing.JMenu add = new javax.swing.JMenu("Pridėti čia");
                        add.setIcon(Icons.of(Icons.Kind.PANEL, 16));
                        for (Tool t : Tool.values()) {
                            if (t == Tool.SELECT) continue;
                            if (t == Tool.STRIP_H) add.addSeparator();
                            javax.swing.JMenuItem it = new javax.swing.JMenuItem(t.name1(), Icons.of(t.icon, 16));
                            it.addActionListener(ev -> addAt(t, p.x, p.y));
                            add.add(it);
                        }
                        m.add(add);
                        m.addSeparator();
                    }
                    int cell = cellAt(p.x + geo.leafLeft(), p.y + geo.leafBottom());
                    if (cell >= 0) {
                        javax.swing.JMenu fill = new javax.swing.JMenu("Užpildyti šį lauką (tikslus dydis)");
                        fill.setIcon(Icons.of(Icons.Kind.GLASS, 16));
                        Object[][] kinds = {{"Stiklo paketas", Kind.GLASS, "Stiklo paketas", Icons.Kind.GLASS},
                            {"Stiklas", Kind.GLASS, "", Icons.Kind.GLASS}, {"Filingas", Kind.PANEL, "", Icons.Kind.PANEL}};
                        for (Object[] k : kinds) {
                            javax.swing.JMenuItem it = new javax.swing.JMenuItem((String) k[0], Icons.of((Icons.Kind) k[3], 16));
                            it.addActionListener(ev -> fillCell(cell, (Kind) k[1], (String) k[2]));
                            fill.add(it);
                        }
                        m.add(fill);
                    }
                    if (geo.leafLocal().contains(p.x, p.y)) {
                        double fy = p.y + geo.leafBottom();
                        item(m, "Įdėti horizontalią lentą čia", null, () -> addInner(false, p.x, fy));
                        item(m, "Įdėti vertikalią lentą čia", null, () -> addInner(true, p.x, fy));
                    }
                    if (!spec.framedLeaf()) item(m, "Pridėti karkaso lentas", null, DoorDesigner.this::addFrame);
                    else {
                        m.add(arrangeMenu(-1));
                        item(m, "Nuožulnumo plotis… (" + Fmt.mm(spec.get(Param.BOARD_BEVEL)) + " mm)", null, DoorDesigner.this::askBevel);
                    }
                    item(m, "Stačiakampė forma", Icons.Kind.RESET_RECT, DoorDesigner.this::resetRect);
                    item(m, "Pašalinti visus elementus", Icons.Kind.CLEAR, DoorDesigner.this::clearAll)
                            .setEnabled(!elements.isEmpty());
                }
            }
            if (h.kind() == HitKind.ELEMENT || h.kind() == HitKind.HANDLE || h.kind() == HitKind.NONE) {
                // Lauko nuožulnumas – visoms lauko sienoms kartu
                double wx = (x - ox) / zoom, wy = worldY(y);
                List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, geo);
                int ci = cellAt(wx, wy);
                if (ci >= 0 && ci < cs.size() && spec.get(Param.BOARD_BEVEL) > 0) {
                    List<double[]> cell = cs.get(ci);
                    boolean flat = lt.duru.braizytojas.views.LeafFrame.flatCell(cell, flatWorld(spec, geo));
                    javax.swing.JCheckBoxMenuItem ci2 = new javax.swing.JCheckBoxMenuItem("Nuožulnumas aplink šį lauką", !flat);
                    ci2.setToolTipText("Išjungus – visos šio lauko sienos be nuožulnumo; kiti laukai nekeičiami");
                    ci2.addActionListener(ev -> setCellBevel(cell, ci2.isSelected()));
                    m.addSeparator();
                    m.add(ci2);
                }
            }
            m.addSeparator();
            javax.swing.JMenu parts = new javax.swing.JMenu("Durų dalys");
            for (Part pt : Part.values()) {
                javax.swing.JMenuItem it = new javax.swing.JMenuItem(pt.title + "…");
                it.addActionListener(ev -> selectPart(pt));
                parts.add(it);
            }
            m.add(parts);
            item(m, "Atšaukti (Ctrl+Z)", Icons.Kind.UNDO, DoorDesigner.this::undo).setEnabled(!undo.isEmpty());
            item(m, "Visas vaizdas (F)", Icons.Kind.FIT, this::fit);
            loadProps();
            showCard();
            repaint();
            m.show(this, x, y);
        }

        /** Varnelė „Su nuožulnumu“ lentai po pele (0–3 – kraštinės lentos, nuo 10 – vidinės). */
        private javax.swing.JCheckBoxMenuItem bevelItem(int idx, int sx, int sy) {
            // Laisvame dizaine – nuožulnumas aplink lauką (-us) prie spustelėtos lentos vietos: visos lauko sienos kartu
            List<List<double[]>> near = spec.freeDesign() ? cellsNear(idx, sx, sy) : List.of();
            if (!near.isEmpty()) {
                boolean on = near.stream().noneMatch(DoorDesigner.this::cellFlat) && boardBevelAt(idx);
                javax.swing.JCheckBoxMenuItem it = new javax.swing.JCheckBoxMenuItem(near.size() == 1
                        ? "Su nuožulnumu aplink šį lauką" : "Su nuožulnumu aplink abu laukus prie lentos", on);
                it.setToolTipText("Išjungus – visos lauko sienos be nuožulnumo; kiti laukai nekeičiami");
                it.addActionListener(e -> setCellsBevel(near, it.isSelected(), () -> boardBevelOn(idx)));
                return it;
            }
            javax.swing.JCheckBoxMenuItem it = new javax.swing.JCheckBoxMenuItem("Su nuožulnumu prie užpildo");
            if (idx >= 10) {
                int k = (idx - 10) / 3;
                List<lt.duru.braizytojas.model.InnerBoard> bs = lt.duru.braizytojas.views.LeafFrame.innerBoards(spec, geo);
                boolean free = spec.freeDesign() && k < bs.size();
                it.setSelected(k < bs.size() && bs.get(k).bevel());
                it.setEnabled(free);
                if (!free) it.setToolTipText("Vidurinio skersinio nuožulnumas keičiamas laisvame dizaine");
                it.addActionListener(e -> setInner(k, bs.get(k).withBevel(it.isSelected())));
            } else {
                lt.duru.braizytojas.model.FrameBoard fb = idx <= 1 ? lt.duru.braizytojas.model.FrameBoard.STILES : idx == 2 ? lt.duru.braizytojas.model.FrameBoard.TOP : lt.duru.braizytojas.model.FrameBoard.BOTTOM;
                it.setText("Su nuožulnumu prie užpildo (" + fb.label.toLowerCase() + ")");
                it.setSelected(spec.boardBevel(fb));
                it.addActionListener(e -> {
                    State before = State.of(spec);
                    spec.setBoardBevel(fb, it.isSelected());
                    pushed(before);
                });
            }
            return it;
        }

        /** Ar lenta (0–3 kraštinės, nuo 10 – vidinės) su nuožulnumu. */
        private boolean boardBevelAt(int idx) {
            if (idx >= 10) {
                int k = (idx - 10) / 3;
                return k < spec.innerBoards().size() && spec.innerBoards().get(k).bevel();
            }
            return spec.boardBevel(idx <= 1 ? lt.duru.braizytojas.model.FrameBoard.STILES : idx == 2 ? lt.duru.braizytojas.model.FrameBoard.TOP : lt.duru.braizytojas.model.FrameBoard.BOTTOM);
        }

        /** Lentai grąžinamas nuožulnumas (be atšaukimo taško – kviečiama iš {@code setCellsBevel}). */
        private void boardBevelOn(int idx) {
            if (idx >= 10) {
                int k = (idx - 10) / 3;
                if (k >= spec.innerBoards().size()) return;
                List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(spec.innerBoards());
                n.set(k, n.get(k).withBevel(true));
                spec.setInnerBoards(n);
            } else {
                spec.setBoardBevel(idx <= 1 ? lt.duru.braizytojas.model.FrameBoard.STILES : idx == 2 ? lt.duru.braizytojas.model.FrameBoard.TOP : lt.duru.braizytojas.model.FrameBoard.BOTTOM, true);
            }
        }

        /**
         * Laukai prie spustelėtos lentos vietos: vidinės lentos krašte – to krašto pusėje, viduryje – abiejose pusėse;
         * kraštinės lentos krašte – varčios vidaus pusėje.
         */
        private List<List<double[]>> cellsNear(int idx, int sx, int sy) {
            List<List<double[]>> out = new ArrayList<>();
            double wx = (sx - ox) / zoom, wy = worldY(sy);
            List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, geo);
            List<double[]> probes = new ArrayList<>();
            double d = 6 / zoom + 3;
            if (idx >= 10) {
                int k = (idx - 10) / 3, j = (idx - 10) % 3;
                List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(spec, geo);
                if (k >= ie.size() || ie.get(k) == null) return out;
                boolean vert = spec.innerBoards().get(k).vertical();
                double lo = vert ? ie.get(k)[0][0] : ie.get(k)[0][1], hi = vert ? ie.get(k)[1][0] : ie.get(k)[1][1];
                if (j != 1) probes.add(vert ? new double[] {lo - 3, wy} : new double[] {wx, lo - 3});
                if (j != 0) probes.add(vert ? new double[] {hi + 3, wy} : new double[] {wx, hi + 3});
            } else {
                boolean vert = idx <= 1;
                probes.add(vert ? new double[] {wx - d, wy} : new double[] {wx, wy - d});
                probes.add(vert ? new double[] {wx + d, wy} : new double[] {wx, wy + d});
            }
            for (double[] p : probes) {
                for (List<double[]> c : cs) {
                    if (cellPath(c).contains(p[0], p[1]) && !out.contains(c)) out.add(c);
                }
            }
            return out;
        }

        /** Laukas tarp karkaso lentų, kuriame yra taškas (staktos koordinatės), arba -1. */
        private int cellAt(double x, double y) {
            List<List<double[]>> cs = lt.duru.braizytojas.views.LeafFrame.cells(spec, geo);
            for (int i = 0; i < cs.size(); i++) {
                Path2D.Double path = new Path2D.Double();
                for (int k = 0; k < cs.get(i).size(); k++) {
                    double[] q = cs.get(i).get(k);
                    if (k == 0) path.moveTo(q[0], q[1]);
                    else path.lineTo(q[0], q[1]);
                }
                path.closePath();
                if (path.contains(x, y)) return i;
            }
            return -1;
        }

        /** Naujas elementas, centruotas spustelėjimo vietoje (varčios mm). */
        private void addAt(Tool t, double x, double y) {
            double w = t.shape == Shape.CIRCLE ? 300 : 400, h = t.shape == Shape.CIRCLE ? 300 : t.shape == Shape.LINE ? 0 : 500;
            switch (t) {
                case STRIP_H -> { w = 600; h = 40; }
                case STRIP_V -> { w = 40; h = 600; }
                case HANDLE_EXTRA -> { w = 40; h = 300; }
                default -> { }
            }
            if (t == Tool.POLY) {
                // Šešiakampis – taškus paskui galima tempti
                List<double[]> pts = new ArrayList<>();
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 2 + i * Math.PI / 3;
                    pts.add(new double[] {snapLeafX(x + 200 * Math.cos(a)), snapLeafY(y + 250 * Math.sin(a))});
                }
                elements.add(DesignElement.polygon(t.kind, pts, DesignElement.Attrs.DEFAULT));
            } else {
                double x0 = snapLeafX(x - w / 2), y0 = snapLeafY(y - h / 2);
                elements.add(t.create(x0, y0, w, h));
            }
            selected = elements.size() - 1;
            multi.clear();
            selVertex = selSeg = -1;
            commitDesign();
        }

        /** Vyrių padėtys ir skaičius (tuščias sąrašas – tolygiai). */
        private void hinges(List<Double> heights, int count) {
            State before = State.of(spec);
            spec.setHingeHeights(heights);
            if (heights.isEmpty()) spec.set(Param.HINGE_COUNT, count);
            pushed(before);
        }

        /** Braižomos laisvos formos taškai (varčios mm). */
        final List<double[]> polyDraft = new ArrayList<>();
        /** Pelė braižant laisvą formą (varčios mm). */
        private Point2D.Double polyMouse;

        /** Užbaigia laisvą formą (reikia bent 3 taškų). */
        private void finishPoly() {
            if (polyDraft.size() < 3) {
                hint("Laisvai formai reikia bent 3 taškų");
                return;
            }
            elements.add(DesignElement.polygon(Kind.PANEL, new ArrayList<>(polyDraft), DesignElement.Attrs.DEFAULT));
            selected = elements.size() - 1;
            multi.clear();
            selVertex = selSeg = -1;
            polyDraft.clear();
            setTool(Tool.SELECT);
            commitDesign();
        }

        private void track(MouseEvent e) {
            mouseX = (e.getX() - ox - viewShift * zoom) / zoom - doorCenter();
            mouseY = (oy - e.getY()) / zoom;
            if (geo != null && tool == Tool.POLY) {
                Point2D.Double p = toLeaf(e.getX(), e.getY());
                polyMouse = new Point2D.Double(snapLeafX(p.x), snapLeafY(p.y));
                if (!polyDraft.isEmpty()) repaint();
            }
            repaint(0, 0, getWidth(), RULER);
            repaint(0, 0, RULER, getHeight());
        }

        void zoomAt(double f, double px, double py) {
            double wx = (px - ox) / zoom, wy = (oy - py) / zoom;
            zoom = Math.max(minZoom(), Math.min(20, zoom * f));
            ox = px - wx * zoom;
            oy = py + wy * zoom;
            clampView();
            repaint();
        }

        /** Durų su siena ribos (pasaulio koordinatės). */
        private double[] viewBounds() {
            DoorGeometry g = geo != null ? geo : DoorGeometry.of(view());
            double[] b = withWindows(g.frameOffset(-250).bounds(), 250);
            return new double[] {b[0], Math.min(0, b[1]) - 150, b[2], b[3]};
        }

        /** Ribos, išplėstos langais (su paraštėmis {@code m}). */
        private double[] withWindows(double[] b, double m) {
            double[] r = b.clone();
            for (lt.duru.braizytojas.model.WindowUnit u : view().windows()) {
                double[] ub = u.bounds();
                r[0] = Math.min(r[0], ub[0] - m);
                r[2] = Math.max(r[2], ub[2] + m);
                r[3] = Math.max(r[3], ub[3] + m);
            }
            return r;
        }

        // ----- Langai -----

        /** Langas po žymekliu: {indeksas, režimas} (0 – vidus, 1–4 – kraštas), {@code null} – nėra. */
        private int[] windowAt(int px, int py) {
            if (spec == null) return null;
            List<lt.duru.braizytojas.model.WindowUnit> ws = view().windows();
            double[] door = doorBox(spec);
            double tol = 5;
            for (int i = ws.size() - 1; i >= 0; i--) {
                if (ws.get(i).free()) {
                    // Laisvas kontūras: tempiamas visas langas (dydis – taškais ar kortelėje)
                    Outline wo = ws.get(i).outline();
                    double wx = openX(px), wy = worldY(py);
                    if (wo.contains(wx, wy) || windowEdgeAt(wo, px, py) >= 0) return new int[] {i, 0};
                    continue;
                }
                double[] b = ws.get(i).bounds();
                Point2D.Double a = screen(b[0], b[3]), c = screen(b[2], b[1]);
                if (px < a.x - tol || px > c.x + tol || py < a.y - tol || py > c.y + tol) continue;
                // Kraštas, sutampantis su durų stakta, lieka durims (tempiant – keičiamos durys)
                boolean sharedL = Math.abs(b[0] - door[2]) < 0.5, sharedR = Math.abs(b[2]) < 0.5, sharedB = Math.abs(b[1] - door[3]) < 0.5;
                if (Math.abs(px - a.x) <= tol && !sharedL) return new int[] {i, 1};
                if (Math.abs(px - c.x) <= tol && !sharedR) return new int[] {i, 2};
                if (Math.abs(py - c.y) <= tol && b[1] > 0.5 && !sharedB) return new int[] {i, 3};
                if (Math.abs(py - a.y) <= tol) return new int[] {i, 4};
                if (px > a.x && px < c.x && py > a.y && py < c.y) return new int[] {i, 0};
            }
            return null;
        }

        private void windowPress(int i, int mode, MouseEvent e) {
            if (selWindow != i) winVert = -1;
            selWindow = i;
            selected = selVertex = selSeg = -1;
            multi.clear();
            selBoards.clear();
            part = null;
            dragWin = i;
            winMode = mode;
            winStart = spec.windows().get(i);
            winBefore = State.of(spec);
            pressX = openX(e.getX());
            pressY = worldY(e.getY());
            loadWindowProps();
            showCard();
        }

        /** Artimiausia prisitraukimo vieta (durų ir kitų langų kraštai) arba pati reikšmė. */
        private double snapTo(double v, List<Double> cands) {
            double best = v, bd = 8 / zoom;
            for (double c : cands) {
                if (Math.abs(c - v) < bd) {
                    bd = Math.abs(c - v);
                    best = c;
                }
            }
            if (best == v && snap.isSelected()) best = Math.round(v / stepMm()) * stepMm();
            return best;
        }

        private void windowDrag(MouseEvent e) {
            if (winMode >= 5) {
                windowShapeDrag(e);
                return;
            }
            double dx = openX(e.getX()) - pressX, dy = worldY(e.getY()) - pressY;
            double[] door = doorBox(spec);
            List<Double> xs = new ArrayList<>(List.of(door[0], door[2])), ys = new ArrayList<>(List.of(door[1], door[3]));
            for (int k = 0; k < spec.windows().size(); k++) {
                if (k == dragWin) continue;
                double[] ob = spec.windows().get(k).bounds();
                xs.add(ob[0]);
                xs.add(ob[2]);
                ys.add(ob[1]);
                ys.add(ob[3]);
            }
            lt.duru.braizytojas.model.WindowUnit u = winStart;
            double x0 = u.x(), y0 = u.y(), x1 = u.x() + u.w(), y1 = u.y() + u.h(), min = lt.duru.braizytojas.model.WindowUnit.MIN;
            switch (winMode) {
                case 0 -> {
                    double nx = snapTo(x0 + dx, xs), nx2 = snapTo(x1 + dx, xs);
                    double mx = Math.abs(nx - (x0 + dx)) <= Math.abs(nx2 - (x1 + dx)) && nx != x0 + dx ? nx - x0
                            : nx2 != x1 + dx ? nx2 - x1 : nx - x0;
                    double ny = snapTo(y0 + dy, ys), ny2 = snapTo(y1 + dy, ys);
                    double my = Math.abs(ny - (y0 + dy)) <= Math.abs(ny2 - (y1 + dy)) && ny != y0 + dy ? ny - y0
                            : ny2 != y1 + dy ? ny2 - y1 : ny - y0;
                    x0 += mx;
                    x1 += mx;
                    y0 = Math.max(0, y0 + my);
                    y1 = y0 + u.h();
                }
                case 1 -> x0 = Math.min(x1 - min, snapTo(x0 + dx, xs));
                case 2 -> x1 = Math.max(x0 + min, snapTo(x1 + dx, xs));
                case 3 -> y0 = Math.max(0, Math.min(y1 - min, snapTo(y0 + dy, ys)));
                default -> y1 = Math.max(y0 + min, snapTo(y1 + dy, ys));
            }
            lt.duru.braizytojas.model.WindowUnit n = u.sized(x0, y0, x1 - x0, y1 - y0);
            if (!placeable(spec, dragWin, n)) return; // persidengtų – lieka paskutinė tinkama vieta
            List<lt.duru.braizytojas.model.WindowUnit> list = new ArrayList<>(spec.windows());
            list.set(dragWin, n);
            draftWindows = list;
            hint("Langas " + Fmt.mm(Math.round(n.w())) + " × " + Fmt.mm(Math.round(n.h())) + " mm, apačia "
                    + Fmt.mm(Math.round(n.y())) + " mm nuo grindų");
            repaint();
        }

        private void windowRelease() {
            dragWin = -1;
            if (draftWindows != null) {
                List<lt.duru.braizytojas.model.WindowUnit> list = draftWindows;
                draftWindows = null;
                spec.setWindows(list);
                pushed(winBefore);
            }
            loadWindowProps();
            repaint();
        }

        // ----- Laisvo kontūro langas -----

        /** Pasirinkto laisvo kontūro lango rankenėlė po žymekliu: {5, taškas} ar {6, kraštinė (vidurio rutuliukas)}. */
        private int[] winShapeAt(int px, int py) {
            if (spec == null || selWindow < 0 || selWindow >= view().windows().size()) return null;
            lt.duru.braizytojas.model.WindowUnit u = view().windows().get(selWindow);
            if (!u.free()) return null;
            Outline o = u.outline();
            for (int k = 0; k < o.size(); k++) {
                Point2D.Double p = screen(o.vertex(k).x(), o.vertex(k).y());
                if (p.distance(px, py) <= 7) return new int[] {5, k};
            }
            for (int k = 0; k < o.size(); k++) {
                double[] m = o.seg(k).point(0.5);
                if (screen(m[0], m[1]).distance(px, py) <= 7) return new int[] {6, k};
            }
            return null;
        }

        /** Kontūro kraštinė per kelis taškus nuo žymeklio arba -1. */
        private int windowEdgeAt(Outline o, int px, int py) {
            double wx = openX(px), wy = worldY(py), tol = 6 / zoom;
            int best = -1;
            for (int k = 0; k < o.size(); k++) {
                double dd = o.seg(k).distance(wx, wy);
                if (dd <= tol) {
                    tol = dd;
                    best = k;
                }
            }
            return best;
        }

        private void windowShapePress(int[] h, MouseEvent e) {
            dragWin = selWindow;
            winMode = h[0];
            winIdx = h[1];
            winStart = spec.windows().get(selWindow);
            winBefore = State.of(spec);
            winVert = h[0] == 5 ? h[1] : -1;
            pressX = openX(e.getX());
            pressY = worldY(e.getY());
        }

        /** Taško tempimas (prisitraukia prie durų ir langų kraštų bei taškų) ar kraštinės lenkimas. */
        private void windowShapeDrag(MouseEvent e) {
            lt.duru.braizytojas.model.WindowUnit u = winStart;
            Outline o = u.outline();
            double mx = openX(e.getX()), my = worldY(e.getY());
            Outline r;
            if (winMode == 5) {
                List<Double> xs = new ArrayList<>(), ys = new ArrayList<>();
                Outline door = doorFrame(spec);
                for (Vertex v : door.vertices()) {
                    xs.add(v.x());
                    ys.add(v.y());
                }
                for (int k = 0; k < spec.windows().size(); k++) {
                    Outline wo = k == dragWin ? o : spec.windows().get(k).outline();
                    for (int j = 0; j < wo.size(); j++) {
                        if (k == dragWin && j == winIdx) continue;
                        xs.add(wo.vertex(j).x());
                        ys.add(wo.vertex(j).y());
                    }
                }
                double nx = snapTo(mx, xs), ny = Math.max(0, snapTo(my, ys));
                r = o.with(winIdx, o.vertex(winIdx).at(nx, ny));
                hint("Taškas " + (winIdx + 1) + ": x " + Fmt.mm(Math.round(nx)) + ", y " + Fmt.mm(Math.round(ny)) + " mm");
            } else {
                Seg s = o.seg(winIdx);
                double c = s.chord();
                if (c < 1) return;
                // Lenkimo kryptis – statmuo stygai (į tą pusę, kur lankas su teigiamu išgaubimu)
                double[] probe = new Seg(s.x1(), s.y1(), s.x2(), s.y2(), 0.5).point(0.5);
                double cxm = (s.x1() + s.x2()) / 2, cym = (s.y1() + s.y2()) / 2;
                double nxv = probe[0] - cxm, nyv = probe[1] - cym, nl = Math.hypot(nxv, nyv);
                double rise = ((mx - cxm) * nxv + (my - cym) * nyv) / nl;
                if (Math.abs(rise) < 8 / zoom) rise = 0;
                else if (snap.isSelected()) rise = Math.round(rise / stepMm()) * stepMm();
                double bulge = Math.max(-1, Math.min(1, 2 * rise / c));
                r = o.with(winIdx, o.vertex(winIdx).withBulge(bulge));
                hint(rise == 0 ? "Tiesi kraštinė" : "Kraštinės išlinkis " + Fmt.mm(Math.round(Math.abs(rise))) + " mm");
            }
            if (r.selfIntersects()) return;
            lt.duru.braizytojas.model.WindowUnit n = new lt.duru.braizytojas.model.WindowUnit(0, 0, 0, 0, 0, u.profile(), r, u.bars());
            if (!placeable(spec, dragWin, n)) return;
            List<lt.duru.braizytojas.model.WindowUnit> list = new ArrayList<>(spec.windows());
            list.set(dragWin, n);
            draftWindows = list;
            repaint();
        }

        /** Naujas taškas lango kraštinėje (stačiakampis ar arkinis langas pirma tampa laisvo kontūro). */
        void insertWindowVertex(int wi, int seg, int px, int py) {
            lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(wi).toFree();
            Outline o = u.outline();
            Outline r = o.split(seg, paramOn(o.seg(seg), openX(px), worldY(py)));
            winVert = seg + 1;
            setWindow(wi, new lt.duru.braizytojas.model.WindowUnit(0, 0, 0, 0, 0, u.profile(), r, u.bars()));
            loadWindowProps();
            hint("Pridėtas taškas " + (seg + 2) + " – tempkite jį.");
        }

        void removeWindowVertex(int wi, int k) {
            lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(wi);
            Outline o = u.outline();
            if (o.size() <= 3) {
                hint("Lango kontūrui reikia bent 3 taškų.");
                return;
            }
            Outline r = o.remove(k);
            if (r.selfIntersects()) {
                hint("Pašalinus tašką kraštinės kirstųsi.");
                return;
            }
            winVert = -1;
            setWindow(wi, new lt.duru.braizytojas.model.WindowUnit(0, 0, 0, 0, 0, u.profile(), r, u.bars()));
            loadWindowProps();
        }

        /** Lango kontekstinis meniu (taškas, kraštinė ar visas langas); {@code false} – po žymekliu lango nėra. */
        private boolean windowMenu(int x, int y) {
            int[] wv = winShapeAt(x, y);
            int[] wh = wv == null ? windowAt(x, y) : null;
            if (wv == null && wh == null) return false;
            int wi = wv != null ? selWindow : wh[0];
            if (selWindow != wi) winVert = -1;
            selWindow = wi;
            selected = selVertex = selSeg = -1;
            multi.clear();
            loadWindowProps();
            showCard();
            lt.duru.braizytojas.model.WindowUnit u = spec.windows().get(wi);
            javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
            if (wv != null && wv[0] == 5) {
                int k = wv[1];
                winVert = k;
                item(m, "Pašalinti tašką " + (k + 1), Icons.Kind.REMOVE_POINT, () -> removeWindowVertex(wi, k))
                        .setEnabled(u.outline().size() > 3);
            } else if (wv != null) {
                int k = wv[1];
                item(m, "Tiesi kraštinė", Icons.Kind.STRAIGHT, () -> {
                    Outline o = u.outline();
                    setWindow(wi, new lt.duru.braizytojas.model.WindowUnit(0, 0, 0, 0, 0, u.profile(), o.with(k, o.vertex(k).withBulge(0)), u.bars()));
                }).setEnabled(Math.abs(u.outline().vertex(k).bulge()) > 1e-9);
                item(m, "Pridėti tašką kraštinės viduryje", Icons.Kind.ADD_POINT, () -> {
                    Outline o = u.outline();
                    winVert = k + 1;
                    setWindow(wi, new lt.duru.braizytojas.model.WindowUnit(0, 0, 0, 0, 0, u.profile(), o.split(k, 0.5), u.bars()));
                });
            } else {
                // Spustelėta prie pat kampo – jį galima pašalinti iš karto
                for (int c = 0; c < lt.duru.braizytojas.model.WindowUnit.CORNERS.size(); c++) {
                    int corner = c, k = u.cornerVertex(c);
                    if (k < 0 || screen(u.outline().vertex(k).x(), u.outline().vertex(k).y()).distance(x, y) > 12) continue;
                    item(m, "Pašalinti šį kampą", Icons.Kind.REMOVE_POINT, () -> removeWindowCorner(wi, corner))
                            .setEnabled(u.withoutCorner(c) != null);
                }
                int seg = windowEdgeAt(u.outline(), x, y);
                if (seg >= 0) {
                    item(m, "Pridėti tašką čia", Icons.Kind.ADD_POINT, () -> insertWindowVertex(wi, seg, x, y));
                }
                m.add(cornerMenu(wi));
                item(m, "Laisvas kontūras", Icons.Kind.CURVE, DoorDesigner.this::windowToFree).setEnabled(!u.free());
                item(m, "Stačiakampis langas", Icons.Kind.RESET_RECT, DoorDesigner.this::windowToRect).setEnabled(u.shaped());
                m.add(barItems(barsMenu(u.bars(), DoorDesigner.this::applyWindowBars), x, y));
                m.addSeparator();
                item(m, "Šalinti langą", Icons.Kind.DELETE, DoorDesigner.this::deleteSelected);
            }
            repaint();
            m.show(this, x, y);
            return true;
        }

        /** Pasirinkto laisvo kontūro lango taškai (kvadratėliai) ir kraštinių vidurio rutuliukai. */
        private void windowHandles(Graphics2D g) {
            if (selWindow < 0 || selWindow >= view().windows().size()) return;
            lt.duru.braizytojas.model.WindowUnit u = view().windows().get(selWindow);
            if (!u.free()) return;
            Outline o = u.outline();
            g.setStroke(new BasicStroke(1.5f));
            for (int k = 0; k < o.size(); k++) {
                double[] m = o.seg(k).point(0.5);
                Point2D.Double p = screen(m[0], m[1]);
                Ellipse2D.Double c = new Ellipse2D.Double(p.x - 4.5, p.y - 4.5, 9, 9);
                g.setColor(Color.WHITE);
                g.fill(c);
                g.setColor(SELECT);
                g.draw(c);
            }
            for (int k = 0; k < o.size(); k++) {
                Point2D.Double p = screen(o.vertex(k).x(), o.vertex(k).y());
                Rectangle2D.Double r = new Rectangle2D.Double(p.x - 5, p.y - 5, 10, 10);
                g.setColor(k == winVert ? SELECT : Color.WHITE);
                g.fill(r);
                g.setColor(SELECT);
                g.draw(r);
            }
        }

        // ----- Dekoratyvinių stiklajuosčių vietos -----

        /** Pasirinktas stiklas (varčios elementas ar langas): juostelės, matomo stiklo ribos ir jų atvaizdavimas ekrane. */
        private record BarGlass(int owner, lt.duru.braizytojas.model.GlassBars bars, double[] box, AffineTransform at) {
            double len(boolean vertical) {
                return vertical ? box[2] - box[0] : box[3] - box[1];
            }

            /** Ekrano taškas stiklo koordinatėmis (nuo matomo stiklo kairės ir apačios). */
            Point2D.Double local(double x, double y) {
                Point2D.Double p = new Point2D.Double();
                try {
                    at.inverseTransform(new Point2D.Double(x, y), p);
                } catch (java.awt.geom.NoninvertibleTransformException e) {
                    return new Point2D.Double(-1e9, -1e9);
                }
                return new Point2D.Double(p.x - box[0], p.y - box[1]);
            }

            Point2D.Double screen(double x, double y) {
                Point2D.Double p = new Point2D.Double();
                at.transform(new Point2D.Double(box[0] + x, box[1] + y), p);
                return p;
            }
        }

        /** Juostelė: stiklas (žr. {@link BarGlass#owner}), kryptis ir eilės numeris. */
        private record BarRef(int owner, boolean vertical, int index) {
        }

        /** Pasirinkta juostelė ir tempiama juostelė (jos paspaudimo vieta, būsena prieš tempiant). */
        private BarRef selBar, dragBar;
        private double barGrab;
        private boolean barMoved;
        private State barBefore;

        /** Stiklas, kurio juosteles galima tempti: vienas pasirinktas neužrakintas elementas arba pasirinktas langas. */
        private BarGlass barGlass() {
            if (spec == null || geo == null) return null;
            List<lt.duru.braizytojas.model.WindowUnit> ws = draftWindows != null ? draftWindows : spec.windows();
            if (selWindow >= 0 && selWindow < ws.size()) {
                lt.duru.braizytojas.model.WindowUnit u = ws.get(selWindow);
                return new BarGlass(-1 - selWindow, u.bars(), u.opening().bounds(), at());
            }
            if (selection().size() != 1) return null;
            DesignElement e = elements.get(selected);
            if (e.kind() != Kind.GLASS || e.locked()) return null;
            AffineTransform t = leafAt();
            t.concatenate(e.rotation());
            return new BarGlass(selected, e.attrs().bars(), e.clearBounds(), t);
        }

        /** Pasirinkta juostelė, jei ji tebėra pasirinktame stikle. */
        private BarRef currentBar(BarGlass b) {
            if (b == null || selBar == null || selBar.owner() != b.owner()) return null;
            return selBar.index() < (selBar.vertical() ? b.bars().cols() : b.bars().rows()) - 1 ? selBar : null;
        }

        private BarRef barAt(int x, int y) {
            BarGlass b = tool == Tool.SELECT ? barGlass() : null;
            if (b == null || !b.bars().active()) return null;
            Point2D.Double p = b.local(x, y);
            if (p.x < 0 || p.y < 0 || p.x > b.len(true) || p.y > b.len(false)) return null;
            double w = b.bars().width(), tol = Math.max(0, 5 / zoom - w / 2);
            for (boolean v : new boolean[] {true, false}) {
                double[] s = b.bars().starts(v, b.len(v));
                for (int i = 0; i < s.length; i++) {
                    double q = v ? p.x : p.y;
                    if (q >= s[i] - tol && q <= s[i] + w + tol) return new BarRef(b.owner(), v, i);
                }
            }
            return null;
        }

        /** Juostelė po pele, jei jos neuždengia svarbesnis objektas (taškas, rankenėlė, vyris, lenta, kitas elementas). */
        private BarRef barUnder(Hit h, int x, int y) {
            return switch (h.kind()) {
                case VERTEX, MID, HANDLE, HINGE, BOARD -> null;
                case ELEMENT -> selWindow < 0 && h.index() == selected ? barAt(x, y) : null;
                default -> barAt(x, y);
            };
        }

        private void barPress(BarRef r, MouseEvent e) {
            BarGlass b = barGlass();
            selBar = dragBar = r;
            barMoved = false;
            barBefore = State.of(spec);
            Point2D.Double p = b.local(e.getX(), e.getY());
            barGrab = (r.vertical() ? p.x : p.y) - b.bars().starts(r.vertical(), b.len(r.vertical()))[r.index()];
            hint("Juostelė: tempkite arba spustelėkite atstumą ir įveskite tikslų; rodyklės – pastumti, Delete – pašalinti.");
        }

        private void barDrag(MouseEvent e) {
            BarGlass b = barGlass();
            if (b == null) return;
            if (!barMoved && Point2D.distance(e.getX(), e.getY(), pressPX, pressPY) < 3) return;
            boolean v = dragBar.vertical();
            double len = b.len(v), w = b.bars().width();
            Point2D.Double p = b.local(e.getX(), e.getY());
            double at = (v ? p.x : p.y) - barGrab;
            double[] s = b.bars().starts(v, len);
            int i = dragBar.index();
            double lo = i == 0 ? 0 : s[i - 1] + w, hi = i == s.length - 1 ? len : s[i + 1];
            double to = Math.round(at);
            if (!e.isAltDown()) {
                if (snap.isSelected()) to = Math.round(at / stepMm()) * stepMm();
                // Vidurys tarp kaimynų ir stiklo vidurys
                for (double c : new double[] {(lo + hi - w) / 2, (len - w) / 2}) if (Math.abs(at - c) * zoom < 6) to = c;
            }
            lt.duru.braizytojas.model.GlassBars n = b.bars().moved(v, i, to, len);
            barMoved = true;
            setBars(b, n, false);
            double st = n.starts(v, len)[i];
            hint("Juostelė: " + Fmt.mm(Math.round(st * 10) / 10.0) + (v ? " mm nuo stiklo kairės, " : " mm nuo stiklo apačios, ")
                    + Fmt.mm(Math.round((len - st - w) * 10) / 10.0) + (v ? " mm iki dešinės" : " mm iki viršaus") + " (Alt – be prisitraukimo)");
            repaint();
        }

        private void barRelease() {
            dragBar = null;
            if (!barMoved) {
                repaint();
                return;
            }
            barMoved = false;
            if (draftWindows != null) {
                List<lt.duru.braizytojas.model.WindowUnit> list = draftWindows;
                draftWindows = null;
                spec.setWindows(list);
                pushed(barBefore);
                loadWindowProps();
            } else {
                commitDesign();
            }
        }

        /** Naujos juostelės stiklui; {@code commit} – iš karto su atšaukimu, kitaip – tik rodoma (tempiant). */
        private void setBars(BarGlass b, lt.duru.braizytojas.model.GlassBars n, boolean commit) {
            if (b.owner() >= 0) {
                DesignElement e = elements.get(b.owner());
                elements.set(b.owner(), e.withAttrs(e.attrs().withBars(n)));
                if (commit) commitDesign();
                return;
            }
            int i = -1 - b.owner();
            if (commit) {
                setWindow(i, spec.windows().get(i).withBars(n));
                loadWindowProps();
            } else {
                List<lt.duru.braizytojas.model.WindowUnit> list = new ArrayList<>(spec.windows());
                list.set(i, list.get(i).withBars(n));
                draftWindows = list;
            }
        }

        /** Juostelė į tikslią vietą: {@code start} – nuo stiklo kairės ar apačios iki juostelės krašto. */
        private void placeBar(BarRef r, double start) {
            BarGlass b = barGlass();
            if (b == null || b.owner() != r.owner()) return;
            double len = b.len(r.vertical());
            double[] lim = b.bars().range(r.vertical(), r.index(), len);
            if (start < lim[0] - 0.05 || start > lim[1] + 0.05) {
                hint("Juostelė čia netelpa: nuo stiklo krašto iki jos gali būti " + Fmt.mm(Math.ceil(lim[0])) + "–"
                        + Fmt.mm(Math.floor(lim[1])) + " mm (pirma patraukite kaimyninę).");
                return;
            }
            setBars(b, b.bars().moved(r.vertical(), r.index(), start, len), true);
        }

        private void removeBar(BarRef r) {
            BarGlass b = barGlass();
            if (b == null || b.owner() != r.owner()) return;
            selBar = null;
            setBars(b, b.bars().removed(r.vertical(), r.index(), b.len(r.vertical())), true);
        }

        /** Nauja juostelė, kurios vidurys – paspaudimo vietoje. */
        private void addBar(boolean vertical, int x, int y) {
            BarGlass b = barGlass();
            if (b == null) return;
            Point2D.Double p = b.local(x, y);
            double start = Math.round((vertical ? p.x : p.y) - b.bars().width() / 2);
            lt.duru.braizytojas.model.GlassBars n = b.bars().added(vertical, start, b.len(vertical));
            if (n == null) {
                hint("Juostelė čia netelpa – per arti stiklo krašto ar kitos juostelės.");
                return;
            }
            int i = 0;
            for (double s : b.bars().starts(vertical, b.len(vertical))) if (s < start) i++;
            selBar = new BarRef(b.owner(), vertical, i);
            setBars(b, n, true);
        }

        /** Meniu papildymas: pridėti ar pašalinti juostelę spustelėtoje vietoje. */
        private javax.swing.JMenu barItems(javax.swing.JMenu m, int x, int y) {
            BarGlass b = barGlass();
            if (b == null) return m;
            m.addSeparator();
            javax.swing.JMenuItem av = new javax.swing.JMenuItem("Pridėti vertikalią čia");
            av.addActionListener(e -> addBar(true, x, y));
            m.add(av);
            javax.swing.JMenuItem ah = new javax.swing.JMenuItem("Pridėti horizontalią čia");
            ah.addActionListener(e -> addBar(false, x, y));
            m.add(ah);
            BarRef r = barAt(x, y);
            javax.swing.JMenuItem del = new javax.swing.JMenuItem("Pašalinti šią juostelę");
            del.setEnabled(r != null);
            del.addActionListener(e -> removeBar(r));
            m.add(del);
            javax.swing.JMenuItem eq = new javax.swing.JMenuItem("Vienodi langeliai");
            eq.setEnabled(b.bars().custom());
            eq.addActionListener(e -> setBars(b, b.bars().equalized(), true));
            m.add(eq);
            return m;
        }

        /** Pasirinkta juostelė paryškinama, abipus – paspaudžiami atstumai iki stiklo kraštų. */
        private void barOverlay(Graphics2D g) {
            BarGlass b = barGlass();
            BarRef r = currentBar(b);
            if (r == null) return;
            boolean v = r.vertical();
            double len = b.len(v), other = b.len(!v), w = b.bars().width(), s = b.bars().starts(v, len)[r.index()];
            Path2D.Double box = new Path2D.Double();
            double[][] c = v ? new double[][] {{s, 0}, {s + w, 0}, {s + w, other}, {s, other}}
                    : new double[][] {{0, s}, {other, s}, {other, s + w}, {0, s + w}};
            for (int i = 0; i < 4; i++) {
                Point2D.Double p = b.screen(c[i][0], c[i][1]);
                if (i == 0) box.moveTo(p.x, p.y);
                else box.lineTo(p.x, p.y);
            }
            box.closePath();
            g.setColor(SELECT);
            g.setStroke(new BasicStroke(2f));
            g.draw(box);
            g.setFont(getFont().deriveFont(Font.BOLD, 11f));
            double q = other * (v ? 0.12 : 0.85);
            gapDim(g, v ? b.screen(0, q) : b.screen(q, 0), v ? b.screen(s, q) : b.screen(q, s), s,
                    v ? "Nuo stiklo kairės iki juostelės" : "Nuo stiklo apačios iki juostelės", d -> placeBar(r, d));
            gapDim(g, v ? b.screen(s + w, q) : b.screen(q, s + w), v ? b.screen(len, q) : b.screen(q, len), len - s - w,
                    v ? "Nuo juostelės iki stiklo dešinės" : "Nuo juostelės iki stiklo viršaus", d -> placeBar(r, len - w - d));
        }

        /** Dekoratyvinės stiklajuostės ant stiklo. */
        private void bars(Graphics2D g, AffineTransform at, List<Area> areas) {
            for (Area a : areas) {
                java.awt.Shape sh = at.createTransformedShape(a);
                g.setStroke(new BasicStroke(1f));
                g.setColor(STRIP_FILL);
                g.fill(sh);
                g.setColor(WOOD_EDGE);
                g.draw(sh);
            }
        }

        /** Langai: stakta, stiklas su stiklajuostėmis, pasirinktas – paryškintas, matmenys – paspaudžiami. */
        private void windows(Graphics2D g, DoorSpec vs) {
            AffineTransform at = at();
            List<lt.duru.braizytojas.model.WindowUnit> ws = vs.windows();
            for (int i = 0; i < ws.size(); i++) {
                lt.duru.braizytojas.model.WindowUnit u = ws.get(i);
                Area fr = new Area(u.outline().path());
                Area gl = new Area(u.opening().path());
                fr.subtract(gl);
                g.setColor(FRAME);
                g.fill(at.createTransformedShape(fr));
                g.setColor(GLASS_FILL);
                g.fill(at.createTransformedShape(gl));
                g.setColor(WOOD_EDGE);
                g.setStroke(new BasicStroke(1f));
                g.draw(at.createTransformedShape(fr));
                double bw = lt.duru.braizytojas.model.WindowUnit.BEAD_W;
                // Stiklajuostė – staktos falce, lygiai su angos kraštu
                double rest = u.profile() - bw;
                if (rest > 1) {
                    g.setColor(new Color(0x8D6E63));
                    g.draw(at.createTransformedShape(u.outline().offset(rest, rest).path()));
                }
                bars(g, at, u.barPieces().stream().map(lt.duru.braizytojas.model.GlassBars.Piece::area).toList());
                boolean sel = i == selWindow;
                if (sel) {
                    g.setColor(SELECT);
                    g.setStroke(new BasicStroke(2.5f));
                    g.draw(at.createTransformedShape(u.outline().path()));
                }
                // Plotis – viršuje viduje, aukštis – lango viduryje (spustelėjus – įvedami)
                double[] b = u.bounds();
                int ii = i;
                Point2D.Double top = screen((b[0] + b[2]) / 2, b[3]), mid = screen((b[0] + b[2]) / 2, b[1] + (b[3] - b[1]) * 0.35);
                g.setFont(getFont().deriveFont(Font.BOLD, 12f));
                sizeLabel(g, Fmt.mm(Math.round(u.w())), top.x, top.y + 18, "Lango plotis", u.w(), v -> resizeWindow(ii, v, -1));
                sizeLabel(g, "↕ " + Fmt.mm(Math.round(u.h())), mid.x, Math.max(mid.y, top.y + 36), "Lango aukštis", u.h(),
                        v -> resizeWindow(ii, -1, v));
            }
        }

        /** Mažiausias mastelis – durys užima bent trečdalį to, ką rodo „Visas vaizdas“. */
        private double minZoom() {
            if (spec == null || getWidth() <= RULER + 60 || getHeight() <= RULER + 60) return 0.02;
            double[] b = viewBounds();
            double fitZ = Math.min((getWidth() - RULER - 60) / (b[2] - b[0]), (getHeight() - RULER - 60) / (b[3] - b[1]));
            return Math.max(0.02, fitZ / 3);
        }

        /** Neleidžia nustumti vaizdo į tuščią vietą: durų ribos visada bent iš dalies matomos. */
        private void clampView() {
            if (spec == null || getWidth() <= 0) return;
            double[] b = viewBounds();
            double x0 = ox + b[0] * zoom, x1 = ox + b[2] * zoom;   // ekrano kraštai
            double y0 = oy - b[3] * zoom, y1 = oy - b[1] * zoom;   // viršus, apačia
            double w = getWidth(), h = getHeight();
            double mx = Math.min(150, (x1 - x0) / 2), my = Math.min(150, (y1 - y0) / 2);
            if (x1 < RULER + mx) ox += RULER + mx - x1;
            if (x0 > w - mx) ox -= x0 - (w - mx);
            if (y1 < RULER + my) oy += RULER + my - y1;
            if (y0 > h - my) oy -= y0 - (h - my);
        }

        void fit() {
            if (spec == null || getWidth() <= 0) return;
            DoorGeometry g = DoorGeometry.of(view());
            double[] b = withWindows(g.frameOffset(-250).bounds(), 250);
            double bw = b[2] - b[0], bh = b[3] - b[1] + 150;
            zoom = Math.min((getWidth() - RULER - 60) / bw, (getHeight() - RULER - 60) / bh);
            ox = RULER + (getWidth() - RULER - bw * zoom) / 2 - b[0] * zoom;
            oy = getHeight() - 30 - 150 * zoom;
            needsFit = false;
            repaint();
        }

        // Koordinačių keitimas: pasaulio (staktos) ↔ ekrano.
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
            return (px - ox) / zoom;
        }

        private double worldY(int py) {
            return (oy - py) / zoom;
        }

        private Point2D.Double openScreen(double x, double y) {
            return screen(x, y);
        }

        private Point2D.Double leafScreen(double x, double y) {
            return screen(x + geo.leafLeft(), y + geo.leafBottom());
        }

        /** Fono paveikslėlis virš varčios ir elementų, pusiau permatomas (braižoma jį sekant). */
        private void background(Graphics2D g) {
            lt.duru.braizytojas.model.Background b = spec.background();
            if (b == null || !b.visible()) return;
            java.awt.image.BufferedImage im = bgImage();
            if (im == null) return;
            double h = b.w() * im.getHeight() / im.getWidth();
            AffineTransform t = leafAt();
            t.translate(b.x(), b.y() + h);
            t.scale(b.w() / im.getWidth(), -h / im.getHeight());
            java.awt.Composite old = g.getComposite();
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, (float) b.opacity()));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(im, t, null);
            g.setComposite(old);
            if (bgEdit || bgCalib > 0) {
                Point2D.Double a = leafScreen(b.x(), b.y() + h), c = leafScreen(b.x() + b.w(), b.y());
                g.setColor(new Color(0xFF, 0x8F, 0x00));
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(new Rectangle2D.Double(a.x, a.y, c.x - a.x, c.y - a.y));
            }
            if (bgEdit) {
                // Kampų kvadratėliai – tempiant keičiamas dydis (proporcijos išlieka)
                g.setStroke(new BasicStroke(1.5f));
                for (Point2D.Double q : bgCorners()) {
                    Rectangle2D.Double r = new Rectangle2D.Double(q.x - HANDLE, q.y - HANDLE, 2 * HANDLE, 2 * HANDLE);
                    g.setColor(Color.WHITE);
                    g.fill(r);
                    g.setColor(new Color(0xFF, 0x8F, 0x00));
                    g.draw(r);
                }
            }
            if (bgCalib == 2 && bgP1 != null) {
                Point2D.Double p = leafScreen(bgP1.x, bgP1.y);
                g.setColor(new Color(0xD3, 0x2F, 0x2F));
                g.setStroke(new BasicStroke(2f));
                g.draw(new Line2D.Double(p.x - 8, p.y, p.x + 8, p.y));
                g.draw(new Line2D.Double(p.x, p.y - 8, p.x, p.y + 8));
            }
        }

        /** Fono kampai ekrane: 0 – apatinis kairys, 1 – apatinis dešinys, 2 – viršutinis dešinys, 3 – viršutinis kairys. */
        private Point2D.Double[] bgCorners() {
            lt.duru.braizytojas.model.Background b = spec.background();
            java.awt.image.BufferedImage im = bgImage();
            if (b == null || im == null) return new Point2D.Double[0];
            double h = b.w() * im.getHeight() / im.getWidth();
            return new Point2D.Double[] {leafScreen(b.x(), b.y()), leafScreen(b.x() + b.w(), b.y()),
                leafScreen(b.x() + b.w(), b.y() + h), leafScreen(b.x(), b.y() + h)};
        }

        /** Fono kampas po pele arba -1. */
        private int bgCornerAt(int x, int y) {
            Point2D.Double[] cs = bgCorners();
            for (int i = 0; i < cs.length; i++) if (cs[i].distance(x, y) <= HANDLE + 4) return i;
            return -1;
        }

        /** Tempiamas fono kampas ({@code -1} – tempiamas visas fonas) ir priešingas kampas (varčios mm). */
        private int bgCorner = -1;
        private Point2D.Double bgAnchor;

        /** Fono tempimo pradžia (varčios mm) ir fono vieta tuo metu. */
        private Point2D.Double bgGrab;
        private lt.duru.braizytojas.model.Background bgStart;

        private AffineTransform leafAt() {
            AffineTransform t = at();
            t.translate(geo.leafLeft(), geo.leafBottom());
            return t;
        }

        // ----- Vyriai -----

        /** Vyrio, ant kurio paspausta, indeksas (tik pasirinkimo įrankiu). */
        private int hingeAt(int x, int y) {
            if (geo == null || tool != Tool.SELECT) return -1;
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

        private void contourDrag(MouseEvent e) {
            if (dragStart == null) return;
            double px = openX(e.getX()), py = worldY(e.getY());
            if (dragVerts != null) {
                double dx = snapMm(px - pressX), dy = snapMm(py - pressY);
                Outline moved = movedVertices(dragStart, dragVerts, dx, dy);
                viewShift = moved.vertex(0).x();
                draft = moved.translated(-viewShift, 0);
                hint("Taškų: " + dragVerts.size() + "  ·  poslinkis X " + Fmt.mm(dx) + ", Y " + Fmt.mm(dy) + " mm  ·  anga "
                        + Fmt.mm(draft.vertex(1).x()) + " × " + Fmt.mm(draft.height()) + " mm");
                loadProps();
                repaint();
                return;
            }
            if (dragVertex >= 0) {
                double[] p = snapPoint(dragStart, dragVertex, px, py);
                Outline moved = moveVertex(dragStart, dragVertex, p[0], p[1], symAtStart);
                viewShift = moved.vertex(0).x();
                draft = moved.translated(-viewShift, 0);
                Vertex nv = draft.vertex(dragVertex);
                double w = draft.vertex(1).x();
                hint("Taškas " + (dragVertex + 1) + ": X " + Fmt.mm(nv.x() - w / 2) + " (nuo vidurio), Y " + Fmt.mm(nv.y())
                        + " mm  ·  angos plotis " + Fmt.mm(w) + " mm");
            } else if (dragEdge >= 0) {
                moveEdge(px, py);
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

        /**
         * Kraštinė perstumiama lygiagrečiai: abu jos galai juda kartu. Šonai prie grindų – tik horizontaliai (plotis),
         * simetriška pati sau kraštinė (pvz., viršus) – tik vertikaliai (aukštis).
         */
        private void moveEdge(double px, double py) {
            int k = dragEdge, n = dragStart.size(), k2 = (k + 1) % n;
            double dx = px - pressX, dy = py - pressY;
            boolean sideEdge = k == 1 || k == n - 1;
            if (sideEdge) dy = 0;
            if (symAtStart && mirrorSeg(k, n) == k) dx = 0;
            if (snap.isSelected()) {
                dx = Math.round(dx / stepMm()) * stepMm();
                dy = Math.round(dy / stepMm()) * stepMm();
            } else {
                dx = Math.round(dx);
                dy = Math.round(dy);
            }
            Vertex a = dragStart.vertex(k), b = dragStart.vertex(k2);
            Outline r = moveVertex(dragStart, k, a.x() + dx, a.y() + dy, symAtStart);
            if (!sideEdge) r = moveVertex(r, k2, b.x() + dx, b.y() + dy, symAtStart);
            viewShift = r.vertex(0).x();
            draft = r.translated(-viewShift, 0);
            hint("Kraštinė " + (k + 1) + "–" + (k2 + 1) + ": poslinkis X " + Fmt.mm(dx) + ", Y " + Fmt.mm(dy)
                    + " mm  ·  anga " + Fmt.mm(draft.vertex(1).x()) + " × " + Fmt.mm(draft.height()) + " mm");
        }

        private void contourRelease() {
            Outline d = draft;
            dragVerts = null;
            dragVertex = dragSeg = dragEdge = -1;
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
            if (bandFrom != null) {
                bandTo = p;
                repaint();
                return;
            }
            if (boardsAtPress != null && pressWorld != null) {
                groupMove(p, e.isAltDown());
                return;
            }
            if (original == null || pressWorld == null) return;
            double dx = p.x - pressWorld.x, dy = p.y - pressWorld.y;
            if (!originals.isEmpty() && groupFrom != null) {
                groupResize(p, e.isShiftDown(), e.isAltDown());
                return;
            }
            if (!originals.isEmpty()) {
                // Keli elementai tempiami kartu; tinklelis – pagal pagrindinį
                DesignElement o0 = originals.get(selected);
                double sx = snapLeafX(o0.x() + dx) - o0.x(), sy = snapLeafY(o0.y() + dy) - o0.y();
                // Prisitraukimas prie kitų objektų – pagal visų tempiamų bendras ribas
                double[] u = null;
                for (DesignElement oe : originals.values()) {
                    double[] f = oe.footprint();
                    u = u == null ? f.clone() : new double[] {Math.min(u[0], f[0]), Math.min(u[1], f[1]), Math.max(u[2], f[2]), Math.max(u[3], f[3])};
                }
                double[] c = objectSnap(new double[] {u[0] + sx, u[1] + sy, u[2] + sx, u[3] + sy}, originals.keySet(), e.isAltDown());
                sx += c[0];
                sy += c[1];
                for (Map.Entry<Integer, DesignElement> en : originals.entrySet()) {
                    if (!en.getValue().locked()) elements.set(en.getKey(), en.getValue().moved(sx, sy));
                }
                hint("Perkelta: " + Fmt.mm(sx) + ", " + Fmt.mm(sy) + " mm  ·  elementų " + originals.size());
                loadProps();
                repaint();
                return;
            }
            // Tas pats tinklelis kaip kuriant: x – nuo varčios vidurio, y – nuo apačios
            DesignElement e2;
            if (handle < 0) {
                double mx = snapLeafX(original.x() + dx) - original.x(), my = snapLeafY(original.y() + dy) - original.y();
                double[] f = original.footprint();
                double[] c = objectSnap(new double[] {f[0] + mx, f[1] + my, f[2] + mx, f[3] + my}, java.util.Set.of(selected),
                        e.isAltDown());
                e2 = original.moved(mx + c[0], my + c[1]);
            } else {
                e2 = snapResize(resized(original, handle, p, e.isShiftDown()), handle, e.isAltDown());
            }
            elements.set(selected, e2);
            double[] b = e2.bounds();
            if (handle >= 0 && handle == rotHandle(original)) {
                hint("Kampas " + Fmt.mm(e2.angle()) + "°  ·  Shift – kas 15°; prie 0°, 45°, 90° prisitraukia");
            } else {
                hint("X " + Fmt.mm(b[0]) + "  Y " + Fmt.mm(b[1]) + "  ·  " + Fmt.mm(b[2] - b[0]) + " × " + Fmt.mm(b[3] - b[1]) + " mm"
                        + (e2.angle() != 0 ? "  ·  pasuktas " + Fmt.mm(e2.angle()) + "°" : ""));
            }
            loadProps();
            repaint();
        }

        /** Tempimo pradžioje: vidinės lentos, užpildytų laukų ribos ir būsena (atšaukimui); {@code pressBoard} – spausta lenta. */
        private List<lt.duru.braizytojas.model.InnerBoard> boardsAtPress;
        private Map<Integer, List<double[]>> fcAtPress;
        private State stateAtPress;
        private int pressBoard = -1;

        /** Pasirinkti elementai ir lentos tempiami kartu ({@code board} – spausta lenta arba -1). */
        private void startGroupMove(MouseEvent e, int board) {
            pressWorld = toLeaf(e.getX(), e.getY());
            original = selected >= 0 && selected < elements.size() ? elements.get(selected) : null;
            originals.clear();
            for (int k : selection()) originals.put(k, elements.get(k));
            boardsAtPress = new ArrayList<>(spec.innerBoards());
            fcAtPress = filledCells();
            stateAtPress = State.of(spec);
            pressBoard = board;
            draftInner = null;
            handle = -1;
            groupFrom = null;
        }

        private void groupMove(Point2D.Double p, boolean alt) {
            double dx = p.x - pressWorld.x, dy = p.y - pressWorld.y;
            List<Integer> bs = boardSelection();
            DesignElement o0 = original;
            double sx, sy;
            if (o0 != null) {
                sx = snapLeafX(o0.x() + dx) - o0.x();
                sy = snapLeafY(o0.y() + dy) - o0.y();
            } else {
                sx = snapMm(dx);
                sy = snapMm(dy);
            }
            // Lentos juda kartu – prisitraukiama tik prie tinklelio (kitaip elementai trauktųsi prie pačių tempiamų lentų)
            guideX = guideY = null;
            for (Map.Entry<Integer, DesignElement> en : originals.entrySet()) {
                if (!en.getValue().locked()) elements.set(en.getKey(), en.getValue().moved(sx, sy));
            }
            List<lt.duru.braizytojas.model.InnerBoard> n = new ArrayList<>(boardsAtPress);
            for (int k : bs) {
                if (k < n.size()) n.set(k, n.get(k).withPos(n.get(k).pos() + (n.get(k).vertical() ? sx : sy)));
            }
            draftInner = n;
            hint("Perkelta: " + Fmt.mm(sx) + ", " + Fmt.mm(sy) + " mm  ·  elementų " + originals.size() + ", lentų " + bs.size());
            loadProps();
            repaint();
        }

        /**
         * Kelių elementų dydžio keitimas tempiant bendrų ribų rankenėlę: priešingas kampas ar kraštas lieka vietoje,
         * visi neužrakinti elementai ištempiami tuo pačiu santykiu. Kampas su Shift – proporcingai; Alt – be prisitraukimo.
         */
        private void groupResize(Point2D.Double p, boolean keep, boolean alt) {
            double[] a = groupFrom;
            int hx = handle == 0 || handle == 3 || handle == 7 ? 0 : handle == 1 || handle == 2 || handle == 5 ? 2 : -1;
            int hy = handle == 0 || handle == 1 || handle == 4 ? 1 : handle == 2 || handle == 3 || handle == 6 ? 3 : -1;
            // Rankenėlė – kiek už ribų, todėl kraštas tempiamas per pelės poslinkį
            double px = snapLeafX(a[hx < 0 ? 0 : hx] + p.x - pressWorld.x), py = snapLeafY(a[hy < 0 ? 1 : hy] + p.y - pressWorld.y);
            double[] c = objectSnap(new double[] {px, py, px, py}, originals.keySet(), alt);
            if (hx >= 0) px += c[0];
            else guideX = null;
            if (hy >= 0) py += c[1];
            else guideY = null;
            double[] b = a.clone();
            if (hx == 0) b[0] = Math.min(px, a[2] - 5);
            if (hx == 2) b[2] = Math.max(px, a[0] + 5);
            if (hy == 1) b[1] = Math.min(py, a[3] - 5);
            if (hy == 3) b[3] = Math.max(py, a[1] + 5);
            if (keep && hx >= 0 && hy >= 0) {
                double k = Math.max((b[2] - b[0]) / (a[2] - a[0]), (b[3] - b[1]) / (a[3] - a[1]));
                double w = (a[2] - a[0]) * k, h = (a[3] - a[1]) * k;
                if (hx == 0) b[0] = a[2] - w;
                else b[2] = a[0] + w;
                if (hy == 1) b[1] = a[3] - h;
                else b[3] = a[1] + h;
                guideX = guideY = null;
            }
            for (Map.Entry<Integer, DesignElement> en : originals.entrySet()) {
                if (!en.getValue().locked()) elements.set(en.getKey(), scaledInto(en.getValue(), a, b));
            }
            double w = b[2] - b[0], h = b[3] - b[1];
            hint("Pasirinktų ribos: " + Fmt.mm(Math.round(w * 10) / 10.0) + " × " + Fmt.mm(Math.round(h * 10) / 10.0)
                    + " mm (" + Math.round(w / (a[2] - a[0]) * 100) + " % × " + Math.round(h / (a[3] - a[1]) * 100)
                    + " %)  ·  kampas su Shift – proporcingai, Alt – be prisitraukimo");
            loadProps();
            repaint();
        }

        /** Prisitraukimo kreipiamosios (varčios koordinatėmis) arba {@code null}. */
        private Double guideX, guideY;

        /**
         * Prisitraukimas prie kitų objektų: tempiamų ribų {@code fp} (minX, minY, maxX, maxY) kraštai ir vidurys
         * prisitraukia prie kitų elementų kraštų ir vidurio, lentų kraštų bei varčios kraštų ir vidurio, jei arčiau nei
         * 8 ekrano taškai. Grąžina pataisą {dx, dy}; {@code off} (Alt) – be prisitraukimo.
         */
        private double[] objectSnap(double[] fp, java.util.Set<Integer> moving, boolean off) {
            guideX = guideY = null;
            if (off || geo == null) return new double[2];
            List<Double> tx = new ArrayList<>(), ty = new ArrayList<>();
            snapTargets(moving, tx, ty);
            double tol = Math.min(8 / zoom, 15); // 8 ekrano taškai, bet ne daugiau 15 mm (nutolus)
            double[] mx = {fp[0], (fp[0] + fp[2]) / 2, fp[2]}, my = {fp[1], (fp[1] + fp[3]) / 2, fp[3]};
            double bx = tol, by = tol, cx = 0, cy = 0;
            for (double t : tx) {
                for (double v : mx) {
                    if (Math.abs(t - v) < bx) {
                        bx = Math.abs(t - v);
                        cx = t - v;
                        guideX = t;
                    }
                }
            }
            for (double t : ty) {
                for (double v : my) {
                    if (Math.abs(t - v) < by) {
                        by = Math.abs(t - v);
                        cy = t - v;
                        guideY = t;
                    }
                }
            }
            return new double[] {cx, cy};
        }

        /**
         * Keičiant dydį – tempiamas kraštas (ar linijos galas) prisitraukia prie kitų objektų, lentų ir varčios kraštų bei
         * vidurio. Pasukti, apvalūs ir laisvos formos elementai, sukimas ir Alt – be prisitraukimo.
         */
        private DesignElement snapResize(DesignElement e, int h, boolean off) {
            guideX = guideY = null;
            if (off || geo == null || e.angle() != 0 || e.shape() == Shape.POLY || e.shape() == Shape.CIRCLE
                    || h == rotHandle(original)) return e;
            List<Double> tx = new ArrayList<>(), ty = new ArrayList<>();
            snapTargets(java.util.Set.of(selected), tx, ty);
            double tol = Math.min(8 / zoom, 15);
            if (e.shape() == Shape.LINE) {
                double px = h == 0 ? e.x() : e.x() + e.w(), py = h == 0 ? e.y() : e.y() + e.h();
                double nx = nearest(px, tx, tol, true), ny = nearest(py, ty, tol, false);
                return h == 0 ? e.withBox(nx, ny, e.x() + e.w() - nx, e.y() + e.h() - ny) : e.withBox(e.x(), e.y(), nx - e.x(), ny - e.y());
            }
            double[] b = e.bounds();
            double x0 = b[0], y0 = b[1], x1 = b[2], y1 = b[3];
            if (h == 0 || h == 3 || h == 7) x0 = nearest(x0, tx, tol, true);
            if (h == 1 || h == 2 || h == 5) x1 = nearest(x1, tx, tol, true);
            if (h == 0 || h == 1 || h == 4) y0 = nearest(y0, ty, tol, false);
            if (h == 2 || h == 3 || h == 6) y1 = nearest(y1, ty, tol, false);
            if (x1 - x0 < 5 || y1 - y0 < 5) {
                guideX = guideY = null;
                return e;
            }
            return e.withBox(x0, y0, x1 - x0, y1 - y0);
        }

        /** Artimiausia prisitraukimo vieta (arba pati reikšmė); kreipiamoji – {@code guideX} / {@code guideY}. */
        private double nearest(double v, List<Double> targets, double tol, boolean x) {
            double best = tol, out = v;
            for (double t : targets) {
                if (Math.abs(t - v) < best) {
                    best = Math.abs(t - v);
                    out = t;
                }
            }
            if (out != v || best < tol) {
                if (x) guideX = out;
                else guideY = out;
            }
            return out;
        }

        /** Prisitraukimo vietos: kitų elementų, lentų ir varčios kraštai bei vidurys (varčios koordinatėmis). */
        private void snapTargets(java.util.Set<Integer> moving, List<Double> tx, List<Double> ty) {
            double W = geo.leafW(), H = geo.leafFullH();
            tx.addAll(List.of(0.0, W / 2, W));
            ty.addAll(List.of(0.0, H / 2, H));
            for (int i = 0; i < elements.size(); i++) {
                if (moving.contains(i)) continue;
                double[] b = elements.get(i).footprint();
                tx.addAll(List.of(b[0], (b[0] + b[2]) / 2, b[2]));
                ty.addAll(List.of(b[1], (b[1] + b[3]) / 2, b[3]));
            }
            // Lentos: prisitraukiama prie lentos krašto, o lentos su nuožulnumu – ir prie nuožulnumo vidinės linijos
            DoorSpec vs = view();
            Outline in = lt.duru.braizytojas.views.LeafFrame.inner(vs, geo);
            if (in == null) return;
            double bev = vs.get(Param.BOARD_BEVEL);
            List<double[]> bx = new ArrayList<>(), by = new ArrayList<>(); // {lentos kraštas, nuožulnumo linija}
            double[] b = in.bounds();
            double l = b[0] - geo.leafLeft(), r = b[2] - geo.leafLeft(), lo = b[1] - geo.leafBottom(), hi = b[3] - geo.leafBottom();
            boolean st = bev > 0 && vs.boardBevel(lt.duru.braizytojas.model.FrameBoard.STILES), bot = bev > 0 && vs.boardBevel(lt.duru.braizytojas.model.FrameBoard.BOTTOM),
                    top = bev > 0 && vs.boardBevel(lt.duru.braizytojas.model.FrameBoard.TOP);
            bx.add(new double[] {l, st ? l + bev : l});
            bx.add(new double[] {r, st ? r - bev : r});
            by.add(new double[] {lo, bot ? lo + bev : lo});
            by.add(new double[] {hi, top ? hi - bev : hi});
            List<lt.duru.braizytojas.model.InnerBoard> bs = lt.duru.braizytojas.views.LeafFrame.innerBoards(vs, geo);
            List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(vs, geo);
            for (int k = 0; k < bs.size() && k < ie.size(); k++) {
                if (ie.get(k) == null) continue;
                boolean bv = bev > 0 && bs.get(k).bevel();
                double[][] e = ie.get(k);
                if (bs.get(k).vertical()) {
                    // Kairysis kraštas – laukas kairėje, dešinysis – dešinėje
                    double a = e[0][0] - geo.leafLeft(), z = e[1][0] - geo.leafLeft();
                    bx.add(new double[] {a, bv ? a - bev : a});
                    bx.add(new double[] {z, bv ? z + bev : z});
                } else {
                    double a = e[0][1] - geo.leafBottom(), z = e[1][1] - geo.leafBottom();
                    by.add(new double[] {a, bv ? a - bev : a});
                    by.add(new double[] {z, bv ? z + bev : z});
                }
            }
            for (double[] p : bx) {
                tx.add(p[0]);
                if (p[1] != p[0]) tx.add(p[1]);
            }
            for (double[] p : by) {
                ty.add(p[0]);
                if (p[1] != p[0]) ty.add(p[1]);
            }
        }

        /** Prisitraukimo kreipiamosios – rausvos punktyrinės linijos per varčią. */
        private void snapGuides(Graphics2D g) {
            if (guideX == null && guideY == null || original == null && originals.isEmpty()) return;
            g.setColor(new Color(0xE9, 0x1E, 0x63));
            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
            if (guideX != null) {
                g.draw(new Line2D.Double(leafScreen(guideX, -60), leafScreen(guideX, geo.leafFullH() + 60)));
            }
            if (guideY != null) {
                g.draw(new Line2D.Double(leafScreen(-60, guideY), leafScreen(geo.leafW() + 60, guideY)));
            }
        }

        private void designRelease() {
            guideX = guideY = null;
            if (creating) {
                creating = false;
                double w = cx1 - cx0, h = cy1 - cy0;
                boolean line = tool.shape == Shape.LINE;
                if ((line && Math.hypot(w, h) >= 20) || (!line && Math.abs(w) >= 20 && Math.abs(h) >= 20)) {
                    elements.add(tool.create(cx0, cy0, w, h));
                    selected = elements.size() - 1;
                    multi.clear();
                    setTool(Tool.SELECT);
                    commitDesign();
                } else {
                    repaint();
                }
                return;
            }
            if (bandFrom != null) finishBand();
            if (boardsAtPress != null) {
                List<lt.duru.braizytojas.model.InnerBoard> moved = draftInner;
                boolean changed = moved != null && !moved.equals(boardsAtPress)
                        || originals.entrySet().stream().anyMatch(en -> !en.getValue().equals(elements.get(en.getKey())));
                draftInner = null;
                boardsAtPress = null;
                originals.clear();
                original = null;
                if (changed) {
                    if (moved != null) spec.setInnerBoards(moved);
                    spec.setDesign(elements);
                    refitCells(fcAtPress);
                    pushed(stateAtPress);
                } else if (pressBoard >= 0) {
                    // Spustelėta ant lentos nepajudinus – lieka tik ji
                    selected = -1;
                    multi.clear();
                    selBoards.clear();
                    selBoards.add(pressBoard);
                    loadProps();
                    showCard();
                    repaint();
                } else {
                    selectOne(selected);
                    loadProps();
                    showCard();
                    repaint();
                }
                return;
            }
            if (!originals.isEmpty()) {
                boolean changed = originals.entrySet().stream().anyMatch(en -> !en.getValue().equals(elements.get(en.getKey())));
                boolean resize = groupFrom != null;
                originals.clear();
                original = null;
                groupFrom = null;
                if (changed) commitDesign();
                else if (resize) repaint();
                else {
                    // Spustelėta nepajudinus – lieka tik šis elementas (su grupe)
                    selectOne(selected);
                    loadProps();
                    repaint();
                }
            }
            if (original != null && selected >= 0 && !original.equals(elements.get(selected))) commitDesign();
            original = null;
            pressWorld = null;
            handle = -1;
        }

        /**
         * Elementas, tempiant rankenėlę {@code h} į tašką {@code p} (varčios mm). Pasukto elemento matmenys keičiami jo
         * paties ašyse, o priešingas kampas ar kraštinė lieka vietoje.
         */
        private DesignElement resized(DesignElement e, int h, Point2D.Double p, boolean shift) {
            double[] c0 = e.center();
            if (h == rotHandle(e)) {
                double a = Math.toDegrees(Math.atan2(p.y - c0[1], p.x - c0[0])) - 90;
                double step = shift ? 15 : 1;
                a = Math.round(a / step) * step;
                for (double s = -360; s <= 360; s += 45) {
                    if (Math.abs(a - s) < 3) a = s; // prisitraukia prie 0°, 45°, 90°…
                }
                return e.withAttrs(e.attrs().withAngle(a));
            }
            if (e.angle() == 0) return resizedLocal(e, h, snapLeafX(p.x), snapLeafY(p.y));
            Point2D.Double q = new Point2D.Double();
            try {
                e.rotation().inverseTransform(p, q);
            } catch (java.awt.geom.NoninvertibleTransformException ex) {
                return e;
            }
            DesignElement r = resizedLocal(e, h, Math.round(q.x), Math.round(q.y));
            // Pasukama apie naują centrą – perstumiama, kad nekeičiami taškai liktų vietoje: d = (I − R)(c0 − c1)
            double[] c1 = r.center();
            double dx = c0[0] - c1[0], dy = c0[1] - c1[1];
            double rad = Math.toRadians(e.angle()), cos = Math.cos(rad), sin = Math.sin(rad);
            return r.moved(dx - (cos * dx - sin * dy), dy - (sin * dx + cos * dy));
        }

        /** Rankenėlės tempimas elemento ašyse (be pasukimo); px, py – jau pritraukti. */
        private DesignElement resizedLocal(DesignElement e, int h, double px, double py) {
            if (e.shape() == Shape.POLY) return e.withPolyPoint(h, px, py);
            if (h >= 4) {
                // Kraštinės vidurys – keičiamas tik plotis arba aukštis
                double[] b = e.bounds();
                double cx = (b[0] + b[2]) / 2, cy = (b[1] + b[3]) / 2;
                boolean horiz = h == 5 || h == 7;
                double fixed = switch (h) {
                    case 4 -> b[3];
                    case 5 -> b[0];
                    case 6 -> b[1];
                    default -> b[2];
                };
                double d = (horiz ? px : py) - fixed;
                if (e.shape() == Shape.CIRCLE) {
                    double sz = Math.max(1, Math.abs(d)), sg = d < 0 ? -1 : 1;
                    return horiz ? e.withBox(fixed, cy - sz / 2, sg * sz, sz) : e.withBox(cx - sz / 2, fixed, sz, sg * sz);
                }
                return horiz ? e.withBox(fixed, b[1], d, b[3] - b[1]) : e.withBox(b[0], fixed, b[2] - b[0], d);
            }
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

        /** Sukimo rankenėlės atstumas virš elemento, px. */
        private static final double ROT_OFFSET = 44;

        /**
         * Pasirinkto elemento rankenėlės ekrane (su pasukimu). Linija – du galai; laisva forma – jos taškai ir sukimas;
         * kitos formos – 4 kampai (0 – apačia kairėje, prieš laikrodžio rodyklę), 4 kraštinių vidurio taškai (4 – apačia,
         * 5 – dešinė, 6 – viršus, 7 – kairė) ir sukimas (8).
         */
        private Point2D.Double[] handles(DesignElement e) {
            List<double[]> pts = new ArrayList<>();
            if (!e.locked()) {
                double[] b = e.bounds();
                double mx = (b[0] + b[2]) / 2, my = (b[1] + b[3]) / 2;
                if (e.shape() == Shape.LINE) {
                    pts.add(new double[] {e.x(), e.y()});
                    pts.add(new double[] {e.x() + e.w(), e.y() + e.h()});
                } else {
                    if (e.shape() == Shape.POLY) {
                        pts.addAll(e.polyPoints()); // laisvos formos kiekvienas taškas tempiamas atskirai
                    } else {
                        pts.add(new double[] {b[0], b[1]});
                        pts.add(new double[] {b[2], b[1]});
                        pts.add(new double[] {b[2], b[3]});
                        pts.add(new double[] {b[0], b[3]});
                        pts.add(new double[] {mx, b[1]});
                        pts.add(new double[] {b[2], my});
                        pts.add(new double[] {mx, b[3]});
                        pts.add(new double[] {b[0], my});
                    }
                    pts.add(new double[] {mx, b[3] + ROT_OFFSET / zoom});
                }
            }
            return pts.stream().map(q -> rotScreen(e, q[0], q[1])).toArray(Point2D.Double[]::new);
        }

        /**
         * Kelių pasirinktų elementų bendrų ribų rankenėlės ekrane (kaip vieno elemento: 0–3 kampai nuo apatinio kairiojo,
         * 4–7 kraštinių viduriai: apačia, dešinė, viršus, kairė). Visi užrakinti – rankenėlių nėra.
         */
        private Point2D.Double[] groupHandles() {
            List<Integer> sel = selection();
            if (sel.stream().allMatch(k -> elements.get(k).locked())) return new Point2D.Double[0];
            double[] u = selectionBounds(sel);
            Point2D.Double a = leafScreen(u[0], u[1]), c = leafScreen(u[2], u[3]);
            double x0 = a.x - 4, x1 = c.x + 4, y0 = a.y + 4, y1 = c.y - 4, mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
            return new Point2D.Double[] {new Point2D.Double(x0, y0), new Point2D.Double(x1, y0), new Point2D.Double(x1, y1),
                new Point2D.Double(x0, y1), new Point2D.Double(mx, y0), new Point2D.Double(x1, my), new Point2D.Double(mx, y1),
                new Point2D.Double(x0, my)};
        }

        /** Elemento taškas (varčios mm, be pasukimo) ekrane su elemento pasukimu. */
        private Point2D.Double rotScreen(DesignElement e, double x, double y) {
            Point2D.Double w = new Point2D.Double();
            e.rotation().transform(new Point2D.Double(x, y), w);
            return leafScreen(w.x, w.y);
        }

        /** Sukimo rankenėlės indeksas (-1 – nėra). */
        private int rotHandle(DesignElement e) {
            if (e.locked() || e.shape() == Shape.LINE) return -1;
            return e.shape() == Shape.POLY ? e.polyPoints().size() : 8;
        }

        /** Žymeklis virš pasirinkto elemento rankenėlės. */
        private int handleCursor(int i) {
            if (i >= 100) {
                return switch (i - 100) {
                    case 0, 2 -> Cursor.NE_RESIZE_CURSOR;
                    case 1, 3 -> Cursor.NW_RESIZE_CURSOR;
                    case 4, 6 -> Cursor.N_RESIZE_CURSOR;
                    default -> Cursor.E_RESIZE_CURSOR;
                };
            }
            if (selected < 0 || selected >= elements.size()) return Cursor.DEFAULT_CURSOR;
            DesignElement e = elements.get(selected);
            boolean group = selection().size() > 1;
            if (!group && i == rotHandle(e)) return Cursor.HAND_CURSOR;
            if (!group && e.shape() == Shape.LINE || e.shape() == Shape.POLY || e.angle() != 0) return Cursor.MOVE_CURSOR;
            return switch (i) {
                case 0, 2 -> Cursor.NE_RESIZE_CURSOR;
                case 1, 3 -> Cursor.NW_RESIZE_CURSOR;
                case 4, 6 -> Cursor.N_RESIZE_CURSOR;
                default -> Cursor.E_RESIZE_CURSOR;
            };
        }

        private int handleAt(int x, int y) {
            Point2D.Double[] hs = selection().size() > 1 ? groupHandles() : handles(elements.get(selected));
            for (int i = 0; i < hs.length; i++) {
                if (Math.abs(hs[i].x - x) <= HANDLE + 2 && Math.abs(hs[i].y - y) <= HANDLE + 2) return i;
            }
            return -1;
        }

        private int hit(Point2D.Double p) {
            double tol = 6 / zoom;
            for (int i = elements.size() - 1; i >= 0; i--) {
                DesignElement e = elements.get(i);
                if (e.kind() == Kind.GROOVE || e.kind() == Kind.PROFILE) {
                    if (e.region().intersects(p.x - tol, p.y - tol, 2 * tol, 2 * tol)) return i;
                } else if (e.region().contains(p.x, p.y)) {
                    return i;
                }
            }
            return -1;
        }

        private void nudge(double dx, double dy) {
            if (!boardSelection().isEmpty()) {
                moveSelection(dx, dy);
                return;
            }
            boolean any = false;
            for (int k : selection()) {
                if (elements.get(k).locked()) continue;
                elements.set(k, elements.get(k).moved(dx, dy));
                any = true;
            }
            if (any) commitDesign();
            else hint("Elementas užrakintas – atrakinkite dešinėje („Užrakinta“) arba Ctrl+L.");
        }

        private void keys(KeyEvent e) {
            int code = e.getKeyCode();
            if (code == KeyEvent.VK_F) {
                fit();
                return;
            }
            if (tool == Tool.POLY && (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_BACK_SPACE)) {
                if (code == KeyEvent.VK_ENTER) finishPoly();
                else if (!polyDraft.isEmpty()) polyDraft.remove(polyDraft.size() - 1);
                repaint();
                return;
            }
            if (code == KeyEvent.VK_ESCAPE && (bgCalib > 0 || bgEdit)) {
                bgCalib = 0;
                bgP1 = null;
                bgEdit = false;
                hint("Fono kalibravimas ar tempimas baigtas.");
                updateHover((int) hoverPX, (int) hoverPY);
                repaint();
                return;
            }
            if (code == KeyEvent.VK_ESCAPE) {
                creating = false;
                polyDraft.clear();
                setTool(Tool.SELECT);
                deselect();
                repaint();
                return;
            }
            double st = (snap.isSelected() ? stepMm() : 1) * (e.isShiftDown() ? 10 : 1);
            double dx = code == KeyEvent.VK_LEFT ? -st : code == KeyEvent.VK_RIGHT ? st : 0;
            double dy = code == KeyEvent.VK_DOWN ? -st : code == KeyEvent.VK_UP ? st : 0;
            boolean del = code == KeyEvent.VK_DELETE || code == KeyEvent.VK_BACK_SPACE;
            BarRef bar = currentBar(barGlass());
            if (bar != null && (del || dx != 0 || dy != 0)) {
                if (del) {
                    removeBar(bar);
                } else if (bar.vertical() ? dx != 0 : dy != 0) {
                    BarGlass b = barGlass();
                    double now = b.bars().starts(bar.vertical(), b.len(bar.vertical()))[bar.index()];
                    placeBar(bar, now + (bar.vertical() ? dx : dy));
                }
                return;
            }
            if (selWindow >= 0 && del) {
                if (winVert >= 0 && selWindow < spec.windows().size() && spec.windows().get(selWindow).free()) {
                    canvas.removeWindowVertex(selWindow, winVert);
                } else {
                    deleteSelected();
                }
                return;
            }
            if (selected >= 0 || !boardSelection().isEmpty()) {
                if (del) deleteSelected();
                else if (dx != 0 || dy != 0) nudge(dx, dy);
            } else if (vertexSelection().size() > 1) {
                if (del) removeVertices(vertexSelection());
                else if (dx != 0 || dy != 0) commitMoved(movedVertices(contour(), vertexSelection(), dx, dy));
            } else if (selVertex >= 0) {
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
            labels.clear();
            AffineTransform at = at();
            Outline opening = geo.openingOutline();

            // Siena aplink angą ir grindys
            double[] ob = opening.bounds();
            double margin = 400;
            double[] wbx = withWindows(ob, 0);
            Area wall = new Area(new Rectangle2D.Double(wbx[0] - margin, 0, wbx[2] - wbx[0] + 2 * margin, wbx[3] + margin));
            wall.subtract(new Area(opening.path()));
            for (lt.duru.braizytojas.model.WindowUnit u : vs.windows()) wall.subtract(new Area(u.outline().path()));
            g.setColor(WALL);
            g.fill(at.createTransformedShape(wall));
            Point2D.Double f0 = screen(wbx[0] - margin - 600, 0);
            g.setColor(FLOOR);
            g.fill(new Rectangle2D.Double(f0.x, f0.y, (wbx[2] - wbx[0] + 2 * margin + 1200) * zoom, 80 * zoom));
            g.setColor(Color.DARK_GRAY);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new Line2D.Double(f0.x, f0.y, f0.x + (wbx[2] - wbx[0] + 2 * margin + 1200) * zoom, f0.y));

            // Tinklelis
            if (snap.isSelected()) grid(g, null);

            // Stakta
            Area frame = new Area(geo.frameOutline().path());
            frame.subtract(new Area(geo.frameOffset(geo.profile()).path()));
            if (spec.threshold().wood()) {
                // Medinis slenkstis tarp staktos šonų
                frame.add(new Area(new Rectangle2D.Double(geo.profile(), 0, geo.frameW() - 2 * geo.profile(),
                        spec.get(Param.THRESHOLD_H))));
            }
            g.setColor(FRAME);
            g.fill(at.createTransformedShape(frame));
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1f));
            g.draw(at.createTransformedShape(frame));
            // Apvadai (priekinėje pusėje) – permatomi
            if (spec.architraves() != Architraves.NONE) {
                double rv = DoorGeometry.leafSideReveal(spec), aw = spec.get(Param.ARCH_W), p = geo.profile();
                Area arch = new Area(geo.frameOffset(p - rv - aw).path());
                arch.subtract(new Area(geo.frameOffset(p - rv).path()));
                if (lt.duru.braizytojas.model.Trim.active(vs)) {
                    // Durys su langais: apvadai visam gaminiui
                    arch = new Area();
                    for (lt.duru.braizytojas.model.Trim.Piece pc : lt.duru.braizytojas.model.Trim.pieces(vs)) {
                        arch.add(new Area(pc.shape().path()));
                    }
                }
                g.setColor(new Color(0x8B, 0x5A, 0x2B, 45));
                g.fill(at.createTransformedShape(arch));
                g.setColor(new Color(0x6D4C41));
                g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(at.createTransformedShape(arch));
            }
            windows(g, vs);
            if (vs.doubleDoor()) otherLeaf(g, vs);
            // Varčia (dvivėrėse – matoma dalis)
            java.awt.Shape leaf = at.createTransformedShape(geo.visibleOutline().path());
            g.setColor(LEAF);
            g.fill(leaf);
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1.6f));
            g.draw(leaf);

            frameBoards(g);
            elements(g, true);
            hardware(g); // virš elementų, kad vyrių aukščių užrašų neuždengtų stiklai ar filingai
            background(g);
            markIssues(g, Validator.validate(vs));
            designOverlay(g);
            snapGuides(g);
            partOverlay(g);
            contourOverlay(g);
            windowHandles(g);
            barOverlay(g);
            hoverOverlay(g);
            labelHover(g);

            rulers(g);
            g.dispose();
        }

        /**
         * Dvivėrės durys: kita (neredaguojama) varčia – su savo karkasu, elementais ir furnitūra, pridengta šviesiai;
         * spustelėjus ją pradedama redaguoti.
         */
        private void otherLeaf(Graphics2D g, DoorSpec vs) {
            DoorSpec os = vs.otherLeaf();
            DoorGeometry og = DoorGeometry.of(os);
            AffineTransform at = at();
            java.awt.Shape vis = og.visibleOutline().path();
            g.setColor(LEAF);
            g.fill(at.createTransformedShape(vis));
            if (lt.duru.braizytojas.views.LeafFrame.framed(os)) {
                for (DoorGeometry.Rect r : og.panels()) {
                    g.setColor(PANEL_FILL);
                    g.fill(at.createTransformedShape(new Rectangle2D.Double(r.x(), r.y(), r.w(), r.h())));
                }
                if (og.glass() != null) {
                    DoorGeometry.Rect r = og.glass();
                    g.setColor(GLASS_FILL);
                    g.fill(at.createTransformedShape(new Rectangle2D.Double(r.x(), r.y(), r.w(), r.h())));
                }
            }
            AffineTransform la = new AffineTransform(at);
            la.translate(og.leafLeft(), og.leafBottom());
            g.setStroke(new BasicStroke(1f));
            for (DesignElement e : os.design()) {
                java.awt.Shape sh = la.createTransformedShape(e.region());
                g.setColor(switch (e.kind()) {
                    case GLASS -> GLASS_FILL;
                    case PANEL -> PANEL_FILL;
                    case HANDLE -> HANDLE_FILL;
                    case STRIP -> STRIP_FILL;
                    case PROFILE -> PROFILE_FILL;
                    case INSERT -> INSERT_FILL;
                    case GROOVE -> new Color(0, 0, 0, 0);
                });
                g.fill(sh);
                g.setColor(e.kind() == DesignElement.Kind.GROOVE ? GROOVE : WOOD_EDGE);
                g.draw(sh);
                bars(g, la, e.barAreas());
            }
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1.1f));
            Outline in = lt.duru.braizytojas.views.LeafFrame.inner(os, og);
            if (in != null) {
                Path2D.Double path = new Path2D.Double();
                boolean first = true;
                for (double[] q : in.flatten(2)) {
                    Point2D.Double sp = screen(q[0], q[1]);
                    if (first) path.moveTo(sp.x, sp.y);
                    else path.lineTo(sp.x, sp.y);
                    first = false;
                }
                path.closePath();
                g.draw(path);
            }
            List<double[]> lines = new ArrayList<>(lt.duru.braizytojas.views.LeafFrame.boards(os, og));
            lines.addAll(lt.duru.braizytojas.views.LeafFrame.bevel(os, og));
            for (double[] l : lines) g.draw(new Line2D.Double(screen(l[0], l[1]), screen(l[2], l[3])));
            leafHardware(g, os, og);
            // Šviesi uždanga – ši varčia dabar neredaguojama
            java.awt.Shape sh = at.createTransformedShape(vis);
            g.setColor(new Color(255, 255, 255, 110));
            g.fill(sh);
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1.6f));
            g.draw(sh);
            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            Point2D.Double c = screen(og.visLeft() + og.visibleW() / 2, og.leafBottom() + og.leafH() * 0.62);
            FontMetrics fm = g.getFontMetrics();
            List<String> parts = List.of(og.passive() ? "Pasyvioji" : "Aktyvioji", "(spustelėkite)");
            int y = (int) c.y;
            for (String part : parts) {
                int w = fm.stringWidth(part);
                g.setColor(new Color(255, 255, 255, 220));
                g.fillRect((int) c.x - w / 2 - 3, y - fm.getAscent(), w + 6, fm.getHeight());
                g.setColor(new Color(0x37474F));
                g.drawString(part, (float) (c.x - w / 2.0), y);
                y += fm.getHeight();
            }
        }

        /** Varčios furnitūra be užrašų: vyriai, rankena (pasyviojoje – netikra) ir špingaletai. */
        private void leafHardware(Graphics2D g, DoorSpec ls, DoorGeometry lg) {
            g.setColor(new Color(0x546E7A));
            double hx = lg.hingeEdgeX(), hw = 14;
            for (double c : lg.hingeCenters()) {
                Point2D.Double p = screen(lg.hingeLeft() ? hx : hx - hw, c + lg.hingeLen() / 2);
                g.fill(new Rectangle2D.Double(p.x, p.y, hw * zoom, lg.hingeLen() * zoom));
            }
            if (lg.passive()) bolts(g, lg);
            if (!lg.passive() || ls.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY) {
                g.setColor(new Color(0x546E7A));
                Point2D.Double h = screen(lg.handleX(), lg.handleY());
                double r = 28 * zoom;
                g.fill(new Ellipse2D.Double(h.x - r, h.y - r, 2 * r, 2 * r));
                double dir = lg.hingeLeft() ? -1 : 1;
                g.setStroke(new BasicStroke((float) Math.max(2, 20 * zoom), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(h.x, h.y, h.x + dir * 130 * zoom, h.y));
            }
        }

        /** Pasyviosios varčios įleidžiami špingaletai (viršuje ir apačioje susitikimo krašte). */
        private void bolts(Graphics2D g, DoorGeometry lg) {
            double edge = lg.handleEdgeX(), bw = 20, bl = 200;
            double x = lg.hingeLeft() ? edge - bw : edge;
            g.setColor(new Color(0x78909C));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {4, 3}, 0));
            for (double y : new double[] {lg.meetTop() - bl, lg.leafBottom()}) {
                Point2D.Double p = screen(x, y + bl);
                g.draw(new Rectangle2D.Double(p.x, p.y, bw * zoom, bl * zoom));
            }
        }

        /** Skaičius po pele apvedamas – parodoma, kad jį galima paspausti ir pakeisti. */
        private void labelHover(Graphics2D g) {
            if (editor != null || panning || dragStart != null || original != null || dragHinge >= 0) return;
            ValueLabel l = labelAt(hoverPX, hoverPY);
            if (l == null) return;
            Rectangle2D b = l.box();
            g.setColor(EDIT);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(b.getX() - 2, b.getY() - 2, b.getWidth() + 4, b.getHeight() + 4, 6, 6));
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
            double mg = -doorCenter(); // pasaulio x → x nuo durų vidurio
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
                Rectangle2D hbox = new Rectangle2D.Double(tx - 2, q.y - 12, fm.stringWidth(t) + 4, 14);
                g.fill(hbox);
                final int hi = i;
                valueLabel(hbox, Math.round(c - geo.hingeLen() / 2 - geo.leafBottom()), "Vyrio " + (i + 1)
                        + " apačia nuo varčios apačios", true, v -> setHinge(hi, v));
                g.setColor(i == dragHinge ? SELECT : new Color(0x37474F));
                g.drawString(t, (float) tx, (float) q.y - 1);
            }
            if (geo.passive()) {
                bolts(g, geo);
                if (spec.passiveHandle() != lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY) return;
            }
            g.setColor(new Color(0x546E7A));
            Point2D.Double h = screen(geo.handleX(), geo.handleY());
            double r = 28 * zoom;
            g.fill(new Ellipse2D.Double(h.x - r, h.y - r, 2 * r, 2 * r));
            double dir = geo.hingeLeft() ? -1 : 1;
            g.setStroke(new BasicStroke((float) Math.max(2, 20 * zoom), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(h.x, h.y, h.x + dir * 130 * zoom, h.y));
        }

        /** Rėminės varčios karkaso lentos, filingai (su profiliu) ir stiklas – kaip brėžinyje. */
        private void frameBoards(Graphics2D g) {
            if (!lt.duru.braizytojas.views.LeafFrame.framed(spec)) return;
            for (DoorGeometry.Rect r : geo.panels()) {
                Point2D.Double a = screen(r.x(), r.top());
                g.setColor(PANEL_FILL);
                g.fill(new Rectangle2D.Double(a.x, a.y, r.w() * zoom, r.h() * zoom));
            }
            if (geo.glass() != null) {
                DoorGeometry.Rect r = geo.glass();
                Point2D.Double a = screen(r.x(), r.top());
                g.setColor(GLASS_FILL);
                g.fill(new Rectangle2D.Double(a.x, a.y, r.w() * zoom, r.h() * zoom));
            }
            g.setColor(WOOD_EDGE);
            g.setStroke(new BasicStroke(1.1f));
            Outline in = lt.duru.braizytojas.views.LeafFrame.inner(spec, geo);
            if (in != null) {
                Path2D.Double path = new Path2D.Double();
                boolean first = true;
                for (double[] q : in.flatten(2)) {
                    Point2D.Double sp = screen(q[0], q[1]);
                    if (first) path.moveTo(sp.x, sp.y);
                    else path.lineTo(sp.x, sp.y);
                    first = false;
                }
                path.closePath();
                g.draw(path);
            }
            DoorSpec vs = view();
            List<double[]> lines = new ArrayList<>(lt.duru.braizytojas.views.LeafFrame.boards(vs, geo));
            lines.addAll(lt.duru.braizytojas.views.LeafFrame.bevel(vs, geo));
            for (double[] l : lines) g.draw(new Line2D.Double(screen(l[0], l[1]), screen(l[2], l[3])));
            boardLabels(g);
        }

        /** Lentų pločiai ir vidurinio skersinio aukštis – paspaudžiami skaičiai. */
        private void boardLabels(Graphics2D g) {
            DoorSpec vs = view();
            double[][] e = lt.duru.braizytojas.views.LeafFrame.edges(vs, geo);
            if (e[3] == null) return;
            g.setFont(getFont().deriveFont(Font.BOLD, 11f));
            double xl = e[3][0], xr = e[3][2], cx = (xl + xr) / 2;
            double top = geo.leafApex(), bottom = geo.leafBottom();
            if (e[1] != null) {
                // Statramsčio plotis – dešiniajame statramstyje lauko viršutinėje dalyje
                double sy = Math.min(e[1][3], e[3][1] + (e[2][1] - e[3][1]) * 0.75);
                boardLabel(g, Fmt.mm(vs.get(Param.STILE_W)), (e[1][0] + geo.leafRight()) / 2, sy, "Statramsčių plotis",
                        vs.get(Param.STILE_W), v -> setBoard(Param.STILE_W, v));
            }
            boardLabel(g, Fmt.mm(vs.get(Param.TOP_RAIL)), (e[2][0] + e[2][2]) / 2, (top + e[2][1]) / 2, "Viršutinio skersinio plotis",
                    vs.get(Param.TOP_RAIL), v -> setBoard(Param.TOP_RAIL, v));
            boardLabel(g, Fmt.mm(vs.get(Param.BOTTOM_RAIL)), cx, (bottom + e[3][1]) / 2, "Apatinio skersinio plotis",
                    vs.get(Param.BOTTOM_RAIL), v -> setBoard(Param.BOTTOM_RAIL, v));
            List<lt.duru.braizytojas.model.InnerBoard> bs = lt.duru.braizytojas.views.LeafFrame.innerBoards(vs, geo);
            List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(vs, geo);
            for (int k = 0; k < bs.size(); k++) {
                if (ie.get(k) == null) continue;
                int kk = k;
                lt.duru.braizytojas.model.InnerBoard b = bs.get(k);
                double[][] l = ie.get(k);
                if (b.vertical()) {
                    double mx = (l[0][0] + l[1][0]) / 2, lo = Math.max(l[0][1], l[1][1]), hi = Math.min(l[0][3], l[1][3]);
                    boardLabel(g, Fmt.mm(b.width()), mx, lo + (hi - lo) * 0.3, "Vertikalios lentos plotis", b.width(),
                            v -> setInnerWidth(kk, v));
                    boardLabel(g, "↔ " + Fmt.mm(Math.round(b.pos())), mx, lo + (hi - lo) * 0.62,
                            "Vertikalios lentos vidurys nuo varčios kairės", Math.round(b.pos()), v -> setInner(kk, b.withPos(v)));
                } else {
                    double my = (l[0][1] + l[1][1]) / 2, x0 = Math.max(l[0][0], l[1][0]), x1 = Math.min(l[0][2], l[1][2]);
                    boolean mid = !vs.freeDesign(); // rėminės ar įstiklintos varčios vidurinis skersinis
                    boardLabel(g, Fmt.mm(b.width()), x0 + (x1 - x0) * 0.3, my, mid ? "Vidurinio skersinio plotis"
                            : "Horizontalios lentos plotis", b.width(), v -> setInnerWidth(kk, v));
                    boardLabel(g, "↕ " + Fmt.mm(Math.round(b.pos())), x0 + (x1 - x0) * 0.72, my,
                            mid ? "Vidurinio skersinio centras nuo grindų" : "Horizontalios lentos vidurys nuo grindų",
                            Math.round(b.pos()), v -> setInner(kk, b.withPos(Math.max(1, v))));
                }
            }
        }

        /** Lentos skaičius (centras – pasaulio koordinatės), paspaudžiamas. */
        private void boardLabel(Graphics2D g, String t, double wx, double wy, String title, double value,
                                java.util.function.DoubleConsumer apply) {
            Point2D.Double p = screen(wx, wy);
            FontMetrics fm = g.getFontMetrics();
            double tx = p.x - fm.stringWidth(t) / 2.0, ty = p.y + 4;
            Rectangle2D box = new Rectangle2D.Double(tx - 2, ty - 11, fm.stringWidth(t) + 4, 14);
            g.setColor(new Color(255, 255, 255, 215));
            g.fill(box);
            g.setColor(new Color(0x6D4C41));
            g.drawString(t, (float) tx, (float) ty);
            valueLabel(box, value, title, false, apply);
        }

        private void elements(Graphics2D g, boolean editable) {
            AffineTransform la = leafAt();
            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            for (int i = 0; i < elements.size(); i++) {
                DesignElement e = elements.get(i);
                java.awt.Shape sh = la.createTransformedShape(e.region());
                DesignElement.Attrs a = e.attrs();
                Color own = a.color() >= 0 ? new Color(a.color()) : null;
                float sw = a.stroke() > 0 ? (float) Math.max(1, a.stroke() * zoom) : 1.2f;
                if (e.kind() == Kind.GROOVE) {
                    g.setColor(own != null ? own : editable ? GROOVE : new Color(0xA0, 0x28, 0x7A, 120));
                    g.fill(sh);
                } else {
                    g.setColor(own != null ? own : switch (e.kind()) {
                        case GLASS -> GLASS_FILL;
                        case STRIP -> STRIP_FILL;
                        case PROFILE -> PROFILE_FILL;
                        case INSERT -> INSERT_FILL;
                        case HANDLE -> HANDLE_FILL;
                        default -> PANEL_FILL;
                    });
                    g.fill(sh);
                    if (e.kind() == Kind.GLASS && a.beads()) {
                        // Stiklajuostė – medinė juosta aplink stiklą
                        java.awt.geom.Area in = e.insetRegion(a.beadW());
                        java.awt.geom.Area ring = new java.awt.geom.Area(e.region());
                        if (in != null) ring.subtract(in);
                        g.setColor(STRIP_FILL);
                        g.fill(la.createTransformedShape(ring));
                        if (in != null) {
                            g.setColor(WOOD_EDGE);
                            g.setStroke(new BasicStroke(1f));
                            g.draw(la.createTransformedShape(in));
                        }
                    }
                    bars(g, la, e.barAreas());
                    g.setColor(WOOD_EDGE);
                    g.setStroke(new BasicStroke(sw));
                    g.draw(sh);
                }
                if (editable) {
                    double[] c0 = e.center();
                    Point2D.Double c = leafScreen(c0[0], c0[1]);
                    String t = (i + 1) + (a.name().isEmpty() ? "" : " " + a.name()) + (a.locked() ? " (užr.)" : "");
                    java.awt.FontMetrics fm = g.getFontMetrics();
                    g.setColor(Color.BLACK);
                    g.drawString(t, (float) (c.x - fm.stringWidth(t) / 2.0), (float) c.y + 4);
                }
            }
        }

        /** Objektas po pele paryškinamas, kad būtų aišku, kas bus tempiama. */
        private void hoverOverlay(Graphics2D g) {
            if (hover.kind() == HitKind.NONE || panning || dragStart != null || original != null || dragHinge >= 0
                    || dragBoard >= 0) return;
            if (hover.kind() == HitKind.BOARD) {
                double[][] e = lt.duru.braizytojas.views.LeafFrame.edges(view(), geo);
                g.setColor(new Color(0xFF, 0x8F, 0x00, 170));
                g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int i = hover.index();
                if (i < 4 && e[i] != null) {
                    g.draw(new Line2D.Double(screen(e[i][0], e[i][1]), screen(e[i][2], e[i][3])));
                } else if (i >= 10) {
                    List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(view(), geo);
                    int k = (i - 10) / 3, j = (i - 10) % 3;
                    if (k < ie.size() && ie.get(k) != null) {
                        double[][] l = ie.get(k);
                        if (j < 2) {
                            g.draw(new Line2D.Double(screen(l[j][0], l[j][1]), screen(l[j][2], l[j][3])));
                        } else {
                            Path2D.Double r = new Path2D.Double();
                            r.moveTo(screen(l[0][0], l[0][1]).x, screen(l[0][0], l[0][1]).y);
                            r.lineTo(screen(l[0][2], l[0][3]).x, screen(l[0][2], l[0][3]).y);
                            r.lineTo(screen(l[1][2], l[1][3]).x, screen(l[1][2], l[1][3]).y);
                            r.lineTo(screen(l[1][0], l[1][1]).x, screen(l[1][0], l[1][1]).y);
                            r.closePath();
                            g.draw(r);
                        }
                    }
                }
                return;
            }
            Outline o = contour();
            Color c = new Color(0xFF, 0x8F, 0x00);
            g.setColor(c);
            switch (hover.kind()) {
                case VERTEX -> {
                    if (hover.index() >= o.size()) return;
                    Point2D.Double p = openScreen(o.vertex(hover.index()).x(), o.vertex(hover.index()).y());
                    g.setStroke(new BasicStroke(2.5f));
                    g.draw(new Ellipse2D.Double(p.x - 11, p.y - 11, 22, 22));
                }
                case EDGE, MID -> {
                    if (hover.index() >= o.size()) return;
                    Path2D.Double p = new Path2D.Double();
                    for (int i = 0; i <= 40; i++) {
                        double[] q = o.seg(hover.index()).point(i / 40.0);
                        Point2D.Double sp = openScreen(q[0], q[1]);
                        if (i == 0) p.moveTo(sp.x, sp.y);
                        else p.lineTo(sp.x, sp.y);
                    }
                    g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(0xFF, 0x8F, 0x00, 150));
                    g.draw(p);
                }
                case ELEMENT -> {
                    if (hover.index() >= elements.size()) return;
                    g.setStroke(new BasicStroke(2.5f));
                    g.draw(leafAt().createTransformedShape(elements.get(hover.index()).region()));
                }
                case HINGE -> {
                    List<Double> hc = geo.hingeCenters();
                    if (hover.index() >= hc.size()) return;
                    double hx = geo.hingeEdgeX(), hw = 14;
                    Point2D.Double p = screen(geo.hingeLeft() ? hx : hx - hw, hc.get(hover.index()) + geo.hingeLen() / 2);
                    g.setStroke(new BasicStroke(2.5f));
                    g.draw(new Rectangle2D.Double(p.x - 3, p.y - 3, hw * zoom + 6, geo.hingeLen() * zoom + 6));
                }
                default -> {
                }
            }
        }

        /** Pasirinkto elemento atstumai iki varčios kairės, dešinės ir apačios (mm). */
        private void elementGaps(Graphics2D g, DesignElement e) {
            double[] b = e.footprint();
            double my = (b[1] + b[3]) / 2, mx = (b[0] + b[2]) / 2;
            g.setFont(getFont().deriveFont(Font.BOLD, 11f));
            // Artimiausi elementai kairėje, dešinėje, apačioje ir viršuje (persidengiantys kitoje ašyje)
            int[] nb = {-1, -1, -1, -1};
            double[] nv = {-Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE};
            for (int k = 0; k < elements.size(); k++) {
                if (k == selected) continue;
                double[] f = elements.get(k).footprint();
                boolean vo = f[1] < b[3] && f[3] > b[1], ho = f[0] < b[2] && f[2] > b[0];
                if (vo && f[2] <= b[0] + 0.5 && f[2] > nv[0]) { nv[0] = f[2]; nb[0] = k; }
                if (vo && f[0] >= b[2] - 0.5 && f[0] < nv[1]) { nv[1] = f[0]; nb[1] = k; }
                if (ho && f[3] <= b[1] + 0.5 && f[3] > nv[2]) { nv[2] = f[3]; nb[2] = k; }
                if (ho && f[1] >= b[3] - 0.5 && f[1] < nv[3]) { nv[3] = f[1]; nb[3] = k; }
            }
            double[] mid = new double[4];
            for (int d = 0; d < 4; d++) {
                if (nb[d] < 0) continue;
                double[] f = elements.get(nb[d]).footprint();
                mid[d] = d < 2 ? (Math.max(b[1], f[1]) + Math.min(b[3], f[3])) / 2 : (Math.max(b[0], f[0]) + Math.min(b[2], f[2])) / 2;
            }
            if (nb[0] >= 0) {
                double l = nv[0];
                gapDim(g, l, mid[0], b[0], mid[0], "Atstumas iki elemento " + (nb[0] + 1), v -> moveSelected(l + v - b[0], 0));
            } else {
                gapDim(g, 0, my, b[0], my, "Atstumas nuo varčios kairės", v -> moveSelected(v - b[0], 0));
            }
            if (nb[1] >= 0) {
                double r = nv[1];
                gapDim(g, b[2], mid[1], r, mid[1], "Atstumas iki elemento " + (nb[1] + 1), v -> moveSelected(r - v - b[2], 0));
            } else {
                gapDim(g, b[2], my, geo.leafW(), my, "Atstumas iki varčios dešinės", v -> moveSelected(geo.leafW() - b[2] - v, 0));
            }
            if (nb[2] >= 0) {
                double bt = nv[2];
                gapDim(g, mid[2], bt, mid[2], b[1], "Atstumas iki elemento " + (nb[2] + 1), v -> moveSelected(0, bt + v - b[1]));
            } else {
                gapDim(g, mx, 0, mx, b[1], "Atstumas nuo varčios apačios", v -> moveSelected(0, v - b[1]));
            }
            if (nb[3] >= 0) {
                double t = nv[3];
                gapDim(g, mid[3], b[3], mid[3], t, "Atstumas iki elemento " + (nb[3] + 1), v -> moveSelected(0, t - v - b[3]));
            }
            if (e.shape() == Shape.LINE || e.angle() != 0) return;
            // Elemento plotis – virš jo, aukštis – kairėje viduje
            Point2D.Double top = leafScreen(mx, b[3]);
            sizeLabel(g, Fmt.mm(Math.round(b[2] - b[0])), top.x, top.y - 8, "Elemento plotis", b[2] - b[0], v -> resizeSelected(v, -1));
            if (e.shape() != Shape.CIRCLE) {
                Point2D.Double lt = leafScreen(b[0], my);
                String t = Fmt.mm(Math.round(b[3] - b[1]));
                sizeLabel(g, t, lt.x + g.getFontMetrics().stringWidth(t) / 2.0 + 8, lt.y - 16, "Elemento aukštis", b[3] - b[1],
                        v -> resizeSelected(-1, v));
            }
        }

        /** Elemento matmens užrašas (centras {@code cx}, pagrindo linija {@code by}), paspaudžiamas. */
        private void sizeLabel(Graphics2D g, String t, double cx, double by, String title, double value,
                               java.util.function.DoubleConsumer apply) {
            FontMetrics fm = g.getFontMetrics();
            double tx = cx - fm.stringWidth(t) / 2.0;
            Rectangle2D box = new Rectangle2D.Double(tx - 2, by - 11, fm.stringWidth(t) + 4, 14);
            g.setColor(new Color(255, 255, 255, 230));
            g.fill(box);
            g.setColor(SELECT);
            g.drawString(t, (float) tx, (float) by);
            valueLabel(box, value, title, false, apply);
        }

        private void gapDim(Graphics2D g, double x1, double y1, double x2, double y2, String title,
                            java.util.function.DoubleConsumer apply) {
            gapDim(g, leafScreen(x1, y1), leafScreen(x2, y2), Math.hypot(x2 - x1, y2 - y1), title, apply);
        }

        /** Atstumo linija tarp ekrano taškų su paspaudžiamu skaičiumi ({@code len} – mm). */
        private void gapDim(Graphics2D g, Point2D.Double a, Point2D.Double b, double len, String title,
                            java.util.function.DoubleConsumer apply) {
            if (len < 1) return;
            g.setColor(new Color(0x00897B));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {3, 3}, 0));
            g.draw(new Line2D.Double(a, b));
            String t = Fmt.mm(Math.round(len));
            FontMetrics fm = g.getFontMetrics();
            double tx = (a.x + b.x) / 2 - fm.stringWidth(t) / 2.0, ty = (a.y + b.y) / 2 + 4;
            g.setColor(new Color(255, 255, 255, 220));
            Rectangle2D box = new Rectangle2D.Double(tx - 2, ty - 11, fm.stringWidth(t) + 4, 14);
            g.fill(box);
            valueLabel(box, len, title, true, apply);
            g.setColor(new Color(0x00695C));
            g.drawString(t, (float) tx, (float) ty);
        }

        private void contourOverlay(Graphics2D g) {
            if (bgCalib > 0) {
                // Kalibruojant – vietoj kontūro taškų ploni kryželiai per pelę, kad matytųsi eskizo žymės
                if (hoverPX >= 0) {
                    g.setColor(new Color(0xD3, 0x2F, 0x2F, 160));
                    g.setStroke(new BasicStroke(1f));
                    g.draw(new Line2D.Double(hoverPX, 0, hoverPX, getHeight()));
                    g.draw(new Line2D.Double(0, hoverPY, getWidth(), hoverPY));
                }
                return;
            }
            Outline o = contour();
            AffineTransform at = at();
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
                Rectangle2D box = new Rectangle2D.Double(tx - 2, ty - 11, fm.stringWidth(txt) + 4, 14);
                g.fill(box);
                g.setColor(new Color(0x0D47A1));
                g.drawString(txt, (float) tx, (float) ty);
                final int seg = k;
                int n = o.size();
                String title = s.arc() ? "Lanko spindulys" : k == 0 ? "Angos plotis" : k == 1 || k == n - 1 ? "Šono aukštis"
                        : "Kraštinės ilgis";
                valueLabel(box, s.arc() ? s.radius() : s.length(), title, false, v -> setSegLength(seg, v));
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
            List<Integer> vsel = draft == null ? vertexSelection() : List.of(selVertex);
            for (int i = 0; i < o.size(); i++) {
                Point2D.Double s = openScreen(o.vertex(i).x(), o.vertex(i).y());
                boolean fixed = i == 0;
                g.setColor(i == selVertex || vsel.contains(i) ? SELECT : fixed ? Color.GRAY : EDIT);
                g.fill(new Rectangle2D.Double(s.x - HANDLE - 1, s.y - HANDLE - 1, 2 * HANDLE + 2, 2 * HANDLE + 2));
                g.setColor(Color.WHITE);
                g.setFont(getFont().deriveFont(Font.BOLD, 10f));
                String n = String.valueOf(i + 1);
                g.drawString(n, (float) (s.x - g.getFontMetrics().stringWidth(n) / 2.0), (float) s.y + 4);
            }
            // Visos durys pasirinktos – rankenėlės dydžiui
            if (wholeDoor() || doorHandle >= 0) {
                Point2D.Double[] dh = doorHandles();
                g.setColor(new Color(0xEF, 0x6C, 0x00));
                g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(new Rectangle2D.Double(dh[0].x, dh[2].y, dh[2].x - dh[0].x, dh[0].y - dh[2].y));
                g.setStroke(new BasicStroke(1.5f));
                for (Point2D.Double q : dh) {
                    Rectangle2D.Double r = new Rectangle2D.Double(q.x - HANDLE, q.y - HANDLE, 2 * HANDLE, 2 * HANDLE);
                    g.setColor(Color.WHITE);
                    g.fill(r);
                    g.setColor(new Color(0xEF, 0x6C, 0x00));
                    g.draw(r);
                }
            }
            // Bendri matmenys
            g.setFont(getFont().deriveFont(Font.BOLD, 13f));
            g.setColor(new Color(0x263238));
            g.drawString("Anga " + Fmt.mm(o.vertex(1).x()) + " × " + Fmt.mm(o.height()) + " mm   ·   Varčia "
                    + Fmt.mm(geo.leafW()) + " × " + Fmt.mm(geo.leafFullH()) + " mm", RULER + 10, RULER + 20);
        }

        private void designOverlay(Graphics2D g) {
            AffineTransform la = leafAt();
            Outline leaf = geo.leafLocal();
            // Vidurio linija
            g.setColor(new Color(0x90, 0x98, 0xA0));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {4, 4}, 0));
            Point2D.Double m0 = leafScreen(geo.leafW() / 2, 0), m1 = leafScreen(geo.leafW() / 2, geo.leafFullH());
            g.draw(new Line2D.Double(m0, m1));
            // Spynos zona
            DoorGeometry.Rect body = geo.lockBody();
            Point2D.Double bt = screen(body.x(), body.top());
            g.setColor(new Color(0x60, 0x60, 0x60, 60));
            g.fill(new Rectangle2D.Double(bt.x, bt.y, body.w() * zoom, body.h() * zoom));
            // Pasirinktos vidinės lentos – punktyrinis kontūras
            List<Integer> bsel = boardSelection();
            if (!bsel.isEmpty()) {
                List<double[][]> ie = lt.duru.braizytojas.views.LeafFrame.innerEdges(view(), geo);
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 3}, 0));
                for (int k : bsel) {
                    if (k >= ie.size() || ie.get(k) == null) continue;
                    double[][] l = ie.get(k);
                    Path2D.Double bp = new Path2D.Double();
                    Point2D.Double q = screen(l[0][0], l[0][1]);
                    bp.moveTo(q.x, q.y);
                    q = screen(l[0][2], l[0][3]);
                    bp.lineTo(q.x, q.y);
                    q = screen(l[1][2], l[1][3]);
                    bp.lineTo(q.x, q.y);
                    q = screen(l[1][0], l[1][1]);
                    bp.lineTo(q.x, q.y);
                    bp.closePath();
                    g.setColor(new Color(0x15, 0x65, 0xC0, 40));
                    g.fill(bp);
                    g.setColor(SELECT);
                    g.draw(bp);
                }
                g.setStroke(new BasicStroke(1));
            }
            // Pasirinktas elementas
            if (selected >= 0 && selected < elements.size()) {
                DesignElement e = elements.get(selected);
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {5, 3}, 0));
                List<Integer> sel = selection();
                for (int k : sel) g.draw(la.createTransformedShape(elements.get(k).region()));
                if (sel.size() > 1) {
                    // Bendros ribos
                    double[] u = selectionBounds(sel);
                    Point2D.Double u0 = leafScreen(u[0], u[3]), u1 = leafScreen(u[2], u[1]);
                    g.setColor(new Color(0xFF, 0x8F, 0x00, 160));
                    g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {2, 3}, 0));
                    g.draw(new Rectangle2D.Double(u0.x - 4, u0.y - 4, u1.x - u0.x + 8, u1.y - u0.y + 8));
                    g.setColor(SELECT);
                }
                g.setStroke(new BasicStroke(1));
                Point2D.Double[] hs = sel.size() > 1 ? groupHandles() : handles(e);
                int rot = sel.size() > 1 ? -1 : rotHandle(e);
                for (int i = 0; i < hs.length; i++) {
                    Point2D.Double h = hs[i];
                    if (i == rot) {
                        // Sukimo rankenėlė – apskritimas virš elemento, sujungtas su viršutinės kraštinės viduriu
                        double[] b = e.bounds();
                        Point2D.Double top = rotScreen(e, (b[0] + b[2]) / 2, b[3] + 24 / zoom); // virš pločio užrašo
                        g.setColor(SELECT);
                        g.draw(new java.awt.geom.Line2D.Double(top, h));
                        java.awt.geom.Ellipse2D.Double c = new java.awt.geom.Ellipse2D.Double(h.x - HANDLE - 1, h.y - HANDLE - 1,
                                2 * HANDLE + 2, 2 * HANDLE + 2);
                        g.setColor(new Color(0xFFF3E0));
                        g.fill(c);
                        g.setColor(SELECT);
                        g.draw(c);
                        g.draw(new java.awt.geom.Arc2D.Double(h.x - 3, h.y - 3, 6, 6, 30, 270, java.awt.geom.Arc2D.OPEN));
                        continue;
                    }
                    g.setColor(Color.WHITE);
                    g.fill(new Rectangle2D.Double(h.x - HANDLE, h.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                    g.setColor(SELECT);
                    g.draw(new Rectangle2D.Double(h.x - HANDLE, h.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                }
                if (sel.size() == 1 && currentBar(barGlass()) == null) elementGaps(g, e);
            }
            if (bandFrom != null && bandTo != null) {
                Point2D.Double a = leafScreen(Math.min(bandFrom.x, bandTo.x), Math.max(bandFrom.y, bandTo.y));
                Point2D.Double b = leafScreen(Math.max(bandFrom.x, bandTo.x), Math.min(bandFrom.y, bandTo.y));
                Rectangle2D r = new Rectangle2D.Double(a.x, a.y, b.x - a.x, b.y - a.y);
                g.setColor(new Color(0x1E, 0x88, 0xE5, 40));
                g.fill(r);
                g.setColor(new Color(0x1E88E5));
                g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {4, 3}, 0));
                g.draw(r);
            }
            if (creating) {
                DesignElement preview = tool.create(cx0, cy0, cx1 - cx0, cy1 - cy0);
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(la.createTransformedShape(preview.region()));
            }
            if (!polyDraft.isEmpty()) {
                java.awt.geom.Path2D.Double pl = new java.awt.geom.Path2D.Double();
                for (int i = 0; i < polyDraft.size(); i++) {
                    Point2D.Double q = leafScreen(polyDraft.get(i)[0], polyDraft.get(i)[1]);
                    if (i == 0) pl.moveTo(q.x, q.y);
                    else pl.lineTo(q.x, q.y);
                }
                if (polyMouse != null) {
                    Point2D.Double q = leafScreen(polyMouse.x, polyMouse.y);
                    pl.lineTo(q.x, q.y);
                }
                g.setColor(SELECT);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
                g.draw(pl);
                g.setStroke(new BasicStroke(1));
                for (double[] q0 : polyDraft) {
                    Point2D.Double q = leafScreen(q0[0], q0[1]);
                    g.setColor(Color.WHITE);
                    g.fill(new Rectangle2D.Double(q.x - HANDLE, q.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                    g.setColor(SELECT);
                    g.draw(new Rectangle2D.Double(q.x - HANDLE, q.y - HANDLE, 2 * HANDLE, 2 * HANDLE));
                }
            }
            g.setColor(new Color(0x263238));
            g.setFont(getFont().deriveFont(11f));
            g.drawString("Pilka zona – spynos korpusas", RULER + 10, RULER + 36);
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
            double mg = -doorCenter(); // pasaulio x → x nuo durų vidurio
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
