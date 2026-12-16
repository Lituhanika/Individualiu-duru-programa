package lt.duru.braizytojas.io;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Order.Rate;
import lt.duru.braizytojas.model.Param;

/**
 * Projekto failas (*.durys): tekstinis „raktas=reikšmė“ formatas UTF-8 koduote. Trūkstami ar neteisingi
 * raktai pakeičiami numatytosiomis reikšmėmis, o skaičiai apribojami leistinomis ribomis.
 *
 * <p>1 versija – vienos durys (raktai be priešdėlio). 2 versija – užsakymas: {@code order.*} raktai ir
 * pozicijos {@code door.N.*} (bendri visoms pozicijoms raktai – {@code door.all.*}). Įkeliant 1 versijos
 * failą sukuriamas užsakymas su viena pozicija VD1.
 */
public final class ProjectFile {
    public static final String EXTENSION = "durys";
    static final String FORMAT = "format";
    /** Visoms pozicijoms bendrų raktų priešdėlis (patogu rašant failą rankomis). */
    static final String ALL = "door.all.";

    private ProjectFile() {
    }

    /** Įkėlimo rezultatas su perspėjimais apie praleistas ar pataisytas reikšmes. */
    public record Loaded(DoorSpec spec, List<String> warnings) {
    }

    /** Užsakymo įkėlimo rezultatas. */
    public record LoadedOrder(Order order, List<String> warnings) {
    }

    /** Vienų durų failas (1 versija). */
    public static void save(DoorSpec s, Path file) throws IOException {
        Properties p = new Properties();
        p.setProperty(FORMAT, "1");
        put(p, "", s);
        store(p, file);
    }

    /** Pirmoji failo pozicija (tinka ir užsakymo failui). */
    public static Loaded load(Path file) throws IOException {
        LoadedOrder l = loadOrder(file);
        return new Loaded(l.order().position(0).spec(), l.warnings());
    }

    public static void saveOrder(Order o, Path file) throws IOException {
        Properties p = new Properties();
        p.setProperty(FORMAT, "2");
        p.setProperty("order.number", o.number());
        p.setProperty("order.deadline", o.deadline());
        p.setProperty("order.impregnant", o.impregnantName());
        p.setProperty("order.primer", o.primerName());
        for (Rate r : Rate.values()) p.setProperty(r.key(), String.valueOf(o.rate(r)));
        for (lt.duru.braizytojas.model.PriceItem it : lt.duru.braizytojas.model.PriceItem.values()) {
            p.setProperty(it.key(), String.valueOf(o.price(it)));
        }
        p.setProperty("offer.doors", o.offerDoors().name());
        p.setProperty("doors.count", String.valueOf(o.size()));
        for (int i = 0; i < o.size(); i++) {
            Position pos = o.position(i);
            String prefix = "door." + (i + 1) + ".";
            p.setProperty(prefix + "mark", pos.mark());
            p.setProperty(prefix + "qty", String.valueOf(pos.qty()));
            put(p, prefix, pos.spec());
        }
        store(p, file);
    }

