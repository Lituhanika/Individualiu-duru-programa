package lt.duru.braizytojas.model;

import java.util.EnumMap;
import java.util.Map;

import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Options.Swing;

/** Vieno durų projekto duomenys: techniniai parametrai, pasirinkimai ir spaudo informacija. */
public final class DoorSpec {
    private final EnumMap<Param, Double> values = new EnumMap<>(Param.class);
    private final EnumMap<Info, String> info = new EnumMap<>(Info.class);
    private Construction construction = Construction.REMINE;
    private HingeSide hingeSide = HingeSide.KAIRINES;
    private Swing swing = Swing.STANDARTINIS;
    private Architraves architraves = Architraves.BOTH;
    private HingeType hingeType = HingeType.ISUKAMI;
    private HandleType handleType = HandleType.ROZETE;
    private LockType lockType = LockType.CILINDRINE;
    private LeafType leafType = LeafType.LYGI;
    private ArchJoint jointA = ArchJoint.MITER_45;
    private ArchJoint jointB = ArchJoint.MITER_45;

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
        values.put(p, p.clamp(v));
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

    public Swing swing() {
        return swing;
    }

    public void setSwing(Swing s) {
        swing = s;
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

    public void setLeafType(LeafType t) {
        leafType = t;
    }

    public boolean rebated() {
        return leafType == LeafType.UZLAIDINE;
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

    public int panelCount() {
        return (int) Math.round(get(Param.PANEL_COUNT));
    }

    public int hingeCount() {
        return (int) Math.round(get(Param.HINGE_COUNT));
    }

    public DoorSpec copy() {
        DoorSpec c = new DoorSpec();
        c.values.putAll(values);
        c.info.putAll(info);
        c.construction = construction;
        c.hingeSide = hingeSide;
        c.swing = swing;
        c.architraves = architraves;
        c.hingeType = hingeType;
        c.handleType = handleType;
        c.lockType = lockType;
        c.leafType = leafType;
        c.jointA = jointA;
        c.jointB = jointB;
        return c;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DoorSpec d)) return false;
        return values.equals(d.values) && info.equals(d.info) && construction == d.construction
                && hingeSide == d.hingeSide && swing == d.swing && architraves == d.architraves
                && hingeType == d.hingeType && handleType == d.handleType && lockType == d.lockType
                && leafType == d.leafType && jointA == d.jointA && jointB == d.jointB;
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
