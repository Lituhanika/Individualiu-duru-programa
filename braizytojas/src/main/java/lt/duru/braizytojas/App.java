package lt.duru.braizytojas;

import java.nio.file.Path;
import java.util.List;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.export.DxfExporter;
import lt.duru.braizytojas.export.PdfExporter;
import lt.duru.braizytojas.export.SimpleExporters;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.ui.MainFrame;
import lt.duru.braizytojas.views.OrderSheets;
import lt.duru.braizytojas.views.SheetLayout;

/**
 * Programos paleidimas. Be argumentų atidaromas langas; su argumentais brėžiniai eksportuojami be lango:
 * <pre>
 * java -jar braizytojas.jar [projektas.durys] [--pdf f.pdf] [--dxf f.dxf] [--png f.png] [--csv f.csv]
 * </pre>
 */
public final class App {
    private App() {
    }

    /** Pagrindinis langas jau parodytas – vėlesnės klaidos tik įrašomos į žurnalą. */
    private static volatile boolean started;

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || (args.length == 1 && args[0].endsWith("." + ProjectFile.EXTENSION))) {
            Thread.setDefaultUncaughtExceptionHandler((t, e) -> startupError(e));
            Path file = args.length == 1 ? Path.of(args[0]) : null;
            SwingUtilities.invokeLater(() -> {
                try {
                    try {
                        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    } catch (Exception ignored) {
                        // lieka numatytoji išvaizda
                    }
                    MainFrame frame = new MainFrame();
                    // Paleidus – per visą ekraną (atkūrus lieka įprastas dydis, nustatytas MainFrame)
                    frame.setExtendedState(javax.swing.JFrame.MAXIMIZED_BOTH);
                    frame.setVisible(true);
                    started = true;
                    if (file != null) frame.open(file);
                    frame.startRecovery();
                } catch (Throwable e) {
                    startupError(e);
                }
            });
            return;
        }
        System.exit(cli(args));
    }

    /**
     * Klaida paleidžiant: įrašoma į {@code Braizytojas-klaida.txt} naudotojo aplanke ir, kol langas dar nerodomas,
     * parodoma pranešimu (kitaip programa užsidarytų be jokio paaiškinimo).
     */
    static void startupError(Throwable e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        String info = "Laikas: " + java.time.LocalDateTime.now() + "\nJava: " + System.getProperty("java.version")
                + " (" + System.getProperty("java.home") + ")\nOS: " + System.getProperty("os.name") + " "
                + System.getProperty("os.version") + " " + System.getProperty("os.arch") + "\nAplankas: "
                + System.getProperty("user.dir") + "\n\n" + sw;
        Path log = Path.of(System.getProperty("user.home"), "Braizytojas-klaida.txt");
        try {
            java.nio.file.Files.writeString(log, info, java.nio.charset.StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            log = null;
        }
        System.err.println(info);
        if (started) return;
        String msg = "Programos nepavyko paleisti:\n" + e + (log != null ? "\n\nIšsami informacija įrašyta į failą:\n" + log : "")
                + "\n\nPatarimas: išarchyvuokite programą į aplanką be lietuviškų raidžių kelyje,\npvz. C:\\Braizytojas, "
                + "ir paleiskite iš naujo.";
        try {
            javax.swing.JOptionPane.showMessageDialog(null, msg, "Durų braižytojas – klaida",
                    javax.swing.JOptionPane.ERROR_MESSAGE);
        } catch (Throwable ignored) {
            // be grafinės aplinkos – lieka žurnalas ir klaidų išvestis
        }
    }

    /** Eksportas komandinėje eilutėje; grąžina išėjimo kodą. */
    static int cli(String[] args) throws Exception {
        Order order = new Order();
        int i = 0;
        if (!args[0].startsWith("--")) {
            ProjectFile.LoadedOrder loaded = ProjectFile.loadOrder(Path.of(args[0]));
            loaded.warnings().forEach(w -> System.err.println("Įspėjimas: " + w));
            order = loaded.order();
            lt.duru.braizytojas.check.HingeRule.applyAll(order);
            i = 1;
        }
        boolean errors = false;
        for (Order.Position pos : order.positions()) {
            for (Issue is : Validator.validate(pos.spec())) {
                System.err.println(pos.mark() + " – " + is.level().label + ": " + is.message());
                errors |= is.isError();
            }
        }
        DoorSpec spec = order.position(0).spec();
        SheetLayout.Layout layout = SheetLayout.build(spec);
        List<Sheet> orderSheets = OrderSheets.build(order);
        for (; i + 1 < args.length; i += 2) {
            Path out = Path.of(args[i + 1]);
            switch (args[i]) {
                case "--pdf" -> PdfExporter.export(OrderSheets.allSheets(order), "Užsakymas " + order.number(), out);
                case "--png-order" -> SimpleExporters.png(orderSheets.get(0), 150, out);
                case "--png-summary" -> SimpleExporters.png(orderSheets.stream()
                        .filter(q -> q.title().equals(OrderSheets.SUMMARY)).findFirst().orElseThrow(), 150, out);
                case "--dxf" -> DxfExporter.export(order, layout.scale(), out);
                case "--png" -> SimpleExporters.png(layout.drawing(), 150, out);
                case "--png2" -> SimpleExporters.png(layout.cutListView(), 150, out);
                case "--png3" -> SimpleExporters.png(layout.hardware(), 150, out);
                case "--csv" -> SimpleExporters.csv(order, out);
                case "--offer" -> PdfExporter.export(lt.duru.braizytojas.views.PriceSheets.offer(order),
                        "Komercinis pasiūlymas " + order.number(), out);
                case "--png-offer" -> SimpleExporters.png(lt.duru.braizytojas.views.PriceSheets.offer(order).get(0), 150, out);
                default -> {
                    System.err.println("Nežinomas argumentas: " + args[i]);
                    return 2;
                }
            }
            System.out.println("Sukurta: " + out.toAbsolutePath());
        }
        return errors ? 1 : 0;
    }

}
