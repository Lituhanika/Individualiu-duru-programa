package lt.duru.braizytojas.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;

/** Vieno durų projekto duomenys: techniniai parametrai, pasirinkimai ir spaudo informacija. */
public final class DoorSpec {
    private final EnumMap<Param, Double> values = new EnumMap<>(Param.class);
    private final EnumMap<Info, String> info = new EnumMap<>(Info.class);
    private Construction construction = Construction.REMINE;
    private HingeSide hingeSide = HingeSide.KAIRINES;
    private Architraves architraves = Architraves.BOTH;
    private HingeType hingeType = HingeType.ISUKAMI;
    private HandleType handleType = HandleType.ROZETE;
    private LockType lockType = LockType.CILINDRINE;
    private LeafType leafType = LeafType.LYGI;
    private Options.Threshold threshold = Options.Threshold.NONE;
    /** Fono paveikslėlis braižymo lange (tik pagalba braižant) arba {@code null}. */
    private Background background;
    private ArchJoint jointA = ArchJoint.MITER_45;
    private ArchJoint jointB = ArchJoint.MITER_45;
    private final List<DesignElement> design = new ArrayList<>();
    /** Išsaugoti dizaino variantai. */
    private final List<DesignVariant> variants = new ArrayList<>();
    /** Kiekvieno vyrio apačia nuo varčios apačios, mm (didėjimo tvarka); tuščias – išdėstoma tolygiai. */
    private final List<Double> hingeHeights = new ArrayList<>();
    /** Laisvas angos kontūras (x nuo angos kairiojo krašto, y nuo grindų); {@code null} – stačiakampė arba arkinė. */
    private Outline contour;
    /** Laisvo dizaino varčia su karkaso lentomis (statramsčiai, viršutinis ir apatinis skersiniai). */
    private boolean designFrame;
    /** Laisvo dizaino karkaso vidinės lentos (horizontalios ir vertikalios, išimamos). */
    private final List<InnerBoard> innerBoards = new ArrayList<>();
    /** Kraštinės lentos be nuožulnumo prie užpildo. */
    private final java.util.EnumSet<FrameBoard> flatBoards = java.util.EnumSet.noneOf(FrameBoard.class);
    private String flatCells = "";
    /** Langai šalia durų (viršduris, šoniniai) – kiekvienas su savo stakta; koordinatės – durų staktos sistemoje. */
    private final List<WindowUnit> windows = new ArrayList<>();
    /** Viengubės ar dvivėrės durys. */
    private Options.Leaves leaves = Options.Leaves.SINGLE;
    /** Dvivėrių durų pasyviosios varčios rankena. */
    private Options.PassiveHandle passiveHandle = Options.PassiveHandle.NONE;
    /** Dvivėrėse – kitos varčios dizainas (pagrindinėje specifikacijoje – pasyviosios). */
    private LeafDesign other = LeafDesign.DEFAULT;
    /**
     * Ar ši specifikacija aprašo pasyviąją varčią (vaizdas, gautas {@link #otherLeaf()}): tada jos dizaino laukai –
     * pasyviosios varčios, {@link #other} – aktyviosios, o {@link DoorGeometry} skaičiuoja pasyviąją varčią.
     */
    private boolean passiveRole;

    /** Naujas projektas su numatytosiomis reikšmėmis. */
    public DoorSpec() {
        for (Param p : Param.values()) values.put(p, p.defaultValue);
        for (Info i : Info.values()) info.put(i, i.defaultValue());
    }

    public double get(Param p) {
        return values.get(p);
    }

    /** Nustato reikšmę, apribotą parametro įvesties ribomis. */
    public void set(Param p, double v) {
        double old = values.get(p);
        double oldW = get(Param.OPENING_W), oldH = get(Param.OPENING_H);
        values.put(p, p.clamp(v));
        if (p == Param.OPENING_W || p == Param.OPENING_H) followDoor(oldW, oldH);
        // Pakeitus vyrių skaičių, atskiros vyrių padėtys nebetinka – grįžtama prie tolygaus išdėstymo
        if (p == Param.HINGE_COUNT && !hingeHeights.isEmpty() && hingeHeights.size() != hingeCount()) hingeHeights.clear();
        // Laisvas kontūras seka angos matmenis
        if (contour != null && (p == Param.OPENING_W || p == Param.OPENING_H) && Math.abs(old - get(p)) > 0.01) {
            double[] b = contour.bounds();
            double sx = p == Param.OPENING_W ? get(p) / contour.vertex(1).x() : 1;
            double sy = p == Param.OPENING_H ? get(p) / b[3] : 1;
            contour = contour.scaled(sx, sy);
        }
    }

