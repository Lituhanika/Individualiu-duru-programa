package lt.duru.braizytojas.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.print.PrinterException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.export.DxfExporter;
import lt.duru.braizytojas.export.PdfExporter;
import lt.duru.braizytojas.export.SheetPrinter;
import lt.duru.braizytojas.export.SimpleExporters;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.util.Fmt;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.views.OrderSheets;
import lt.duru.braizytojas.views.SheetLayout;

/** Braižytojo darbo vietos pagrindinis langas. */
public final class MainFrame extends JFrame {
    private static final String APP = "Durų braižytojo darbo vieta";
    private static final int PNG_DPI = 200;

    private Order order = new Order();
    private Order saved = order.copy();
    private int current;
    private Path file;
    private List<Sheet> orderSheets = List.of();
    private SheetLayout.Layout layout;
    private List<Issue> issues = List.of();
    private List<Item> items = List.of();

    private final ParameterPanel params;
    private final OrderPanel orderPanel = new OrderPanel(this::orderChanged, this::selectPosition);
    private final SheetCanvas orderCanvas = new SheetCanvas();
    private DoorDesigner designer;
    private final PriceTab priceTab = new PriceTab(this::updateTitle);
    private final JComboBox<String> orderPage = new JComboBox<>();
    private final SheetCanvas drawingCanvas = new SheetCanvas();
    private final SheetCanvas cutListCanvas = new SheetCanvas();
    private final SheetCanvas hardwareCanvas = new SheetCanvas();
    private final JTabbedPane tabs = new JTabbedPane();
    private final CutListModel cutListModel = new CutListModel();
    private final JList<Issue> issueList = new JList<>();
    private final JLabel issueHeader = new JLabel();
    private final JLabel status = new JLabel(" ");