    public static LoadedOrder loadOrder(Path file) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (java.nio.charset.CharacterCodingException | IllegalArgumentException e) {
            throw new IOException("Failas sugadintas arba tai ne durų projektas.", e);
        }
        if (!isProject(p)) throw new IOException("Tai ne durų projekto failas (jame nėra durų duomenų).");
        List<String> warnings = new ArrayList<>();
        String count = p.getProperty("doors.count");
        if (count == null) {
            return new LoadedOrder(Order.single(read(p, "", warnings)), warnings);
        }
        Order o = new Order();
        o.setNumber(p.getProperty("order.number", o.number()));
        o.setDeadline(p.getProperty("order.deadline", ""));
        o.setImpregnantName(p.getProperty("order.impregnant", o.impregnantName()));
        o.setPrimerName(p.getProperty("order.primer", o.primerName()));
        for (Rate r : Rate.values()) {
            String v = p.getProperty(r.key());
            if (v != null) o.setRate(r, number(v, r.defaultValue, r.label, warnings));
        }
        for (lt.duru.braizytojas.model.PriceItem it : lt.duru.braizytojas.model.PriceItem.values()) {
            String v = p.getProperty(it.key());
            if (v != null) o.setPrice(it, number(v, it.defaultValue, "Kainynas: " + it.label, warnings));
        }
        String od = p.getProperty("offer.doors");
        if (od != null) {
            try {
                // Ankstesnės versijos: BELOW – po pozicija, NONE – nerodyti
                String v = od.trim();
                o.setOfferDoors(v.equals("BELOW") ? Order.OfferDoors.AFTER
                        : v.equals("NONE") ? Order.OfferDoors.BESIDE : Order.OfferDoors.valueOf(v));
            } catch (IllegalArgumentException e) {
                warnings.add("Nežinomas pasiūlymo durų rodymo būdas „" + od + "“ – naudojama numatytoji reikšmė.");
            }
        }
        int n;
        try {
            n = Integer.parseInt(count.trim());
        } catch (NumberFormatException e) {
            n = 1;
            warnings.add("Neteisingas pozicijų skaičius „" + count + "“.");
        }
        if (n > MAX_POSITIONS) {
            warnings.add("Neteisingas pozicijų skaičius „" + count + "“ – įkelta " + MAX_POSITIONS + ".");
            n = MAX_POSITIONS;
        }
        o.clearPositions();
        for (int i = 1; i <= Math.max(1, n); i++) {
            String prefix = "door." + i + ".";
            String mark = p.getProperty(prefix + "mark", "VD" + i);
            int qty = (int) Math.round(number(p.getProperty(prefix + "qty", "1"), 1, mark + " kiekis", warnings));
            o.addPosition(new Position(mark, qty, read(merged(p, prefix), "", warnings)));
        }
        return new LoadedOrder(o, warnings);
    }

    /** Daugiausia pozicijų viename užsakyme (apsauga nuo sugadinto failo). */
    private static final int MAX_POSITIONS = 1000;

    /** Ar faile yra bent vienas projekto raktas (kitaip tai svetimas ar tuščias failas). */
    private static boolean isProject(Properties p) {
        java.util.Set<String> known = new java.util.HashSet<>(List.of("doors.count", FORMAT, "construction", "leaf_type", "design.count"));
        for (Param q : Param.values()) known.add(q.key());
        return p.stringPropertyNames().stream().anyMatch(k -> known.contains(k) || k.startsWith("door."));
    }

    /** Pozicijos raktai: pirmiausia bendri {@code door.all.*}, po to konkrečios pozicijos {@code door.N.*}. */
    private static Properties merged(Properties p, String prefix) {
        Properties m = new Properties();
        for (String k : p.stringPropertyNames()) {
            if (k.startsWith(ALL)) m.setProperty(k.substring(ALL.length()), p.getProperty(k));
        }
        for (String k : p.stringPropertyNames()) {
            if (k.startsWith(prefix)) m.setProperty(k.substring(prefix.length()), p.getProperty(k));
        }
        return m;
    }

    private static void store(Properties p, Path file) throws IOException {
        SafeFile.write(file, w -> p.store(w, "Duru braizytojo projektas"));
    }

    /**
     * Ankstesnis tipas „Užlaidinė (stakta su užlaida)“ pašalintas: tokios durys atidaromos kaip „užlaida ant staktos“
     * (falcas ir užlaida dabar fiksuoti – po 12 mm, staktos profilis lieka koks buvo).
     */
    static void migrateRebated(DoorSpec s) {
        s.setLeafType(LeafType.FALCINE);
    }

    private static void put(Properties p, String prefix, DoorSpec s) {
        s = s.main(); // dvivėrėse įrašoma aktyviosios varčios specifikacija, pasyvioji – „passive.“
        for (Param param : Param.values()) p.setProperty(prefix + param.key(), String.valueOf(s.get(param)));
        for (Info i : Info.values()) p.setProperty(prefix + i.key(), s.info(i));
        p.setProperty(prefix + "construction", s.construction().name());
        p.setProperty(prefix + "hinge_side", s.hingeSide().name());
        p.setProperty(prefix + "architraves", s.architraves().name());
        p.setProperty(prefix + "hinge_type", s.hingeType().name());
        p.setProperty(prefix + "handle_type", s.handleType().name());
        p.setProperty(prefix + "lock_type", s.lockType().name());
        p.setProperty(prefix + "leaf_type", s.leafType().name());
        p.setProperty(prefix + "threshold", s.threshold().name());
        if (s.background() != null) p.setProperty(prefix + "background", s.background().encode());
        p.setProperty(prefix + "joint_a", s.jointA().name());
        p.setProperty(prefix + "joint_b", s.jointB().name());
        p.setProperty(prefix + "design.count", String.valueOf(s.design().size()));
        for (int i = 0; i < s.design().size(); i++) {
            p.setProperty(prefix + "design." + (i + 1), s.design().get(i).encode());
        }
        if (s.contour() != null) p.setProperty(prefix + "contour", s.contour().encode());
        if (s.designFrame()) p.setProperty(prefix + "design_frame", "taip");
        if (!s.windows().isEmpty()) {
            p.setProperty(prefix + "window.count", String.valueOf(s.windows().size()));
            for (int i = 0; i < s.windows().size(); i++) {
                p.setProperty(prefix + "window." + (i + 1), s.windows().get(i).encode());
            }
        }
        if (!s.flatBoards().isEmpty()) {
            p.setProperty(prefix + "flat_boards", String.join(",", s.flatBoards().stream().map(Enum::name).toList()));
        }
        if (!s.flatCellsCode().isEmpty()) p.setProperty(prefix + "flat_cells", s.flatCellsCode());
        if (!s.innerBoards().isEmpty()) {
            p.setProperty(prefix + "inner_boards", String.join(";", s.innerBoards().stream()
                    .map(lt.duru.braizytojas.model.InnerBoard::encode).toList()));
        }
        if (!s.variants().isEmpty()) {
            p.setProperty(prefix + "variant.count", String.valueOf(s.variants().size()));
            for (int i = 0; i < s.variants().size(); i++) {
                lt.duru.braizytojas.model.DesignVariant v = s.variants().get(i);
                String vp = prefix + "variant." + (i + 1) + ".";
                p.setProperty(vp + "name", v.name());
                p.setProperty(vp + "construction", v.construction().name());
                if (v.contour() != null) p.setProperty(vp + "contour", v.contour().encode());
                p.setProperty(vp + "design.count", String.valueOf(v.design().size()));
                for (int k = 0; k < v.design().size(); k++) p.setProperty(vp + "design." + (k + 1), v.design().get(k).encode());
                if (!v.legacy()) {
                    p.setProperty(vp + "frame", String.valueOf(v.frame()));
                    if (!v.inner().isEmpty()) {
                        p.setProperty(vp + "inner_boards", String.join(";", v.inner().stream()
                                .map(lt.duru.braizytojas.model.InnerBoard::encode).toList()));
                    }
                    if (!v.flat().isEmpty()) {
                        p.setProperty(vp + "flat_boards", String.join(",", v.flat().stream().map(Enum::name).sorted().toList()));
                    }
                    v.params().forEach((q, val) -> p.setProperty(vp + "param." + q.key(), String.valueOf(val)));
                }
            }
        }
        if (s.doubleDoor()) {
            p.setProperty(prefix + "leaves", s.leaves().name());
            p.setProperty(prefix + "passive_handle", s.passiveHandle().name());
            putLeaf(p, prefix + "passive.", s.otherDesign());
        }
        if (!s.hingeHeights().isEmpty()) {
            p.setProperty(prefix + "hinge_heights", String.join(";", s.hingeHeights().stream()
                    .map(h -> String.format(java.util.Locale.ROOT, "%.1f", h).replace(".0", "")).toList()));
        }
    }

    /** Pasyviosios varčios dizainas. */
    private static void putLeaf(Properties p, String prefix, lt.duru.braizytojas.model.LeafDesign d) {
        p.setProperty(prefix + "construction", d.construction().name());
        p.setProperty(prefix + "design.count", String.valueOf(d.design().size()));
        for (int i = 0; i < d.design().size(); i++) p.setProperty(prefix + "design." + (i + 1), d.design().get(i).encode());
        if (d.frame()) p.setProperty(prefix + "design_frame", "taip");
        if (!d.innerBoards().isEmpty()) {
            p.setProperty(prefix + "inner_boards", String.join(";", d.innerBoards().stream()
                    .map(lt.duru.braizytojas.model.InnerBoard::encode).toList()));
        }
        if (!d.flatBoards().isEmpty()) {
            p.setProperty(prefix + "flat_boards", String.join(",", d.flatBoards().stream().map(Enum::name).sorted().toList()));
        }
        if (!d.flatCells().isEmpty()) p.setProperty(prefix + "flat_cells", d.flatCells());
    }

    private static lt.duru.braizytojas.model.LeafDesign readLeaf(Properties p, String prefix, List<String> warnings) {
        Construction c = parse(Construction.class, p.getProperty(prefix + "construction"), Construction.REMINE, warnings);
        List<DesignElement> design = new ArrayList<>();
        int n = (int) number(p.getProperty(prefix + "design.count", "0"), 0, "Pasyviosios varčios elementų skaičius", warnings);
        for (int i = 1; i <= n; i++) {
            String v = p.getProperty(prefix + "design." + i);
            if (v == null) continue;
            try {
                design.add(DesignElement.decode(v));
            } catch (RuntimeException e) {
                warnings.add("Pasyviosios varčios elementas " + i + ": neteisingas įrašas „" + v + "“.");
            }
        }
        List<lt.duru.braizytojas.model.InnerBoard> inner = new ArrayList<>();
        java.util.Set<lt.duru.braizytojas.model.FrameBoard> flat = java.util.EnumSet.noneOf(lt.duru.braizytojas.model.FrameBoard.class);
        try {
            String ib = p.getProperty(prefix + "inner_boards", "");
            if (!ib.isBlank()) for (String part : ib.split(";")) inner.add(lt.duru.braizytojas.model.InnerBoard.decode(part));
            String fb = p.getProperty(prefix + "flat_boards", "");
            if (!fb.isBlank()) for (String part : fb.split(",")) flat.add(lt.duru.braizytojas.model.FrameBoard.valueOf(part.trim()));
        } catch (RuntimeException e) {
            warnings.add("Pasyviosios varčios lentos: neteisingas įrašas, praleista.");
        }
        String fc = p.getProperty(prefix + "flat_cells", "");
        DoorSpec check = new DoorSpec();
        try {
            check.setFlatCellsCode(fc);
        } catch (RuntimeException e) {
            warnings.add("Pasyviosios varčios laukai be nuožulnumo: neteisingas įrašas.");
            fc = "";
        }
        String df = p.getProperty(prefix + "design_frame");
        return new lt.duru.braizytojas.model.LeafDesign(c, design, df != null && !df.isBlank(), inner, flat, fc);
    }

    private static DoorSpec read(Properties p, String prefix, List<String> warnings) {
        DoorSpec s = new DoorSpec();
        // Programos įrašytuose senuose failuose anga buvo su montavimo tarpu – stakta lieka tokio pat dydžio, anga sumažinama
        double mountGap = Math.max(0, number(p.getProperty(prefix + "mount_gap", "0"), 0, "Montavimo tarpas", warnings));
        for (Param param : Param.values()) {
            String v = p.getProperty(prefix + param.key());
            if (v == null || param.fixed()) continue;
            try {
                double d = Double.parseDouble(v.trim().replace(',', '.'));
                if (param.clamp(d) != d) warnings.add(param.label + ": reikšmė " + v + " pataisyta iki " + param.clamp(d) + ".");
                s.set(param, d);
            } catch (NumberFormatException e) {
                warnings.add(param.label + ": neteisinga reikšmė „" + v + "“, naudojama numatytoji.");
            }
        }
        for (Info i : Info.values()) {
            String v = p.getProperty(prefix + i.key());
            if (v != null) s.setInfo(i, v);
        }
        s.setConstruction(parse(Construction.class, p.getProperty(prefix + "construction"), s.construction(), warnings));
        s.setHingeSide(parse(HingeSide.class, p.getProperty(prefix + "hinge_side"), s.hingeSide(), warnings));
        s.setArchitraves(parse(Architraves.class, p.getProperty(prefix + "architraves"), s.architraves(), warnings));
        s.setHingeType(parse(HingeType.class, p.getProperty(prefix + "hinge_type"), s.hingeType(), warnings));
        String ht = p.getProperty(prefix + "handle_type");
        // Pašalintos rankenos (ant plokštelės, apvali) – įprasta rankena ant rozetės
        if (ht != null && (ht.trim().equals("PLOKSTELE") || ht.trim().equals("RUTULYS"))) ht = HandleType.ROZETE.name();
        s.setHandleType(parse(HandleType.class, ht, s.handleType(), warnings));
        s.setLockType(parse(LockType.class, p.getProperty(prefix + "lock_type"), s.lockType(), warnings));
        s.setThreshold(parse(lt.duru.braizytojas.model.Options.Threshold.class, p.getProperty(prefix + "threshold"),
                s.threshold(), warnings));
        String bg = p.getProperty(prefix + "background");
        if (bg != null && !bg.isBlank()) {
            try {
                s.setBackground(lt.duru.braizytojas.model.Background.decode(bg));
            } catch (RuntimeException e) {
                warnings.add("Fono paveikslėlis: neteisingas įrašas, praleistas.");
            }
        }
        String leafType = p.getProperty(prefix + "leaf_type");
        if ("UZLAIDINE".equals(leafType == null ? null : leafType.trim())) {
            migrateRebated(s);
        } else {
            s.setLeafType(parse(LeafType.class, leafType, s.leafType(), warnings));
        }
        if (mountGap > 0) {
            s.set(Param.OPENING_W, s.get(Param.OPENING_W) - 2 * mountGap);
            s.set(Param.OPENING_H, s.get(Param.OPENING_H) - mountGap);
        }
        int wc = (int) Math.max(0, number(p.getProperty(prefix + "window.count", "0"), 0, "Langų skaičius", warnings));
        List<lt.duru.braizytojas.model.WindowUnit> wins = new ArrayList<>();
        for (int i = 1; i <= wc; i++) {
            String wv = p.getProperty(prefix + "window." + i);
            if (wv == null) continue;
            try {
                wins.add(lt.duru.braizytojas.model.WindowUnit.decode(wv));
            } catch (RuntimeException e) {
                warnings.add("Langas " + i + ": neteisingas įrašas „" + wv + "“.");
            }
        }
        String df = p.getProperty(prefix + "design_frame");
        s.setDesignFrame(df != null && !df.isBlank());
        List<lt.duru.braizytojas.model.InnerBoard> inner = new ArrayList<>();
        String ib = p.getProperty(prefix + "inner_boards");
        if (ib != null && !ib.isBlank()) {
            for (String part : ib.split(";")) {
                try {
                    inner.add(lt.duru.braizytojas.model.InnerBoard.decode(part));
                } catch (RuntimeException e) {
                    warnings.add("Vidinė lenta: neteisingas įrašas „" + part + "“.");
                }
            }
        }
        boolean oldMid = "su_viduriniu".equals(df == null ? null : df.trim()); // ankstesnė versija – vienas vidurinis
        s.setInnerBoards(inner);
        String fb = p.getProperty(prefix + "flat_boards");
        if (fb != null && !fb.isBlank()) {
            List<lt.duru.braizytojas.model.FrameBoard> flat = new ArrayList<>();
            for (String part : fb.split(",")) {
                try {
                    flat.add(lt.duru.braizytojas.model.FrameBoard.valueOf(part.trim()));
                } catch (IllegalArgumentException e) {
                    warnings.add("Lenta be nuožulnumo: nežinomas įrašas „" + part + "“.");
                }
            }
            s.setFlatBoards(flat);
        }
        String fc = p.getProperty(prefix + "flat_cells");
        if (fc != null && !fc.isBlank()) {
            try {
                s.setFlatCells(List.of());
                s.setFlatCellsCode(fc);
            } catch (IllegalArgumentException e) {
                warnings.add("Laukai be nuožulnumo: neteisingas įrašas „" + fc + "“.");
            }
        }
        s.setJointA(parse(ArchJoint.class, p.getProperty(prefix + "joint_a"), s.jointA(), warnings));
        s.setJointB(parse(ArchJoint.class, p.getProperty(prefix + "joint_b"), s.jointB(), warnings));
        int n = (int) number(p.getProperty(prefix + "design.count", "0"), 0, "Dizaino elementų skaičius", warnings);
        List<DesignElement> design = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            String v = p.getProperty(prefix + "design." + i);
            if (v == null) continue;
            try {
                design.add(DesignElement.decode(v));
            } catch (RuntimeException e) {
                warnings.add("Dizaino elementas " + i + ": neteisingas įrašas „" + v + "“.");
            }
        }
        s.setDesign(design);
        String hh = p.getProperty(prefix + "hinge_heights");
        if (hh != null && !hh.isBlank()) {
            List<Double> heights = new ArrayList<>();
            for (String part : hh.split(";")) {
                try {
                    heights.add(Double.parseDouble(part.trim().replace(',', '.')));
                } catch (NumberFormatException e) {
                    warnings.add("Vyrių padėtys: neteisinga reikšmė „" + part + "“.");
                }
            }
            s.setHingeHeights(heights);
        }
        int nv = (int) number(p.getProperty(prefix + "variant.count", "0"), 0, "Variantų skaičius", warnings);
        List<lt.duru.braizytojas.model.DesignVariant> variants = new ArrayList<>();
        for (int i = 1; i <= nv; i++) {
            String vp = prefix + "variant." + i + ".";
            try {
                Construction c = parse(Construction.class, p.getProperty(vp + "construction"), Construction.DIZAINAS, warnings);
                String vc = p.getProperty(vp + "contour");
                lt.duru.braizytojas.model.Outline o = vc == null || vc.isBlank() ? null : lt.duru.braizytojas.model.Outline.decode(vc);
                if (o != null && mountGap > 0) o = o.offset(mountGap, 0);
                int k = (int) number(p.getProperty(vp + "design.count", "0"), 0, "Varianto elementų skaičius", warnings);
                List<DesignElement> d = new ArrayList<>();
                for (int j = 1; j <= k; j++) {
                    String v = p.getProperty(vp + "design." + j);
                    if (v != null) d.add(DesignElement.decode(v));
                }
                java.util.Map<Param, Double> vparams = new java.util.EnumMap<>(Param.class);
                for (Param q : lt.duru.braizytojas.model.DesignVariant.PARAMS) {
                    String pv = p.getProperty(vp + "param." + q.key());
                    if (pv != null && !pv.isBlank()) vparams.put(q, q.clamp(Double.parseDouble(pv.trim().replace(',', '.'))));
                }
                if (vparams.isEmpty()) {
                    variants.add(new lt.duru.braizytojas.model.DesignVariant(p.getProperty(vp + "name"), c, o, d));
                } else {
                    List<lt.duru.braizytojas.model.InnerBoard> vin = new ArrayList<>();
                    String vib = p.getProperty(vp + "inner_boards", "");
                    if (!vib.isBlank()) for (String part : vib.split(";")) vin.add(lt.duru.braizytojas.model.InnerBoard.decode(part));
                    java.util.Set<lt.duru.braizytojas.model.FrameBoard> vfl = java.util.EnumSet.noneOf(lt.duru.braizytojas.model.FrameBoard.class);
                    String vfb = p.getProperty(vp + "flat_boards", "");
                    if (!vfb.isBlank()) for (String part : vfb.split(",")) vfl.add(lt.duru.braizytojas.model.FrameBoard.valueOf(part.trim()));
                    variants.add(new lt.duru.braizytojas.model.DesignVariant(p.getProperty(vp + "name"), c, o, d,
                            Boolean.parseBoolean(p.getProperty(vp + "frame", "false").trim()), vin, vfl, vparams));
                }
            } catch (RuntimeException e) {
                warnings.add("Dizaino variantas " + i + ": neteisingas įrašas, praleistas.");
            }
        }
        s.setVariants(variants);
        String contour = p.getProperty(prefix + "contour");
        if (contour != null && !contour.isBlank()) {
            try {
                lt.duru.braizytojas.model.Outline o = lt.duru.braizytojas.model.Outline.decode(contour);
                s.setContour(mountGap > 0 ? o.offset(mountGap, 0) : o);
            } catch (RuntimeException e) {
                warnings.add("Durų kontūras: neteisingas įrašas, naudojama stačiakampė forma.");
            }
        }
        if (oldMid && s.innerBoards().isEmpty()) {
            s.setInnerBoards(List.of(new lt.duru.braizytojas.model.InnerBoard(false,
                    lt.duru.braizytojas.model.DoorGeometry.midRailY(s, lt.duru.braizytojas.model.DoorGeometry.of(s).handleY()),
                    s.get(Param.MID_RAIL))));
        }
        s.setWindows(wins); // po durų dydžio ir kontūro – langai nepasislenka
        if (p.getProperty(prefix + "leaves") != null) {
            s.setLeaves(parse(lt.duru.braizytojas.model.Options.Leaves.class, p.getProperty(prefix + "leaves"), s.leaves(), warnings));
            s.setOtherDesign(readLeaf(p, prefix + "passive.", warnings));
            s.setPassiveHandle(parse(lt.duru.braizytojas.model.Options.PassiveHandle.class,
                    p.getProperty(prefix + "passive_handle"), s.passiveHandle(), warnings));
        }
        return s;
    }

    private static double number(String v, double fallback, String label, List<String> warnings) {
        try {
            return Double.parseDouble(v.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            warnings.add(label + ": neteisinga reikšmė „" + v + "“.");
            return fallback;
        }
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String v, E fallback, List<String> warnings) {
        if (v == null) return fallback;
        try {
            return Enum.valueOf(type, v.trim());
        } catch (IllegalArgumentException e) {
            warnings.add("Nežinoma reikšmė „" + v + "“, naudojama „" + fallback + "“.");
            return fallback;
        }
    }
}