    /** Atskiros vyrių padėtys (vyrio apačia nuo varčios apačios, mm); tuščias sąrašas – tolygiai. */
    public List<Double> hingeHeights() {
        return Collections.unmodifiableList(hingeHeights);
    }

    /** Nustato kiekvieno vyrio padėtį; vyrių skaičius tampa sąrašo ilgiu. Tuščias – tolygus išdėstymas. */
    public void setHingeHeights(List<Double> heights) {
        hingeHeights.clear();
        if (heights == null || heights.isEmpty()) return;
        List<Double> sorted = new ArrayList<>(heights);
        Collections.sort(sorted);
        int n = (int) Param.HINGE_COUNT.clamp(sorted.size());
        hingeHeights.addAll(sorted.subList(0, n));
        values.put(Param.HINGE_COUNT, (double) n);
    }

    /** Laisvas angos kontūras arba {@code null}. */
    public Outline contour() {
        return contour;
    }

    /**
     * Nustato laisvą angos kontūrą: jis perstumiamas, kad apatinis kairysis kampas būtų x = 0; angos plotis –
     * apačios ilgis, aukštis – aukščiausias kontūro taškas. Arkos pakilimas tada nenaudojamas.
     */
    public void setContour(Outline o) {
        if (o == null) {
            contour = null;
            return;
        }
        double oldW = get(Param.OPENING_W), oldH = get(Param.OPENING_H);
        contour = o.translated(-o.vertex(0).x(), 0);
        values.put(Param.OPENING_W, contour.vertex(1).x());
        values.put(Param.OPENING_H, contour.bounds()[3]);
        values.put(Param.ARCH_RISE, 0.0);
        followDoor(oldW, oldH);
    }

    /**
     * Langai seka durų staktos dydį: dešinėje esantys pasislenka kartu su dešiniuoju kraštu, viršuje esantys – su
     * viršumi; durų aukščio šoniniai langai ir durų pločio viršdurys keičia dydį kartu.
     */
    private void followDoor(double oldW, double oldH) {
        double dw = get(Param.OPENING_W) - oldW, dh = get(Param.OPENING_H) - oldH;
        if (windows.isEmpty() || Math.abs(dw) < 0.01 && Math.abs(dh) < 0.01) return;
        for (int i = 0; i < windows.size(); i++) {
            WindowUnit u = windows.get(i);
            double x = u.x(), y = u.y(), w = u.w(), h = u.h();
            if (x >= oldW - 0.5) x += dw;
            else if (Math.abs(x) < 0.5 && Math.abs(w - oldW) < 0.5) w += dw;
            if (y >= oldH - 0.5) y += dh;
            else if (Math.abs(y) < 0.5 && Math.abs(h - oldH) < 0.5) h += dh;
            windows.set(i, u.sized(x, y, w, h));
        }
    }

    /** Langai šalia durų. */
    public List<WindowUnit> windows() {
        return Collections.unmodifiableList(windows);
    }

    public void setWindows(List<WindowUnit> list) {
        windows.clear();
        if (list != null) windows.addAll(list);
    }

    /** Viengubės ar dvivėrės durys. */
    public Options.Leaves leaves() {
        return leaves;
    }

    /** Ar durys dvivėrės. */
    public boolean doubleDoor() {
        return leaves == Options.Leaves.DOUBLE;
    }

    /**
     * Nustato varčių skaičių. Įjungus dvivėres pirmą kartą, pasyvioji varčia gauna tą pačią konstrukciją (be laisvo
     * dizaino elementų – jie piešiami atskirai).
     */
    public void setLeaves(Options.Leaves l) {
        if (l == Options.Leaves.DOUBLE && leaves != l && other.equals(LeafDesign.DEFAULT)) other = leafDesign().blank();
        leaves = l;
    }

    public Options.PassiveHandle passiveHandle() {
        return passiveHandle;
    }

    public void setPassiveHandle(Options.PassiveHandle h) {
        passiveHandle = h;
    }

    /** Ar ši specifikacija – pasyviosios varčios vaizdas. */
    public boolean passiveRole() {
        return passiveRole;
    }

