package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.HIDDEN;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.drawing.Prim.Xf;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.util.Fmt;

/**
 * 3 lapas (A4, stačias): furnitūros išdėstymas – varčios kraštas vyrių pusėje su vyrių padėtimis,
 * spynos ir rankenos zona stambiu masteliu su gamybai reikalingais matmenimis ir furnitūros specifikacija.
 */
final class HardwareSheet {
    static final int[] EDGE_SCALES = {10, 15, 20, 25, 30};
    static final double[] LOCK_SCALES = {2.5, 4, 5, 10};

    private HardwareSheet() {
    }

    static Sheet build(DoorSpec s, List<Item> items, int sheetNo, int sheets) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing paper = new Drawing(1);
        List<Prim> prims = new ArrayList<>();
        double x0 = SheetLayout.FRAME_L, w = 185;
        paper.rect(SheetLayout.FRAME_L, SheetLayout.FRAME_B, 205 - SheetLayout.FRAME_L,
                SheetLayout.FRAME_T - SheetLayout.FRAME_B, LineStyle.FRAME);
        paper.rect(1, 1, Sheet.A4_W - 2, Sheet.A4_H - 2, THIN);
        paper.text(x0 + w / 2, 280, SheetLayout.TITLE_H, "FURNITŪROS IŠDĖSTYMAS", Align.CENTER, 0, true);
        paper.text(x0 + w / 2, 273, 3, SheetLayout.fit("Projektas: " + s.info(Info.PROJECT), w - 4, 3), Align.CENTER);
        SheetLayout.sheetHeader(paper, s, SheetLayout.A4_FRAME_R, SheetLayout.FRAME_T, sheetNo, sheets);

        // Apačioje: furnitūros specifikacija
        double tableTop = table(paper, s, g, items, x0, SheetLayout.FRAME_B + 5, w);

        // Kairėje: varčios kraštas vyrių pusėje
        double viewTop = 262, viewBottom = tableTop + 14;
        int ke = EDGE_SCALES[EDGE_SCALES.length - 1];
        Drawing edge = null;
        for (int k : EDGE_SCALES) {
            edge = hingeEdge(s, g, k);
            ke = k;
            if (edge.bounds().height() / k <= viewTop - viewBottom - 8) break;
        }
        Bounds eb = edge.bounds();
        double ecx = x0 + 35;
        prims.addAll(edge.transformed(new Xf(ke, ecx - (eb.minX + eb.maxX) / 2 / ke, viewTop - 8 - eb.maxY / ke)));
        paper.text(ecx, viewTop, 3.5, "VYRIŲ PUSĖ  M 1:" + ke, Align.CENTER, 0, true);

        // Dvivėrės: pasyviosios varčios susitikimo kraštas su špingaletais – šalia vyrių pusės, tuo pačiu masteliu
        double boxX0 = x0 + 75, boxX1 = x0 + w - 2;
        if (s.doubleDoor()) {
            Drawing bolts = boltEdge(s, ke);
            Bounds bb = bolts.bounds();
            double bcx = x0 + 92;
            prims.addAll(bolts.transformed(new Xf(ke, bcx - (bb.minX + bb.maxX) / 2 / ke, viewTop - 8 - bb.maxY / ke)));
            paper.text(bcx, viewTop, 3.5, "PASYVIOJI  M 1:" + ke, Align.CENTER, 0, true);
            boxX0 = x0 + 120;
        }

        // Dešinėje: spynos ir rankenos zona
        double kl = LOCK_SCALES[LOCK_SCALES.length - 1];
        Drawing lock = null;
        for (double k : LOCK_SCALES) {
            lock = lockZone(s, g, k);
            kl = k;
            Bounds b = lock.bounds();
            if (b.width() / k <= boxX1 - boxX0 && b.height() / k <= viewTop - viewBottom - 8) break;
        }
        Bounds lb = lock.bounds();
        double lcx = (boxX0 + boxX1) / 2;
        prims.addAll(lock.transformed(new Xf(kl, lcx - (lb.minX + lb.maxX) / 2 / kl, viewTop - 8 - lb.maxY / kl)));
        paper.text(lcx, viewTop, 3.5, (s.doubleDoor() ? "SPYNOS ZONA  M 1:" : "SPYNOS IR RANKENOS ZONA  M 1:") + Fmt.mm(kl),
                Align.CENTER, 0, true);