    public MainFrame() {
        super(APP);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                exit();
            }
        });

        setIconImages(Icons.appImages());
        params = new ParameterPanel(spec(), this::recompute);
        orderPanel.load(order, 0);
        priceTab.load(order);
        JPanel left = new FitWidthPanel();
        left.setLayout(new javax.swing.BoxLayout(left, javax.swing.BoxLayout.Y_AXIS));
        orderPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        params.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(orderPanel);
        left.add(params);
        JScrollPane paramScroll = new JScrollPane(left, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        paramScroll.getVerticalScrollBar().setUnitIncrement(16);
        paramScroll.setPreferredSize(new Dimension(410, 600));

        JTable table = new JTable(cutListModel);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(false);
        DefaultTableCellRenderer alignRight = new DefaultTableCellRenderer();
        alignRight.setHorizontalAlignment(JLabel.RIGHT);
        for (int c : new int[] {0, 2, 3, 4, 5}) table.getColumnModel().getColumn(c).setCellRenderer(alignRight);
        int[] widths = {40, 230, 50, 70, 70, 60, 170, 300};
        for (int c = 0; c < widths.length; c++) table.getColumnModel().getColumn(c).setPreferredWidth(widths[c]);

        tabs.addTab("1 lapas – gamybos brėžinys", drawingCanvas);
        drawingCanvas.setEditHandler(this::dimensionEdited);
        hardwareCanvas.setEditHandler(this::dimensionEdited);
        tabs.addTab("2 lapas – detalių sąrašas", cutListCanvas);
        tabs.addTab("3 lapas – furnitūra", hardwareCanvas);
        JPanel orderTab = new JPanel(new BorderLayout());
        JPanel pageBar = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 3));
        pageBar.add(new JLabel("Lapas:"));
        pageBar.add(orderPage);
        orderPage.addActionListener(e -> showOrderPage());
        orderTab.add(pageBar, BorderLayout.NORTH);
        orderTab.add(orderCanvas, BorderLayout.CENTER);
        tabs.addTab("Užsakymo lapai", orderTab);
        tabs.addTab("Detalių lentelė", new JScrollPane(table));
        tabs.addTab("Kainodara", priceTab);

        issueList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        issueList.setCellRenderer(new IssueRenderer());
        issueList.addListSelectionListener(e -> {
            Issue i = issueList.getSelectedValue();
            if (!e.getValueIsAdjusting() && i != null && i.param() != null) params.focus(i.param());
        });
        JPanel issuePanel = new JPanel(new BorderLayout());
        issueHeader.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
        issueHeader.setFont(issueHeader.getFont().deriveFont(Font.BOLD));
        issuePanel.add(issueHeader, BorderLayout.NORTH);
        issuePanel.add(new JScrollPane(issueList), BorderLayout.CENTER);
        issuePanel.setMinimumSize(new Dimension(100, 110));
        issuePanel.setPreferredSize(new Dimension(300, 130));
        // Didelis pageidaujamas aukštis: pirmą kartą išdėstant visa vieta atitenka brėžiniui.
        tabs.setPreferredSize(new Dimension(300, 3000));

        JSplitPane right = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tabs, issuePanel);
        right.setResizeWeight(1);
        JSplitPane main = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, paramScroll, right);
        main.setResizeWeight(0);
        main.setDividerLocation(410);
        // Pradinė padėtis: patikros sąrašui ~140 taškų, visa kita vieta – brėžiniui.
        right.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (right.getHeight() <= 0) return;
                right.setDividerLocation(Math.max(200, right.getHeight() - 140));
                right.removeComponentListener(this);
            }
        });

        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        setJMenuBar(menu());
        getContentPane().add(toolbar(), BorderLayout.NORTH);
        getContentPane().add(main, BorderLayout.CENTER);
        getContentPane().add(status, BorderLayout.SOUTH);

        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1500, screen.width - 40), Math.min(950, screen.height - 60));
        setLocationRelativeTo(null);
        recompute();
    }

    // ---------- Veiksmai ----------

    private final Action newAction = action("Naujas", KeyEvent.VK_N, "Naujas projektas su numatytosiomis reikšmėmis", this::newProject);
    private final Action openAction = action("Atidaryti…", KeyEvent.VK_O, "Atidaryti projekto failą", this::openDialog);
    private final Action saveAction = action("Išsaugoti", KeyEvent.VK_S, "Išsaugoti projektą", () -> save(false));
    private final Action saveAsAction = action("Išsaugoti kaip…", 0, "Išsaugoti projektą nauju vardu", () -> save(true));
    private final Action pdfAction = action("PDF…", KeyEvent.VK_E,
            "Eksportuoti visą užsakymą į PDF: užsakymo lapai, medžiagų suvestinė ir visų pozicijų brėžiniai", this::exportPdf);
    private final Action dxfAction = action("DXF…", 0, "Eksportuoti viso užsakymo duris į DXF: priekinis vaizdas, pjūviai A–A ir B–B (1:1, mm)", this::exportDxf);
    private final Action cncAction = action("DXF frezavimui…", 0,
            "Eksportuoti pasirinktos pozicijos varčią su išpjovomis ir grioveliais CNC staklėms (1:1, mm)", this::exportCnc);
    private final Action designAction = action("Braižyti duris…", KeyEvent.VK_D,
            "Atidaryti didelį braižymo langą: laisvas durų kontūras ir varčios dizainas", this::openDesigner);
    private final Action offerAction = action("Komercinis pasiūlymas (PDF)…", 0,
            "Pasiūlymas klientui: pozicijos su kainomis, nuolaida, PVM ir galutinė suma", this::exportOffer);
    private final Action offerWordAction = action("Komercinis pasiūlymas (Word)…", 0,
            "Pasiūlymas klientui Word dokumentu (.docx) – galima taisyti tekstą prieš siunčiant", this::exportOfferWord);
    private final Action pngAction = action("PNG…", 0, "Eksportuoti rodomą lapą į PNG paveikslą", this::exportPng);
    private final Action svgAction = action("SVG…", 0, "Eksportuoti rodomą lapą į SVG vektorinį paveikslą (mm)", this::exportSvg);
    private final Action csvAction = action("Detalių sąrašas (CSV)…", 0, "Eksportuoti viso užsakymo detalių sąrašą skaičiuoklei", this::exportCsv);
    private final Action printAction = action("Spausdinti…", KeyEvent.VK_P, "Spausdinti visą užsakymą", this::print);
    private final Action zoomInAction = action("Priartinti", KeyEvent.VK_ADD, "Priartinti lapą", () -> canvas().zoomBy(1.25));
    private final Action zoomOutAction = action("Nutolinti", KeyEvent.VK_SUBTRACT, "Nutolinti lapą", () -> canvas().zoomBy(0.8));
    private final Action fitAction = action("Visas lapas", KeyEvent.VK_0, "Rodyti visą lapą", () -> canvas().fit());

    private Action action(String name, int key, String tip, Runnable r) {
        Action a = new AbstractAction(name) {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        };
        a.putValue(Action.SHORT_DESCRIPTION, tip);
        if (key != 0) a.putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke(key, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        return a;
    }

    private JMenuBar menu() {
        JMenuBar bar = new JMenuBar();
        JMenu f = new JMenu("Failas");
        f.setMnemonic('F');
        f.add(newAction);
        f.add(openAction);
        f.add(saveAction);
        f.add(saveAsAction);
        f.addSeparator();
        JMenu exp = new JMenu("Eksportuoti");
        exp.add(pdfAction);
        exp.add(dxfAction);
        exp.add(cncAction);
        exp.add(pngAction);
        exp.add(csvAction);
        exp.addSeparator();
        exp.add(offerAction);
        exp.add(offerWordAction);
        f.add(exp);
        f.add(printAction);
        f.addSeparator();
        f.add(action("Išeiti", 0, "Uždaryti programą", this::exit));
        JMenu v = new JMenu("Vaizdas");
        v.setMnemonic('V');
        v.add(designAction);
        v.addSeparator();
        v.add(zoomInAction);
        v.add(zoomOutAction);
        v.add(fitAction);
        JMenu h = new JMenu("Pagalba");
        h.add(action("Apie programą", 0, "", this::about));
        bar.add(f);
        bar.add(v);
        bar.add(h);
        return bar;
    }

    /** Mažos piktogramos meniu punktams (tos pačios kaip įrankių juostoje). */
    private void menuIcons() {
        Object[][] icons = {{newAction, Icons.Kind.NEW}, {openAction, Icons.Kind.OPEN}, {saveAction, Icons.Kind.SAVE},
            {saveAsAction, Icons.Kind.SAVE}, {designAction, Icons.Kind.DRAW}, {pdfAction, Icons.Kind.PDF},
            {dxfAction, Icons.Kind.DXF}, {cncAction, Icons.Kind.CNC}, {pngAction, Icons.Kind.PNG},
            {csvAction, Icons.Kind.CSV}, {printAction, Icons.Kind.PRINT}, {offerAction, Icons.Kind.PDF},
            {zoomInAction, Icons.Kind.ZOOM_IN},
            {zoomOutAction, Icons.Kind.ZOOM_OUT}, {fitAction, Icons.Kind.FIT}};
        for (Object[] r : icons) ((Action) r[0]).putValue(Action.SMALL_ICON, Icons.of((Icons.Kind) r[1], 16));
    }

    /**
     * Įrankių juosta: dideli mygtukai su piktograma ir užrašu po ja, sugrupuoti – failas, braižymas
     * (išskirtas spalva), eksportas (vienas mygtukas su meniu) ir spausdinimas; mastelis – dešinėje.
     */
    private JToolBar toolbar() {
        menuIcons();
        JToolBar t = ToolbarKit.bar();
        t.add(ToolbarKit.button(newAction, "Naujas", Icons.Kind.NEW));
        t.add(ToolbarKit.button(openAction, "Atidaryti", Icons.Kind.OPEN));
        t.add(ToolbarKit.button(saveAction, "Išsaugoti", Icons.Kind.SAVE));
        t.add(ToolbarKit.gap());
        t.add(ToolbarKit.button(designAction, "Braižyti duris", Icons.Kind.DRAW));
        t.add(ToolbarKit.gap());
        t.add(exportButton());
        t.add(ToolbarKit.button(printAction, "Spausdinti", Icons.Kind.PRINT));
        t.add(javax.swing.Box.createHorizontalGlue());
        t.add(ToolbarKit.button(zoomOutAction, "Nutolinti", Icons.Kind.ZOOM_OUT));
        t.add(ToolbarKit.button(fitAction, "Visas lapas", Icons.Kind.FIT));
        t.add(ToolbarKit.button(zoomInAction, "Priartinti", Icons.Kind.ZOOM_IN));
        return t;
    }

    /** „Eksportuoti ▾“ – vienas mygtukas, formatai – iškrentančiame meniu. */
    private JButton exportButton() {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        Object[][] items = {{pdfAction, "PDF – visas užsakymas (lapai ir brėžiniai)"},
            {dxfAction, "DXF – pozicijos brėžinys (CAD)"}, {cncAction, "DXF – varčia frezavimui (CNC)"},
            {pngAction, "PNG – rodomas lapas"}, {svgAction, "SVG – rodomas lapas (vektorinis)"}, {csvAction, "CSV – detalių sąrašas skaičiuoklei"}, null,
            {offerAction, "PDF – komercinis pasiūlymas klientui"},
            {offerWordAction, "Word – komercinis pasiūlymas (taisomas)"}};
        for (Object[] it : items) {
            if (it == null) {
                menu.addSeparator();
                continue;
            }
            javax.swing.JMenuItem m = new javax.swing.JMenuItem((Action) it[0]);
            m.setText((String) it[1]);
            menu.add(m);
        }
        JButton b = ToolbarKit.button("Eksportuoti ▾", Icons.Kind.EXPORT, "Eksportuoti į PDF, DXF, PNG arba CSV", () -> { });
        for (java.awt.event.ActionListener l : b.getActionListeners()) b.removeActionListener(l);
        b.addActionListener(e -> menu.show(b, 0, b.getHeight()));
        return b;
    }

    private SheetCanvas canvas() {
        return switch (tabs.getSelectedIndex()) {
            case 1 -> cutListCanvas;
            case 2 -> hardwareCanvas;
            case 3 -> orderCanvas;
            case 5 -> priceTab.canvas();
            default -> drawingCanvas;
        };
    }

    private DoorSpec spec() {
        return order.position(current).spec();
    }

    /** Braižymo lange pakeistas projektas – atnaujinama parametrų forma ir brėžiniai. */
    private void designChanged() {
        params.load(spec());
        recompute();
    }

    /** Pasirinkta kita užsakymo pozicija. */
    private void selectPosition(int i) {
        current = Math.max(0, Math.min(i, order.size() - 1));
        params.load(spec());
        recompute();
    }

    /** Pakeisti užsakymo lygio duomenys (numeris, terminas, kiekiai, sąnaudos). */
    private void orderChanged() {
        rebuildOrderSheets();
        priceTab.refresh();
        updateTitle();
    }

    private void rebuildOrderSheets() {
        int page = Math.max(0, orderPage.getSelectedIndex());
        orderSheets = OrderSheets.build(order);
        javax.swing.DefaultComboBoxModel<String> m = new javax.swing.DefaultComboBoxModel<>();
        for (int i = 0; i < orderSheets.size(); i++) m.addElement((i + 1) + " / " + orderSheets.size() + " – " + orderSheets.get(i).title());
        orderPage.setModel(m);
        orderPage.setSelectedIndex(Math.min(page, orderSheets.size() - 1));
        showOrderPage();
    }

    /** Gamybos brėžinyje spustelėtas ir pakeistas matmuo: susietas parametras keičiamas tiek pat. */
    private void dimensionEdited(lt.duru.braizytojas.drawing.Prim.Edit e, double value) {
        DoorSpec s = spec();
        Param p = e.param();
        double want = e.apply(s.get(p), value);
        s.set(p, want);
        params.load(s);
        recompute();
        String msg = p.label + ": " + Fmt.mm(s.get(p)) + " " + p.unit();
        if (Math.abs(s.get(p) - want) > 0.01) {
            msg += " (apribota – leistina " + Fmt.mm(p.min) + "–" + Fmt.mm(p.max) + " " + p.unit() + ")";
        }
        status.setText("Pakeista iš brėžinio – " + msg + "   ·   " + status.getText());
    }

    private void showOrderPage() {
        int i = orderPage.getSelectedIndex();
        if (i >= 0 && i < orderSheets.size()) orderCanvas.setSheet(orderSheets.get(i));
    }

    // ---------- Perskaičiavimas ----------

    private void recompute() {
        DoorSpec spec = spec();
        // Vyriai pridedami automatiškai, kai jų nepakanka
        String hingeNote = "";
        int added = lt.duru.braizytojas.check.HingeRule.apply(spec);
        if (added > 0) {
            DoorGeometry hg = DoorGeometry.of(spec);
            hingeNote = "   ·   Vyrių skaičius padidintas iki " + spec.hingeCount() + " (varčia ~" + Math.round(hg.leafMassKg())
                    + " kg, " + Fmt.mm(hg.leafH()) + " mm aukščio)";
        }
        issues = Validator.validate(spec);
        layout = SheetLayout.build(spec);
        items = CutList.build(spec);
        orderPanel.refreshLabels();
        rebuildOrderSheets();
        priceTab.refresh();
        if (designer != null) {
            designer.setSpec(spec);
            designer.setTitle("Durų braižymas – " + order.position(current).mark());
        }
        drawingCanvas.setSheet(layout.drawing());
        cutListCanvas.setSheet(layout.cutListView());
        hardwareCanvas.setSheet(layout.hardware());
        cutListModel.fireTableDataChanged();

        Set<Param> err = EnumSet.noneOf(Param.class);
        Set<Param> warn = EnumSet.noneOf(Param.class);
        for (Issue i : issues) {
            if (i.param() == null) continue;
            (i.isError() ? err : warn).add(i.param());
        }
        params.highlight(err, warn);
        issueList.setListData(issues.toArray(new Issue[0]));
        long errors = issues.stream().filter(Issue::isError).count();
        long warnings = issues.size() - errors;
        if (issues.isEmpty()) {
            issueHeader.setText("Patikra: klaidų nerasta – brėžinys tinka gamybai.");
            issueHeader.setForeground(new Color(0x1B7F3B));
        } else {
            issueHeader.setText("Patikra: klaidų " + errors + ", įspėjimų " + warnings
                    + (errors > 0 ? " – ištaisykite klaidas prieš perduodami brėžinį gamybai." : "."));
            issueHeader.setForeground(errors > 0 ? new Color(0xB42318) : new Color(0x9A6700));
        }
        status.setText("Pozicija " + order.position(current).mark() + "   ·   Mastelis: vaizdai 1:" + layout.scale()
                + ", mazgas B 1:" + Fmt.mm(layout.detailScale()) + "   ·   Detalių pozicijų: " + items.size()
                + "   ·   Užsakyme durų: " + order.totalQty() + hingeNote);
        updateTitle();
    }

    // ---------- Automatinės kopijos ----------

    private static final int BACKUP_MS = 30_000;
    private final lt.duru.braizytojas.io.Recovery recovery =
            new lt.duru.braizytojas.io.Recovery(lt.duru.braizytojas.io.Recovery.defaultDir());

    /** Pasiūlo atkurti po avarijos likusį darbą ir pradeda periodiškai kopijuoti neišsaugotus pakeitimus. */
    public void startRecovery() {
        for (lt.duru.braizytojas.io.Recovery.Copy c : recovery.orphans()) {
            if (offerRecovery(c)) break;
        }
        new javax.swing.Timer(BACKUP_MS, e -> backup()).start();
    }

    /** Grąžina {@code true}, jei kopija atkurta. */
    private boolean offerRecovery(lt.duru.braizytojas.io.Recovery.Copy c) {
        String when = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .format(c.time().toInstant().atZone(java.time.ZoneId.systemDefault()));
        Object[] options = {"Atkurti", "Ištrinti kopiją", "Vėliau"};
        int r = JOptionPane.showOptionDialog(this, "Praėjusį kartą programa užsidarė neišsaugojus pakeitimų.\n\nProjektas: "
                + (c.original() == null ? "dar neišsaugotas" : c.original()) + "\nKopija: " + when
                + "\n\nAtkurti? Projekto failas nepasikeis, kol patys neišsaugosite.", "Rasta automatinė kopija",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        if (r == 1) recovery.discard(c);
        return r == 0 && restore(c);
    }

    private boolean restore(lt.duru.braizytojas.io.Recovery.Copy c) {
        try {
            ProjectFile.LoadedOrder l = ProjectFile.loadOrder(c.path());
            setOrder(l.order(), c.original());
            saved = null; // atkurtas darbas – dar neišsaugotas
            updateTitle();
            // Senoji kopija šalinama tik tada, kai jau yra nauja
            if (backup()) recovery.discard(c);
            status.setText("Atkurta iš automatinės kopijos – išsaugokite projektą.");
            return true;
        } catch (IOException e) {
            error("Nepavyko atkurti kopijos", e);
            return false;
        }
    }

    /** Neišsaugotų pakeitimų kopija; {@code false} – nepavyko. Viską išsaugojus kopija pašalinama. */
    private boolean backup() {
        try {
            if (dirty()) recovery.update(order, file);
            else recovery.clear();
            return true;
        } catch (IOException | RuntimeException e) {
            status.setText("Nepavyko įrašyti automatinės kopijos: " + e.getMessage());
            return false;
        }
    }

    private void updateTitle() {
        String name = file == null ? "Naujas projektas" : file.getFileName().toString();
        setTitle((dirty() ? "* " : "") + name + " – " + APP);
    }

    private boolean dirty() {
        return !order.equals(saved);
    }

    // ---------- Failai ----------

    private void newProject() {
        if (!confirmDiscard()) return;
        setOrder(new Order(), null);
    }

    private void setOrder(Order o, Path f) {
        lt.duru.braizytojas.check.HingeRule.applyAll(o);
        order = o;
        saved = o.copy();
        file = f;
        current = 0;
        recovery.clear();
        orderPanel.load(order, 0);
        priceTab.load(order);
        params.load(spec());
        recompute();
    }

    private void openDialog() {
        if (!confirmDiscard()) return;
        Path p = choose(false, ProjectFile.EXTENSION, "Durų projektas (*.durys)", null);
        if (p != null) open(p);
    }

    /** Atidaro projekto failą (naudojama ir paleidžiant programą su failo vardu). */
    public void open(Path p) {
        try {
            ProjectFile.LoadedOrder l = ProjectFile.loadOrder(p);
            setOrder(l.order(), p);
            if (!l.warnings().isEmpty()) {
                JOptionPane.showMessageDialog(this, String.join("\n", l.warnings()), "Projektas įkeltas su pataisymais",
                        JOptionPane.WARNING_MESSAGE);
            }
            status.setText("Atidaryta: " + p);
        } catch (IOException e) {
            error("Nepavyko atidaryti failo", e);
        }
    }

    private boolean save(boolean as) {
        Path p = file;
        if (as || p == null) {
            p = choose(true, ProjectFile.EXTENSION, "Durų projektas (*.durys)", suggestedName());
            if (p == null) return false;
        }
        try {
            ProjectFile.saveOrder(order, p);
            file = p;
            saved = order.copy();
            recovery.clear();
            updateTitle();
            status.setText("Išsaugota: " + p);
            return true;
        } catch (IOException e) {
            error("Nepavyko išsaugoti", e);
            return false;
        }
    }

    private boolean confirmDiscard() {
        if (!dirty()) return true;
        int r = JOptionPane.showConfirmDialog(this, "Projekte yra neišsaugotų pakeitimų. Išsaugoti juos?", APP,
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r == JOptionPane.YES_OPTION) return save(false);
        return r == JOptionPane.NO_OPTION;
    }

    private void exit() {
        if (confirmDiscard()) {
            recovery.clear();
            dispose();
            System.exit(0);
        }
    }

    /** Siūlomas failo vardas: išsaugoto projekto vardas (be plėtinio), kitaip – pagal užsakymo numerį. */
    private String suggestedName() {
        if (file != null) {
            String n = file.getFileName().toString();
            int dot = n.lastIndexOf('.');
            if (dot > 0) n = n.substring(0, dot);
            if (!n.isBlank()) return n;
        }
        String no = order.number();
        String base = no.isBlank() ? "durys" : "uzsakymas_" + no;
        return base.replaceAll("[^\\p{L}\\p{N}_-]+", "_");
    }

    /** Failo pasirinkimas; išsaugant pridedamas plėtinys ir klausiama prieš perrašant. */
    private Path choose(boolean saveMode, String ext, String description, String name) {
        // Atidaroma paskutiniame naudotame aplanke (projektams ir eksportui – atskirai)
        LastDir.Kind kind = ext.equals(lt.duru.braizytojas.io.ProjectFile.EXTENSION) ? LastDir.Kind.PROJECT : LastDir.Kind.EXPORT;
        JFileChooser fc = new JFileChooser(LastDir.get(kind));
        fc.setFileFilter(new FileNameExtensionFilter(description, ext));
        if (name != null) fc.setSelectedFile(new File(name + "." + ext));
        int r = saveMode ? fc.showSaveDialog(this) : fc.showOpenDialog(this);
        if (r != JFileChooser.APPROVE_OPTION) return null;
        LastDir.remember(kind, fc.getSelectedFile());
        Path p = fc.getSelectedFile().toPath();
        if (saveMode && !p.getFileName().toString().toLowerCase().endsWith("." + ext)) {
            p = p.resolveSibling(p.getFileName() + "." + ext);
        }
        if (saveMode && Files.exists(p)) {
            int ok = JOptionPane.showConfirmDialog(this, "Failas „" + p.getFileName() + "“ jau yra. Perrašyti?", APP,
                    JOptionPane.YES_NO_OPTION);
            if (ok != JOptionPane.YES_OPTION) return null;
        }
        return p;
    }

    // ---------- Eksportas ir spausdinimas ----------

    /** Jei brėžinyje yra klaidų, paklausia, ar vis tiek tęsti. */
    private boolean confirmErrors(String what) {
        List<String> bad = new java.util.ArrayList<>();
        for (Order.Position p : order.positions()) {
            if (Validator.hasErrors(Validator.validate(p.spec()))) bad.add(p.mark());
        }
        if (bad.isEmpty()) return true;
        return JOptionPane.showConfirmDialog(this, "Pozicijose " + String.join(", ", bad)
                + " yra klaidų – pagal jas durų pagaminti negalima.\nVis tiek " + what + "?", APP,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void exportPdf() {
        if (!confirmErrors("eksportuoti")) return;
        Path p = choose(true, "pdf", "PDF dokumentas (*.pdf)", suggestedName());
        if (p == null) return;
        try {
            List<Sheet> all = OrderSheets.allSheets(order);
            boolean unicode = PdfExporter.export(all, "Užsakymas " + order.number(), p);
            status.setText("PDF eksportuotas (" + all.size() + " lapai): " + p
                    + (unicode ? "" : " (nerastas šriftas su lietuviškomis raidėmis)"));
        } catch (IOException e) {
            error("Nepavyko eksportuoti PDF", e);
        }
    }

    private void exportDxf() {
        if (!confirmErrors("eksportuoti")) return;
        Path p = choose(true, "dxf", "DXF brėžinys (*.dxf)", suggestedName());
        if (p == null) return;
        try {
            DxfExporter.export(order, layout.scale(), p);
            status.setText("DXF eksportuotas (" + order.positions().size() + " poz.: priekinis vaizdas, pjūviai A–A ir B–B; 1:1, mm; užrašai braižymui M 1:"
                    + layout.scale() + "): " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti DXF", e);
        }
    }

    /** Didelis braižymo langas pasirinktai pozicijai. */
    private void openDesigner() {
        if (designer == null) designer = new DoorDesigner(this, this::designChanged);
        designer.setSpec(spec());
        designer.setTitle("Durų braižymas – " + order.position(current).mark());
        if (!designer.isVisible()) {
            designer.setVisible(true);
            designer.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
        designer.toFront();
    }

    private void exportCnc() {
        boolean design = spec().freeDesign() && !spec().design().isEmpty();
        if (!design && spec().contour() == null) {
            JOptionPane.showMessageDialog(this, "Pozicijoje nėra laisvo kontūro ar dizaino elementų. Nubraižykite juos lange „Braižyti duris…“.",
                    APP, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Path p = choose(true, "dxf", "DXF brėžinys (*.dxf)", suggestedName() + "_" + order.position(current).mark() + "_frezavimas");
        if (p == null) return;
        try {
            lt.duru.braizytojas.export.DesignDxf.export(spec(), p);
            status.setText("Frezavimo DXF eksportuotas (varčia 1:1; sluoksniai KONTURAS, ISPJOVOS, FREZAVIMAS): " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti DXF", e);
        }
    }

    private void exportPng() {
        if (tabs.getSelectedIndex() == 5) {
            exportPricePng();
            return;
        }
        int tab = Math.min(tabs.getSelectedIndex(), 3);
        String mark = "_" + order.position(current).mark();
        String[] suffix = {mark, mark + "_detales", mark + "_furnitura", "_lapas" + (orderPage.getSelectedIndex() + 1)};
        Sheet sheet = tab == 3 ? orderSheets.get(Math.max(0, orderPage.getSelectedIndex())) : layout.tabSheet(tab);
        Path p = choose(true, "png", "PNG paveikslas (*.png)", suggestedName() + suffix[tab]);
        if (p == null) return;
        try {
            SimpleExporters.png(sheet, PNG_DPI, p);
            status.setText("PNG eksportuotas (" + PNG_DPI + " dpi): " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti PNG", e);
        }
    }

    /** Rodomas lapas (ar kainodaros lapas) – SVG vektorinis paveikslas. */
    private void exportSvg() {
        Sheet sheet;
        String suffix;
        if (tabs.getSelectedIndex() == 5) {
            sheet = priceTab.currentSheet();
            suffix = "_kaina";
        } else {
            int tab = Math.min(tabs.getSelectedIndex(), 3);
            String mark = "_" + order.position(current).mark();
            String[] sfx = {mark, mark + "_detales", mark + "_furnitura", "_lapas" + (orderPage.getSelectedIndex() + 1)};
            sheet = tab == 3 ? orderSheets.get(Math.max(0, orderPage.getSelectedIndex())) : layout.tabSheet(tab);
            suffix = sfx[tab];
        }
        if (sheet == null) return;
        Path p = choose(true, "svg", "SVG paveikslas (*.svg)", suggestedName() + suffix);
        if (p == null) return;
        try {
            lt.duru.braizytojas.export.SvgExporter.svg(sheet, p);
            status.setText("SVG eksportuotas: " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti SVG", e);
        }
    }

    /** Rodomas kainodaros lapas (komercinis pasiūlymas) – PNG. */
    private void exportPricePng() {
        Sheet sheet = priceTab.currentSheet();
        if (sheet == null) return;
        Path p = choose(true, "png", "PNG paveikslas (*.png)", suggestedName() + "_kaina");
        if (p == null) return;
        try {
            SimpleExporters.png(sheet, PNG_DPI, p);
            status.setText("PNG eksportuotas (" + PNG_DPI + " dpi): " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti PNG", e);
        }
    }

    /** Komercinis pasiūlymas klientui (PDF). */
    private void exportOffer() {
        Path p = choose(true, "pdf", "PDF dokumentas (*.pdf)", suggestedName() + "_pasiulymas");
        if (p == null) return;
        try {
            PdfExporter.export(lt.duru.braizytojas.views.PriceSheets.offer(order), "Komercinis pasiūlymas " + order.number(), p);
            status.setText("Komercinis pasiūlymas eksportuotas: " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti PDF", e);
        }
    }

    /** Komercinis pasiūlymas klientui Word dokumentu (.docx). */
    private void exportOfferWord() {
        Path p = choose(true, "docx", "Word dokumentas (*.docx)", suggestedName() + "_pasiulymas");
        if (p == null) return;
        try {
            lt.duru.braizytojas.export.WordOffer.export(order, p);
            status.setText("Komercinis pasiūlymas (Word) eksportuotas: " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti Word dokumento", e);
        }
    }

    private void exportCsv() {
        Path p = choose(true, "csv", "CSV lentelė (*.csv)", suggestedName() + "_detales");
        if (p == null) return;
        try {
            SimpleExporters.csv(order, p);
            status.setText("Detalių sąrašas eksportuotas: " + p);
        } catch (IOException e) {
            error("Nepavyko eksportuoti CSV", e);
        }
    }

    private void print() {
        if (!confirmErrors("spausdinti")) return;
        try {
            if (SheetPrinter.print(OrderSheets.allSheets(order), "Užsakymas " + order.number())) {
                status.setText("Išsiųsta spausdinti. Lapai pritaikyti popieriaus dydžiui – tiksliam masteliui spausdinkite PDF 100 %.");
            }
        } catch (PrinterException e) {
            error("Nepavyko spausdinti", e);
        }
    }

    private void about() {
        JOptionPane.showMessageDialog(this, APP + "\n\nIndividualių durų gamybos brėžinių rengimas:\n"
                + "priekinis vaizdas, pjūvis A–A, mazgas B, specifikacija ir detalių sąrašas.\n"
                + "Eksportas: PDF, DXF, PNG, CSV. Spausdinimas.", "Apie programą", JOptionPane.INFORMATION_MESSAGE);
    }

    private void error(String title, Exception e) {
        JOptionPane.showMessageDialog(this, e.getMessage() == null ? e.toString() : e.getMessage(), title, JOptionPane.ERROR_MESSAGE);
        status.setText(title + ".");
    }

    // ---------- Pagalbinės klasės ----------

    /** Detalių sąrašo lentelės modelis. */
    /** Kairioji skiltis: plotis visada lygus matomam plotui (niekas nenukerpama dešinėje), slenkama tik vertikaliai. */
    private static final class FitWidthPanel extends JPanel implements javax.swing.Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientation, int direction) {
            return Math.max(16, r.height - 32);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private final class CutListModel extends AbstractTableModel {
        private final String[] cols = {"Poz.", "Pavadinimas", "Kiekis", "Ilgis", "Plotis", "Storis", "Medžiaga", "Pastaba"};

        @Override
        public int getRowCount() {
            return items.size();
        }

        @Override
        public int getColumnCount() {
            return cols.length;
        }

        @Override
        public String getColumnName(int c) {
            return cols[c];
        }

        @Override
        public Object getValueAt(int r, int c) {
            Item it = items.get(r);
            return switch (c) {
                case 0 -> it.pos();
                case 1 -> it.name();
                case 2 -> it.qty();
                case 3 -> it.hasSize() ? Fmt.mm(it.length()) : "–";
                case 4 -> it.hasSize() ? Fmt.mm(it.width()) : "–";
                case 5 -> it.hasSize() ? Fmt.mm(it.thickness()) : "–";
                case 6 -> it.material();
                default -> it.note();
            };
        }
    }

    /** Patikros pranešimų atvaizdavimas spalvomis. */
    private static final class IssueRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
            JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, sel, focus);
            Issue i = (Issue) value;
            l.setText(i.level().label + ": " + i.message() + (i.param() != null ? "  [" + i.param().label + "]" : ""));
            if (!sel) l.setForeground(i.isError() ? new Color(0xB42318) : new Color(0x8A5A00));
            return l;
        }
    }
}