    /** Šios specifikacijos varčios dizainas. */
    public LeafDesign leafDesign() {
        return new LeafDesign(construction, design, designFrame, innerBoards, flatBoards, flatCells);
    }

    /** Pakeičia šios varčios dizainą. */
    public void setLeafDesign(LeafDesign d) {
        construction = d.construction();
        setDesign(d.design());
        designFrame = d.frame();
        setInnerBoards(d.innerBoards());
        setFlatBoards(d.flatBoards());
        flatCells = d.flatCells();
    }

    /** Kitos varčios dizainas (pagrindinėje specifikacijoje – pasyviosios). */
    public LeafDesign otherDesign() {
        return other;
    }

    public void setOtherDesign(LeafDesign d) {
        other = d == null ? LeafDesign.DEFAULT : d;
    }

    /** Aktyviosios varčios dizainas (nepriklausomai nuo to, kurios varčios tai vaizdas). */
    public LeafDesign activeDesign() {
        return passiveRole ? other : leafDesign();
    }

    /** Pasyviosios varčios dizainas. */
    public LeafDesign passiveDesign() {
        return passiveRole ? leafDesign() : other;
    }

    /**
     * Kitos dvivėrių durų varčios vaizdas: kopija, kurios dizaino laukai ir {@link DoorGeometry} – kitos varčios.
     * Visi kiti duomenys (anga, parametrai, langai) bendri.
     */
    public DoorSpec otherLeaf() {
        DoorSpec c = copy();
        c.setLeafDesign(other);
        c.other = leafDesign();
        c.passiveRole = !passiveRole;
        return c;
    }

    /** Varčių vaizdai: viengubėse – ši specifikacija, dvivėrėse – aktyvioji ir pasyvioji. */
    public List<DoorSpec> leafSpecs() {
        if (!doubleDoor()) return List.of(this);
        return passiveRole ? List.of(otherLeaf(), this) : List.of(this, otherLeaf());
    }

    /** Pagrindinė (aktyviosios varčios) specifikacija: pati arba, jei tai pasyviosios vaizdas, – kita varčia. */
    public DoorSpec main() {
        return passiveRole ? otherLeaf() : this;
    }

    /** Ar durys nestačiakampės (arkinės arba laisvo kontūro). */
    public boolean shaped() {
        return contour != null || get(Param.ARCH_RISE) > 0;
    }

    public String info(Info i) {
        return info.get(i);
    }

    public void setInfo(Info i, String v) {
        info.put(i, v == null ? "" : v.trim());
    }

    public Construction construction() {
        return construction;
    }

    public void setConstruction(Construction c) {
        construction = c;
    }

    public HingeSide hingeSide() {
        return hingeSide;
    }

    public void setHingeSide(HingeSide h) {
        hingeSide = h;
    }

    public Architraves architraves() {
        return architraves;
    }

    public void setArchitraves(Architraves a) {
        architraves = a;
    }

    public HingeType hingeType() {
        return hingeType;
    }

    public void setHingeType(HingeType h) {
        hingeType = h;
    }

    public HandleType handleType() {
        return handleType;
    }

    public void setHandleType(HandleType h) {
        handleType = h;
    }

    public LockType lockType() {
        return lockType;
    }

    public void setLockType(LockType l) {
        lockType = l;
    }

    public LeafType leafType() {
        return leafType;
    }

    /** Fono paveikslėlis braižymo lange arba {@code null}. */
    public Background background() {
        return background;
    }

    public void setBackground(Background b) {
        background = b;
    }

    /** Slenkstis po varčia. */
    public Options.Threshold threshold() {
        return threshold;
    }

    public void setThreshold(Options.Threshold t) {
        threshold = t;
    }

    public void setLeafType(LeafType t) {
        leafType = t;
    }

    /**
     * Staktos plotis, rodomas mazge B: lygiai varčiai – visas su išlaida, užlaidai ant staktos – be falco,
     * staktos falcui – profilis (falcas prie jo).
     */
    public double frameWidth(LeafType t) {
        double p = get(Param.PROFILE);
        return t == LeafType.LYGI ? p + get(Param.STOP_W) : t == LeafType.FALCINE ? p - get(Param.FALC_W) : p;
    }

