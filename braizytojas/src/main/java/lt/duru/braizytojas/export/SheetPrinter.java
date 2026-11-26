package lt.duru.braizytojas.export;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.Book;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.util.List;

import lt.duru.braizytojas.drawing.Sheet;

/**
 * Lapų spausdinimas. Kiekvienas lapas spausdinamas atskirame puslapyje su tinkama orientacija ir
 * pritaikomas spausdintuvo popieriaus spausdinamai sričiai, išlaikant proporcijas.
 */
public final class SheetPrinter {
    private SheetPrinter() {
    }

    /** Puslapio vaizdas: lapas sumažinamas (ar padidinamas), kad tilptų spausdinamoje srityje. */
    public static Printable printable(Sheet sheet) {
        return (Graphics graphics, PageFormat pf, int pageIndex) -> {
            Graphics2D g = (Graphics2D) graphics;
            double fit = Math.min(pf.getImageableWidth() / sheet.width(), pf.getImageableHeight() / sheet.height());
            double ox = pf.getImageableX() + (pf.getImageableWidth() - sheet.width() * fit) / 2;
            double oy = pf.getImageableY() + (pf.getImageableHeight() - sheet.height() * fit) / 2;
            SheetPainter.paint(g, sheet, fit, ox, oy, 0);
            return Printable.PAGE_EXISTS;
        };
    }

    /** Spaudinių knyga: lapai iš eilės, kiekvienas su savo orientacija. */
    public static Book book(PrinterJob job, List<Sheet> sheets) {
        Book book = new Book();
        for (Sheet s : sheets) {
            PageFormat pf = job.defaultPage();
            pf.setOrientation(s.landscape() ? PageFormat.LANDSCAPE : PageFormat.PORTRAIT);
            book.append(printable(s), pf);
        }
        return book;
    }

    /**
     * Atidaro spausdinimo dialogą ir spausdina.
     *
     * @return {@code false}, jei naudotojas atšaukė
     */
    public static boolean print(List<Sheet> sheets, String jobName) throws PrinterException {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(jobName);
        job.setPageable(book(job, sheets));
        if (!job.printDialog()) return false;
        job.print();
        return true;
    }

    /** Kiek kartų lapas sumažinamas atspausdinus (1 – tikru dydžiu). */
    public static double fitFactor(Sheet sheet, PageFormat pf) {
        return Math.min(pf.getImageableWidth() / sheet.width(), pf.getImageableHeight() / sheet.height())
                / (72 / 25.4);
    }
}
