package lt.duru.braizytojas.model;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeSide;

/**
 * Iš specifikacijos apskaičiuoti durų matmenys (mm).
 *
 * <p>Priekinio vaizdo koordinatės: x – nuo kairiojo staktos išorinio krašto, y – nuo grindų aukštyn.
 * Pjūvio koordinatės: x – tas pats, y – per sienos storį nuo priekinės (žiūrovo) plokštumos.
 *
 * <p>Individualios durys gaminamos pagal išmatuotą angą: stakta statoma tiesiai į angą (be montavimo tarpo),
 * varčia = staktos anga minus tarpai tarp varčios ir staktos.
 */
public record DoorGeometry(
        double openingW, double openingH,
        double frameW, double frameH, double profile, double depth,
        double stopW, double stopT,
        double leafW, double leafH, double leafT,
        double leafLeft, double leafRight, double leafBottom, double leafTop,
        double gapSide, double gapTop, double gapFloor,
        boolean hingeLeft, boolean reverse,
        List<Double> hingeCenters, double handleX, double handleY, double lockY,
        double leafFrontY, double stopFrontY, double pivotX, double pivotY,
        double clearWidth, double stopOverlap,
        List<Rect> panels, Rect glass,
        double hingeLen, double backset, Rect lockBody, double leafMassKg, double hingeCapacityKg,
        double lap, double lipT,
        double archRise, double archCx, double archCy, double archR, double leafApex,
        Outline frameOutline, Outline leafOutline, boolean custom, Outline opening,
        boolean pair, boolean passive, double visLeft, double visRight) {

    /** Spynos korpuso plotis už ašies (iki galinės sienelės), mm. */
    public static final double LOCK_BODY_EXTRA = 25;
    /** Korpuso išsikišimas virš rankenos ir žemiau cilindro, mm. */
    public static final double LOCK_BODY_MARGIN = 60;
    /** Apytikslis medžiagų tankis, kg/m³: aklinos (korinis užpildas) ir rėminės varčios, stiklo. */
    static final double DENSITY_HOLLOW = 420, DENSITY_FRAMED = 520, DENSITY_GLASS = 2500;
    static final double GLASS_T = 4;

    /** Stačiakampis (x, y – kairysis apatinis kampas). */
    public record Rect(double x, double y, double w, double h) {
        public double right() {
            return x + w;
        }

        public double top() {
            return y + h;
        }
    }

    /** Kiek apvadas visada užeina ant staktos nuo jos krašto sienos pusėje, mm. */
    public static final double ARCH_ON_FRAME = 20;

    /**
     * Apvado atitraukimas nuo staktos vidinio krašto (abiejose pusėse vienodas): apvadas visada užeina
     * {@link #ARCH_ON_FRAME} mm ant staktos nuo jos krašto sienos pusėje.
     */
    public static double archReveal(DoorSpec s) {
        return Math.max(0, s.get(Param.PROFILE) - ARCH_ON_FRAME);
    }

    /** Apvado atitraukimas varčios pusėje – {@link #archReveal}. */
    public static double leafSideReveal(DoorSpec s) {
        return archReveal(s);
    }

    /** Vidurinio skersinio centras nuo grindų: nurodytas parametru arba (0) – rankenos aukštyje. */
    public static double midRailY(DoorSpec s, double handleY) {
        double v = s.get(Param.MID_RAIL_Y);
        return v > 0 ? v : handleY;
    }

    public static DoorGeometry of(DoorSpec s) {
        double p = s.get(Param.PROFILE);
        double gs = s.get(Param.GAP_SIDE);
        double gt = s.get(Param.GAP_TOP);
        // Varčios apačia: tarpas iki grindų arba (medinis slenkstis) – slenksčio aukštis ir tarpas virš jo;
        // su išlaida tarpas skaičiuojamas nuo nufrezuoto paviršiaus
        double gf = s.threshold().wood()
                ? s.get(Param.THRESHOLD_H) - (s.threshold().rebated() ? s.get(Param.THRESHOLD_REBATE) : 0)
                        + s.get(Param.THRESHOLD_GAP)
                : s.get(Param.GAP_FLOOR);
        double t = s.get(Param.LEAF_T);
        double d = s.get(Param.WALL);
        double stopW = s.get(Param.STOP_W);
        // Užlaida ant staktos: varčia (be užlaidos) įeina į staktos falcą, už jos – tarpas tarpinei
        boolean falc = s.falc();
        double fw = s.get(Param.FALC_W), seal = s.get(Param.SEAL_GAP);
        double lipTf = s.get(Param.LIP_T);
        // Išlaida (atrama) išfrezuota staktoje: nuo jos paviršiaus prie varčios iki staktos galo
        // Staktos falcas, įeinantis į varčią: atrama – pats falcas staktos priekyje
        boolean jambLip = s.jambLip();
        double lipW = s.get(Param.JAMB_LIP_W), lipD = s.get(Param.JAMB_LIP_T);
        double stopT = jambLip ? lipD : falc ? d - (t - lipTf + seal) : d - t - seal; // už varčios – tarpas tarpinei

        double frameW = s.get(Param.OPENING_W);
        double frameH = s.get(Param.OPENING_H);
        // Lygi varčia telpa staktos angoje su tarpais; užlaidinė – užeina ant staktos per užlaidą
        // (tarpai tada lieka užlaidos viduje ir varčios matmenų nekeičia).
        double lap = falc ? s.get(Param.LEAF_LAP) : 0;
        double lipT = falc ? s.get(Param.LIP_T) : 0;

        // Staktos išorinis kontūras (= anga): laisvas, arkinis arba stačiakampis.
        // Arkinės durys: visi lankai koncentriški, centras po staktos išorinio lanko viršūne.
        boolean custom = s.contour() != null;
        double rise = custom ? 0 : Math.min(s.get(Param.ARCH_RISE), frameW / 2);
        double archR = 0, archCx = frameW / 2, archCy = frameH;
        Outline frameOut;
        if (custom) {
            frameOut = s.contour();
            frameW = frameOut.vertex(1).x() - frameOut.vertex(0).x();
            frameH = frameOut.bounds()[3];
        } else if (rise > 0) {
            archR = (frameW * frameW / 4 + rise * rise) / (2 * rise);
            archCy = frameH - archR;
            frameOut = Outline.arch(frameW, frameH, rise);
        } else {
            frameOut = Outline.rect(frameW, frameH);
        }
        // Varčia: šonai – profilis ir šoninis tarpas, kitos kraštinės – viršutinis tarpas.
        Outline leafOut = frameOut.offset(i -> i == 0 ? gf
                : falc ? (frameOut.seg(i).vertical() ? p - fw + gs - lap : p - fw + gt - lap)
                : frameOut.seg(i).vertical() ? p + gs : p + gt);
        double leafLeft = leafOut.vertex(0).x(), leafRight = leafOut.vertex(1).x();
        double leafBottom = gf;
        double leafTop = Math.min(leafOut.vertex(2).y(), leafOut.vertex(-1).y());
        double leafApex = leafOut.bounds()[3];

        boolean hingeLeft = s.hingeSide() == HingeSide.KAIRINES;
        // Dvivėrės: aktyvioji varčia – vyrių pusėje, pasyvioji – kitoje; susitikimo kraštuose falcas per pusę storio,
        // aktyviosios užlaida (varstymo pusėje) dengia pasyviosios kraštą
        boolean pair = s.doubleDoor(), passive = pair && s.passiveRole();
        double visLeft = leafLeft, visRight = leafRight, spanL = leafLeft, spanR = leafRight;
        if (pair) {
            double[] r = leafRanges(s, leafLeft, leafRight, hingeLeft);
            leafLeft = passive ? r[2] : r[0];
            leafRight = passive ? r[3] : r[1];
            visLeft = passive ? r[4] : leafLeft;
            visRight = passive ? r[5] : leafRight;
            if (passive) hingeLeft = !hingeLeft;
            // Kiekviena varčia – bendros varčios kontūro dalis (po arka – su savo lanko dalimi)
            leafOut = leafOut.clipX(leafLeft, leafRight);
            leafTop = Math.min(leafOut.vertex(2).y(), leafOut.vertex(-1).y());
            leafApex = leafOut.bounds()[3];
        }
        double leafW = leafRight - leafLeft;
        double leafH = leafTop - leafBottom;
        boolean reverse = false; // varstymas visada standartinis

        // Vyrių centrai: viršutinis ir apatinis pagal atstumus nuo varčios kraštų, kiti – tolygiai tarp jų.
        int n = s.hingeCount();
        double hingeLen = s.get(Param.HINGE_LEN);
        double top = leafTop - s.get(Param.HINGE_TOP) - hingeLen / 2;
        double bottom = leafBottom + s.get(Param.HINGE_BOTTOM) + hingeLen / 2;
        List<Double> hinges = new ArrayList<>();
        if (!s.hingeHeights().isEmpty()) {
            // Kiekvienas vyris savo aukštyje
            for (double h : s.hingeHeights()) hinges.add(leafBottom + h + hingeLen / 2);
        } else {
            hinges.add(bottom);
            for (int i = 1; i < n - 1; i++) hinges.add(bottom + (top - bottom) * i / (n - 1));
            hinges.add(top);
        }

        double backset = s.get(Param.LOCK_BACKSET);
        double handleX = hingeLeft ? visRight - backset : visLeft + backset;
        double handleY = s.get(Param.HANDLE_H);
        boolean cylinder = s.lockType().hasCylinder();
        // Cilindras po rankena arba (pasirinkus „spyna viršuje“) virš jos; rankenos aukštis nekinta
        double lockY = !cylinder ? handleY
                : s.handleType().lockAbove ? handleY + s.get(Param.LOCK_OFFSET) : handleY - s.get(Param.LOCK_OFFSET);
        double bodyW = backset + LOCK_BODY_EXTRA;
        double bodyTop = Math.max(lockY, handleY) + LOCK_BODY_MARGIN;
        double bodyBottom = Math.min(lockY, handleY) - LOCK_BODY_MARGIN;
        Rect lockBody = new Rect(hingeLeft ? leafRight - bodyW : leafLeft, bodyBottom, bodyW, bodyTop - bodyBottom);

        // Pjūvyje varčia lygi su staktos plokštuma varstymo pusėje, išlaida – už varčios.
        // Užlaida ant staktos išsikiša prieš staktos plokštumą per užlaidos storį
        // Staktos falcui varčia ir falcas – priešingoje varstymui pusėje (falcas – atrama, varčia atsidaro nuo jo)
        double leafFrontY = falc ? (reverse ? d - t + lipT : -lipT) : jambLip ? (reverse ? 0 : d - t) : reverse ? d - t : 0;
        double stopFrontY = jambLip ? (reverse ? 0 : d - lipD) : reverse ? 0 : falc ? t - lipT + seal : t + seal;
        double pivotX = hingeLeft ? leafLeft : leafRight;
        double pivotY = falc ? (reverse ? d + lipT : -lipT) : jambLip ? (reverse ? t : d - t) : reverse ? d : 0;

        // Laisvas praėjimas, kai varčia atidaryta 90°: nuo atidarytos varčios iki priešingos išlaidos.
        // Laisvas praėjimas, kai varčia atidaryta 90°: nuo atidarytos varčios (ji sukasi apie savo kraštą)
        // arba išlaidos vyrių pusėje iki priešingos staktos (išlaidos).
        double sw = falc ? 0 : jambLip ? lipW : stopW;
        double hingeObstacle = Math.max(p + sw, spanL + t);
        // Dvivėrėse – kai atidarytos abi varčios (kiekviena sukasi apie savo kraštą)
        double clearWidth = pair ? frameW - 2 * hingeObstacle : frameW - p - sw - hingeObstacle;

        double stile = s.get(Param.STILE_W);
        double midY = midRailY(s, handleY);
        double midTop = midY + s.get(Param.MID_RAIL) / 2;
        double midBottom = midY - s.get(Param.MID_RAIL) / 2;
        double upperTop = leafTop - s.get(Param.TOP_RAIL);
        double lowerBottom = leafBottom + s.get(Param.BOTTOM_RAIL);
        double innerX = leafLeft + stile;
        double innerW = leafW - 2 * stile;
        List<Rect> panels = new ArrayList<>();
        Rect glass = null;
        if (s.construction() == Construction.REMINE && s.panelCount() == 1) {
            panels.add(new Rect(innerX, lowerBottom, innerW, upperTop - lowerBottom));
        } else if (s.construction() == Construction.REMINE) {
            panels.add(new Rect(innerX, lowerBottom, innerW, midBottom - lowerBottom));
            panels.add(new Rect(innerX, midTop, innerW, upperTop - midTop));
        } else if (s.construction() == Construction.ISTIKLINTA) {
            glass = new Rect(innerX, midTop, innerW, upperTop - midTop);
        }

        // Apytikslė varčios masė vyrių apkrovai įvertinti.
        double areaM2 = leafOut.area() / 1e6;
        double mass;
        if (s.freeDesign()) {
            double glassM2 = s.design().stream().filter(e -> e.kind() == DesignElement.Kind.GLASS)
                    .mapToDouble(DesignElement::areaM2).sum();
            mass = (areaM2 - glassM2) * t / 1000 * DENSITY_FRAMED + glassM2 * GLASS_T / 1000 * DENSITY_GLASS;
        } else if (glass != null) {
            double glassM2 = glass.w() * glass.h() / 1e6;
            mass = (areaM2 - glassM2) * t / 1000 * DENSITY_FRAMED + glassM2 * GLASS_T / 1000 * DENSITY_GLASS;
        } else {
            mass = areaM2 * t / 1000 * (s.construction() == Construction.AKLINA ? DENSITY_HOLLOW : DENSITY_FRAMED);
        }
        double capacity = n * s.hingeType().capacityKg;

        return new DoorGeometry(
                s.get(Param.OPENING_W), s.get(Param.OPENING_H),
                frameW, frameH, p, d, stopW, stopT,
                leafW, leafH, t, leafLeft, leafRight, leafBottom, leafTop,
                gs, gt, gf, hingeLeft, reverse,
                List.copyOf(hinges), handleX, handleY, lockY,
                leafFrontY, stopFrontY, pivotX, pivotY,
                clearWidth, falc ? fw - gs : jambLip ? lipW - gs : stopW - gs, List.copyOf(panels), glass,
                hingeLen, backset, lockBody, mass, capacity, lap, lipT,
                rise, archCx, archCy, archR, leafApex, frameOut, leafOut, custom,
                frameOut, pair, passive, visLeft, visRight);
    }

    /** Mažiausias bet kurios dvivėrių durų varčios matomas plotis skaičiavimuose, mm (gamybai – žr. patikrą). */
    private static final double MIN_PAIR_LEAF = 100;

    /**
     * Dvivėrių durų varčių ribos x kryptimi: {aktyviosios kairė, dešinė, pasyviosios kairė, dešinė, pasyviosios matomos
     * dalies kairė, dešinė}. {@code left}..{@code right} – abiejų varčių plotas (kaip viengubos varčios),
     * {@code activeLeft} – aktyvioji varčia kairėje.
     *
     * <p>Aktyviosios plotis – parametras (0 – abi matomos dalys lygios). Pasyviosios kraštas įeina po aktyviosios
     * užlaida per falco gylį ({@link Param#LEAF_LAP}) minus tarpą tarp varčių.
     */
    public static double[] leafRanges(DoorSpec s, double left, double right, boolean activeLeft) {
        double gap = s.get(Param.LEAF_GAP), lap = s.get(Param.LEAF_LAP);
        double span = right - left;
        double wa = s.get(Param.ACTIVE_LEAF_W) > 0 ? s.get(Param.ACTIVE_LEAF_W) : (span - gap) / 2;
        // Abiem varčioms visada lieka bent šiek tiek vietos – per platų dydį praneša patikra, o ne sugriūva skaičiavimas
        double least = Math.min(MIN_PAIR_LEAF, (span - gap) / 2);
        wa = Math.max(least, Math.min(span - gap - least, wa));
        if (activeLeft) {
            double m = left + wa;
            return new double[] {left, m, m - lap + gap, right, m + gap, right};
        }
        double m = right - wa;
        return new double[] {m, right, left, m + lap - gap, left, m - gap};
    }

    /** Matoma varčios dalis (dvivėrėse – be dalies po kitos varčios užlaida). */
    public Outline visibleOutline() {
        return pair && visRight - visLeft < leafOutline.width() - 1e-6 ? leafOutline.clipX(visLeft, visRight) : leafOutline;
    }

    /** Varčios viršaus aukštis ties {@code x} (nestačiakampėse – pagal kontūrą). */
    public double topAt(double x) {
        java.awt.geom.Area a = new java.awt.geom.Area(leafOutline.path());
        a.intersect(new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(x - 0.5, -1e5, 1, 2e5)));
        return a.isEmpty() ? leafTop : a.getBounds2D().getMaxY();
    }

    /** Dvivėrėse – varčios susitikimo krašto viršus (po arka gali būti aukštesnis už vyrių pusės šoną). */
    public double meetTop() {
        double m = handleEdgeX(), in = hingeLeft ? -1 : 1;
        return topAt(m + in * 1);
    }

    /** Matomos (neuždengtos kitos varčios užlaida) varčios dalies plotis. */
    public double visibleW() {
        return visRight - visLeft;
    }

    /** Falco gylis varčių susitikimo krašte (aktyviosios užlaida dengia pasyviąją). */
    public static double meetingLap(DoorSpec s) {
        return s.get(Param.LEAF_LAP);
    }

    /** Ar durys nestačiakampės (arkinės arba laisvo kontūro). */
    public boolean shaped() {
        return !frameOutline.isRect();
    }

    /** Kontūras, lygiagretus staktos išoriniam, pastumtas į vidų per {@code d} (apačia lieka grindyse). */
    public Outline frameOffset(double d) {
        return frameOutline.offset(d, 0);
    }

    /** Sienos angos kontūras. */
    public Outline openingOutline() {
        return opening;
    }

    /** Varčios kontūras varčios koordinatėmis (nuo apatinio kairiojo kampo). */
    public Outline leafLocal() {
        return leafOutline.translated(-leafLeft, -leafBottom);
    }

    public boolean arched() {
        return archRise > 0;
    }

    /** Visas varčios aukštis (arkinėje – iki viršūnės). */
    public double leafFullH() {
        return leafApex - leafBottom;
    }

    /** Staktos išorinio kontūro aukštis šonuose (nestačiakampėse – iki žemesniojo šono viršaus). */
    public double frameSideH() {
        return Math.min(frameOutline.vertex(2).y(), frameOutline.vertex(-1).y());
    }

    /** Varčios krašto x koordinatė vyrių pusėje. */
    public double hingeEdgeX() {
        return hingeLeft ? leafLeft : leafRight;
    }

    /** Varčios krašto x koordinatė rankenos pusėje. */
    public double handleEdgeX() {
        return hingeLeft ? leafRight : leafLeft;
    }
}