    /**
     * Staktos plotis, kaip jis rodomas ir keičiamas formoje bei mazge B: lygiai varčiai – visas su išlaida,
     * užlaidai ant staktos – visas su falcu, staktos falcui – profilis (falcas į varčią – papildomai).
     */
    public double shownFrameWidth() {
        return get(Param.PROFILE) + (leafType == LeafType.LYGI ? get(Param.STOP_W) : 0);
    }

    /** Nustato staktos plotį, kaip jis rodomas formoje ir mazge B (žr. {@link #shownFrameWidth()}). */
    public void setShownFrameWidth(double w) {
        set(Param.PROFILE, w - (leafType == LeafType.LYGI ? get(Param.STOP_W) : 0));
    }

    /**
     * Vartotojo keičiamas varčios kraštas: mazge B rodomas staktos plotis išlaikomas (pvz. lygi 40 = 28 + išlaida 12 →
     * užlaida ant staktos 40 + falcas 12 → staktos falcas 40 + falcas 12).
     */
    public void changeLeafType(LeafType t) {
        double w = frameWidth(leafType);
        leafType = t;
        set(Param.PROFILE, w - (frameWidth(t) - get(Param.PROFILE)));
    }

    /** Užlaidinė varčia, kurios užlaida guli ant staktos priekio, o varčia įeina į staktos falcą. */
    public boolean falc() {
        return leafType == LeafType.FALCINE;
    }

    /** Lygi varčia, į kurios krašto išpjovą įeina staktos priekyje paliktas falcas. */
    public boolean jambLip() {
        return leafType == LeafType.STAKTOS_FALCAS;
    }

    /** Apvadų sujungimas varčios pusėje. */
    public ArchJoint jointA() {
        return jointA;
    }

    public void setJointA(ArchJoint j) {
        jointA = j;
    }

    /** Apvadų sujungimas kitoje pusėje. */
    public ArchJoint jointB() {
        return jointB;
    }

    public void setJointB(ArchJoint j) {
        jointB = j;
    }

    /** Išsaugoti dizaino variantai (braižymo lange). */
    public List<DesignVariant> variants() {
        return Collections.unmodifiableList(variants);
    }

    public void setVariants(List<DesignVariant> v) {
        variants.clear();
        variants.addAll(v);
    }

    /** Laisvo dizaino elementai (naudojami, kai konstrukcija – {@link Construction#DIZAINAS}). */
    public List<DesignElement> design() {
        return Collections.unmodifiableList(design);
    }

    public void setDesign(List<DesignElement> elements) {
        design.clear();
        design.addAll(elements);
    }

    public boolean freeDesign() {
        return construction == Construction.DIZAINAS;
    }

    /** Ar varčia turi karkaso lentas (rėminė, įstiklinta arba laisvas dizainas su karkasu). */
    public boolean framedLeaf() {
        return construction == Construction.REMINE || construction == Construction.ISTIKLINTA
                || construction == Construction.DIZAINAS && designFrame;
    }

    /** Ar karkase yra vidurinis skersinis. */
    public boolean hasMidRail() {
        return switch (construction) {
            case ISTIKLINTA -> true;
            case REMINE -> panelCount() > 1;
            default -> false;
        };
    }

    /** Ar laisvo dizaino varčia turi karkaso lentas. */
    public boolean designFrame() {
        return designFrame;
    }

    public void setDesignFrame(boolean b) {
        designFrame = b;
    }

    /** Laisvo dizaino karkaso vidinės lentos. */
    public List<InnerBoard> innerBoards() {
        return Collections.unmodifiableList(innerBoards);
    }

    public void setInnerBoards(List<InnerBoard> b) {
        innerBoards.clear();
        innerBoards.addAll(b);
    }

    /** Ar kraštinė lenta su nuožulnumu prie užpildo. */
    public boolean boardBevel(FrameBoard b) {
        return !flatBoards.contains(b);
    }

    public void setBoardBevel(FrameBoard b, boolean bevel) {
        if (bevel) flatBoards.remove(b);
        else flatBoards.add(b);
    }

    /** Kraštinės lentos be nuožulnumo. */
    public java.util.Set<FrameBoard> flatBoards() {
        return java.util.Collections.unmodifiableSet(flatBoards);
    }

    public void setFlatBoards(java.util.Collection<FrameBoard> b) {
        flatBoards.clear();
        flatBoards.addAll(b);
    }