        prims.addAll(paper.prims());
        return new Sheet("Furnitūra", Sheet.A4_W, Sheet.A4_H, prims);
    }

    /** Varčios kraštas iš vyrių pusės: vyrių padėčių matmenų grandinė nuo grindų iki varčios viršaus. */
    static Drawing hingeEdge(DoorSpec s, DoorGeometry g, int k) {
        Drawing d = new Drawing(k);
        double t = g.leafT();
        double bottom = g.leafBottom(), top = g.leafTop();
        d.rect(0, bottom, t, g.leafH(), CONTOUR);
        d.line(-d.paper(8), 0, t + d.paper(8), 0, CONTOUR);
        d.hatch(-d.paper(8), -d.paper(1.5), t + d.paper(16), d.paper(1.5), 1, 45);
        double len = g.hingeLen();
        List<Double> chain = new ArrayList<>();
        // Furnitūros lapo matmenys – tik peržiūrai (keičiami parametruose ir braižymo lange)
        chain.add(0.0);
        chain.add(bottom);
        for (double c : g.hingeCenters()) {
            double y0 = c - len / 2;
            if (s.hingeType().visible) {
                d.rect(-6, y0, t * 0.55 + 6, len, THIN);
            } else {
                d.rect(t * 0.2, y0, t * 0.6, len, HIDDEN);
            }
            d.line(-d.paper(3), c, t + d.paper(3), c, LineStyle.CENTER);
            chain.add(y0);
            chain.add(y0 + len);
        }
        chain.add(top);
        double xd = t + d.paper(10);
        for (int i = 0; i + 1 < chain.size(); i++) {
            d.dimV(t, chain.get(i), t, chain.get(i + 1), xd, null);
        }
        d.dimV(t, bottom, t, top, xd + d.paper(9), null);
        d.text(t / 2, bottom - d.paper(9), 2.5, "grindys", Align.CENTER);
        return d;
    }

    /**
     * Pasyviosios varčios susitikimo kraštas: įleidžiami špingaletai viršuje ir apačioje (strypai – į staktą ir
     * grindis) ir spynos priešplokštė; matmenų grandinė nuo grindų.
     */
    static Drawing boltEdge(DoorSpec s, int k) {
        DoorGeometry g = DoorGeometry.of(s.main().otherLeaf()), a = DoorGeometry.of(s.main());
        Drawing d = new Drawing(k);
        double t = g.leafT(), bottom = g.leafBottom(), top = g.meetTop();
        double bl = HardwareSymbols.BOLT_LEN, bw = HardwareSymbols.BOLT_W, th = HardwareSymbols.BOLT_THROW;
        d.rect(0, bottom, t, top - bottom, CONTOUR);
        // Falcas per pusę storio – kraštas pakopa (rodoma linija per vidurį)
        d.line(t / 2, bottom, t / 2, top, THIN);
        d.line(-d.paper(8), 0, t + d.paper(8), 0, CONTOUR);
        d.hatch(-d.paper(8), -d.paper(1.5), t + d.paper(16), d.paper(1.5), 1, 45);
        double bx = (t - bw) / 2;
        d.rect(bx, top - bl, bw, bl, THIN);
        d.rect(bx, bottom, bw, bl, THIN);
        d.line(t / 2, top, t / 2, top + th, CONTOUR);
        d.line(t / 2, bottom, t / 2, bottom - th, CONTOUR);
        Rect body = a.lockBody();
        double s0 = body.y() - 25, s1 = body.top() + 25;
        d.rect(t * 0.2, s0, t * 0.6, s1 - s0, THIN);
        List<Double> chain = List.of(0.0, bottom, bottom + bl, s0, s1, top - bl, top);
        double xd = t + d.paper(10);
        for (int i = 0; i + 1 < chain.size(); i++) d.dimV(t, chain.get(i), t, chain.get(i + 1), xd, null);
        d.text(t / 2, bottom - d.paper(9), 2.5, "špingaletai", Align.CENTER);
        return d;
    }

    /** Rankenos, cilindro ir spynos korpuso zona su matmenimis. */
    static Drawing lockZone(DoorSpec s, DoorGeometry g, double k) {
        Drawing base = new Drawing(k);
        double p = g.profile();
        double w = g.frameW();
        // Varčia, rėmo statramstis, staktos briaunos
        base.outline(g.leafOutline(), CONTOUR, false);
        LeafFrame.draw(base, s, g, THIN);
        if (s.freeDesign()) FrontView.design(base, s, g.leafLeft(), g.leafBottom());
        for (double x : new double[] {0, p, w - p, w}) base.line(x, 0, x, g.frameH(), x == 0 || x == w ? CONTOUR : THIN);
        HardwareSymbols.handleAndLock(base, s, g, true);
        if (g.pair()) {
            // Dvivėrės: pasyvioji varčia su priešplokšte (ir netikra rankena)
            DoorSpec os = s.main().otherLeaf();
            DoorGeometry og = DoorGeometry.of(os);
            base.outline(og.visibleOutline(), CONTOUR, false);
            base.line(og.handleEdgeX(), og.leafBottom(), og.handleEdgeX(), og.meetTop(), HIDDEN);
            LeafFrame.draw(base, os, og, THIN);
            HardwareSymbols.passiveHardware(base, os, og, g);
        }

        Rect body = g.lockBody();
        double edge = g.handleEdgeX();
        boolean right = g.hingeLeft(); // rankenos kraštas dešinėje
        double reach = Math.max(HardwareSymbols.LEVER_LEN, body.w()) + 40;
        double xmin = right ? edge - reach : g.pair() ? edge - reach : -15;
        double xmax = right ? g.pair() ? edge + reach : w + 15 : edge + reach;
        double ymin = body.y() - 50, ymax = body.top() + 50;
        Drawing d = base.clip(xmin, ymin, xmax, ymax);
        d.rect(xmin, ymin, xmax - xmin, ymax - ymin, THIN);

        // Matmenys
        double hx = g.handleX(), hy = g.handleY(), ly = g.lockY();
        double tier = d.paper(7);
        d.dimH(edge, hy, hx, hy, ymax + tier, null);
        d.dimH(body.x(), body.top(), body.right(), body.top(), ymax + tier * 2, null);
        double side = right ? xmin - tier : xmax + tier;
        double side2 = right ? xmin - tier * 2 : xmax + tier * 2;
        double fx = right ? body.x() : body.right();
        if (s.lockType().hasCylinder()) d.dimV(hx, ly, hx, hy, side, null);
        d.dimV(fx, body.y(), fx, body.top(), side2, null);
        d.text((xmin + xmax) / 2, ymin - d.paper(6), 2.5,
                "Rankenos ašis – " + Fmt.mm(hy) + " mm nuo grindų", Align.CENTER);
        if (s.lockType().hasCylinder()) {
            d.text((xmin + xmax) / 2, ymin - d.paper(10), 2.5,
                    "Cilindro (rakto) ašis – " + Fmt.mm(ly) + " mm nuo grindų", Align.CENTER);
        }
        return d;
    }

    /** Furnitūros specifikacija ir apkrovos patikra; grąžina viršutinę ribą. */
    static double table(Drawing d, DoorSpec s, DoorGeometry g, List<Item> items, double x0, double y0, double w) {
        List<String> summary = new ArrayList<>();
        for (DoorSpec ls : s.leafSpecs()) {
            DoorGeometry lg = DoorGeometry.of(ls);
            String who = !lg.pair() ? "Varčios" : lg.passive() ? "Pasyviosios varčios" : "Aktyviosios varčios";
            summary.add(who + " masė apytiksliai " + Fmt.mm(Math.round(lg.leafMassKg())) + " kg; " + s.hingeCount()
                    + " vyrių leistina apkrova " + Fmt.mm(lg.hingeCapacityKg()) + " kg"
                    + (lg.leafMassKg() <= lg.hingeCapacityKg() ? " – pakanka." : " – NEPAKANKA."));
        }
        summary.add("Vyriai: " + Fmt.lowerFirst(s.hingeType().label) + ", " + Fmt.mm(g.hingeLen()) + " mm; spyna: "
                + Fmt.lowerFirst(s.lockType().label) + "; rankena: " + Fmt.lowerFirst(s.handleType().label) + ".");
        summary.add("Furnitūros apdaila: " + s.info(Info.FITTINGS_FINISH) + ".");
        double y = y0;
        for (int i = summary.size() - 1; i >= 0; i--) {
            d.text(x0 + 1, y, 2.5, SheetLayout.fit(summary.get(i), w - 2, 2.5), Align.LEFT);
            y += 4.2;
        }
        y += 2;

        List<Item> hw = items.stream().filter(i -> i.kind() == lt.duru.braizytojas.cutlist.CutList.Kind.HARDWARE).toList();
        double[] cols = {10, 78, 14, 83};
        String[] head = {"Poz.", "Furnitūra", "Kiekis", "Pastaba"};
        double rowH = 5.5, headH = 7;
        double top = y + headH + rowH * hw.size();
        d.rect(x0, y, w, top - y, CONTOUR);
        d.line(x0, top - headH, x0 + w, top - headH, CONTOUR);
        double x = x0;
        for (int c = 0; c < cols.length; c++) {
            d.text(x + cols[c] / 2, top - headH + 2.3, SheetLayout.SMALL_H, head[c], Align.CENTER, 0, true);
            x += cols[c];
            if (c < cols.length - 1) d.line(x, y, x, top, CONTOUR);
        }
        for (int i = 0; i < hw.size(); i++) {
            Item it = hw.get(i);
            double yb = top - headH - rowH * (i + 1);
            if (i > 0) d.line(x0, yb + rowH, x0 + w, yb + rowH, THIN);
            String[] cells = {String.valueOf(it.pos()), it.name(), String.valueOf(it.qty()), it.note()};
            x = x0;
            for (int c = 0; c < cols.length; c++) {
                boolean center = c == 0 || c == 2;
                String txt = SheetLayout.fit(cells[c], cols[c] - 2, SheetLayout.SMALL_H);
                d.text(center ? x + cols[c] / 2 : x + 1, yb + 1.7, SheetLayout.SMALL_H, txt, center ? Align.CENTER : Align.LEFT);
                x += cols[c];
            }
        }
        d.text(x0, top + 2, 3.5, "FURNITŪROS SPECIFIKACIJA", Align.LEFT, 0, true);
        return top + 6;
    }
}