    /**
     * Laukai be nuožulnumo (aplink visą lauką): po vieną tašką kiekvieno lauko viduje, varčios dalimis –
     * {@code x / varčios plotis}, {@code (y − varčios apačia) / varčios aukštis}. Įrašas – „x:y;x:y“.
     */
    public List<double[]> flatCells() {
        List<double[]> out = new ArrayList<>();
        if (flatCells.isEmpty()) return out;
        for (String part : flatCells.split(";")) {
            String[] xy = part.split(":");
            out.add(new double[] {Double.parseDouble(xy[0]), Double.parseDouble(xy[1])});
        }
        return out;
    }

    public void setFlatCells(List<double[]> pts) {
        StringBuilder b = new StringBuilder();
        for (double[] p : pts) {
            if (b.length() > 0) b.append(';');
            b.append(String.format(java.util.Locale.ROOT, "%.4f:%.4f", p[0], p[1]));
        }
        flatCells = b.toString();
    }

    /** Laukų be nuožulnumo įrašas (žr. {@link #flatCells()}). */
    public String flatCellsCode() {
        return flatCells;
    }

    public void setFlatCellsCode(String code) {
        String c = code == null ? "" : code.trim();
        if (!c.isEmpty()) {
            for (String part : c.split(";")) {
                String[] xy = part.split(":");
                if (xy.length != 2) throw new IllegalArgumentException(code);
                Double.parseDouble(xy[0]);
                Double.parseDouble(xy[1]);
            }
        }
        flatCells = c;
    }

    public int panelCount() {
        return (int) Math.round(get(Param.PANEL_COUNT));
    }

    public int hingeCount() {
        return (int) Math.round(get(Param.HINGE_COUNT));
    }

    public DoorSpec copy() {
        DoorSpec c = new DoorSpec();
        c.assign(this);
        return c;
    }

    /** Perima visus kitos specifikacijos duomenis (įskaitant varčios vaidmenį). */
    public void assign(DoorSpec o) {
        DoorSpec c = this;
        DoorSpec src = o;
        c.values.clear();
        c.values.putAll(src.values);
        c.info.clear();
        c.info.putAll(src.info);
        c.construction = src.construction;
        c.hingeSide = src.hingeSide;
        c.architraves = src.architraves;
        c.hingeType = src.hingeType;
        c.handleType = src.handleType;
        c.lockType = src.lockType;
        c.leafType = src.leafType;
        c.threshold = src.threshold;
        c.background = src.background;
        c.jointA = src.jointA;
        c.jointB = src.jointB;
        c.design.clear();
        c.design.addAll(src.design);
        c.variants.clear();
        c.variants.addAll(src.variants);
        c.contour = src.contour;
        c.designFrame = src.designFrame;
        c.innerBoards.clear();
        c.innerBoards.addAll(src.innerBoards);
        c.flatBoards.clear();
        c.flatBoards.addAll(src.flatBoards);
        c.flatCells = src.flatCells;
        c.windows.clear();
        c.windows.addAll(src.windows);
        c.hingeHeights.clear();
        c.hingeHeights.addAll(src.hingeHeights);
        c.leaves = src.leaves;
        c.passiveHandle = src.passiveHandle;
        c.other = src.other;
        c.passiveRole = src.passiveRole;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DoorSpec d)) return false;
        return values.equals(d.values) && info.equals(d.info) && construction == d.construction
                && hingeSide == d.hingeSide && architraves == d.architraves
                && hingeType == d.hingeType && handleType == d.handleType && lockType == d.lockType
                && leafType == d.leafType && threshold == d.threshold && java.util.Objects.equals(background, d.background) && jointA == d.jointA && jointB == d.jointB && design.equals(d.design)
                && java.util.Objects.equals(contour, d.contour) && hingeHeights.equals(d.hingeHeights)
                && variants.equals(d.variants) && designFrame == d.designFrame && innerBoards.equals(d.innerBoards) && flatBoards.equals(d.flatBoards)
                && flatCells.equals(d.flatCells) && windows.equals(d.windows)
                && leaves == d.leaves && passiveHandle == d.passiveHandle && other.equals(d.other)
                && passiveRole == d.passiveRole;
    }

    @Override
    public int hashCode() {
        return values.hashCode() * 31 + info.hashCode();
    }

    /** Visos skaitinės reikšmės (tik skaitymui). */
    public Map<Param, Double> values() {
        return java.util.Collections.unmodifiableMap(values);
    }
}
