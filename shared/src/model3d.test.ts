import { describe, expect, it } from 'vitest';
import { buildDoorModel3D, defaultCatalog as c, defaultConfig, leafPointToWorld, type DoorConfig, type DoorModel3D } from './index';

const cfg = (over: Partial<DoorConfig> = {}): DoorConfig => ({ ...defaultConfig, ...over });
const model = (over: Partial<DoorConfig> = {}): DoorModel3D => buildDoorModel3D(c, cfg(over))!;
const ids = (m: DoorModel3D) => m.parts.map((p) => p.id);

/** Varčios galinio krašto (toliausiai nuo vyrių) pasaulio koordinatės. */
const leafEnd = (m: DoorModel3D, angle: number) => {
  const dir = m.pivot[0] < m.frame.widthMm / 2 ? 1 : -1;
  return leafPointToWorld(m, [dir * m.leaf.widthMm, 0, 0], angle);
};

describe('3D modelis (FR12)', () => {
  it('T27: staktos ir varčios matmenys atitinka katalogą, staktos gylis – sienos storis', () => {
    const m = model({ wallThicknessMm: 140 });
    expect(m.frame).toEqual({ widthMm: 860, heightMm: 2030, depthMm: 140 });
    expect(m.leaf).toEqual({ widthMm: 800, heightMm: 2000, thicknessMm: 40 });
    const leaf = m.parts.find((p) => p.id === 'varcia')!;
    expect(leaf.size).toEqual([800, 2000, 40]);
    expect(leaf.moving).toBe(true);
    expect(m.parts.find((p) => p.id === 'stakta-kaire')!.size).toEqual([30, 2030, 140]);
  });

  it('T28: uždaryta varčia yra staktos angoje ir sutampa su varstymo puse', () => {
    for (const hingeSide of ['kairines', 'desinines'] as const) {
      for (const swing of ['standartinis', 'atvirkstinis'] as const) {
        const m = model({ hingeSide, swing });
        const [x, , z] = leafEnd(m, 0);
        expect(x).toBeCloseTo(hingeSide === 'kairines' ? 830 : 30);
        expect(z).toBeCloseTo((swing === 'standartinis' ? 1 : -1) * 50);
      }
    }
  });

  it('T29: atidaryta 90° varčia atsidaro į varstymo pusę statmenai sienai', () => {
    for (const hingeSide of ['kairines', 'desinines'] as const) {
      for (const swing of ['standartinis', 'atvirkstinis'] as const) {
        const m = model({ hingeSide, swing });
        const [x, , z] = leafEnd(m, 90);
        expect(x).toBeCloseTo(m.pivot[0]);
        expect(Math.sign(z)).toBe(m.swingSide);
        expect(Math.abs(z - m.pivot[2])).toBeCloseTo(800);
      }
    }
  });

  it('T30: konstrukcija ir parinktys keičia detales', () => {
    expect(ids(model({ modelId: 'minimal' })).filter((i) => i.startsWith('filingas'))).toHaveLength(0);
    expect(ids(model({ modelId: 'klasika' })).filter((i) => i.startsWith('filingas'))).toHaveLength(2);
    const glass = model({ modelId: 'lumen' });
    expect(ids(glass)).toContain('stiklas');
    expect(ids(glass)).not.toContain('varcia');
    expect(ids(model()).filter((i) => i.startsWith('vyris'))).toHaveLength(2);
    const all = model({ optionIds: ['trecias-vyris', 'ventiliacija', 'slenkstis', 'magnetine-spyna'] });
    expect(ids(all).filter((i) => i.startsWith('vyris'))).toHaveLength(3);
    expect(ids(all)).toEqual(expect.arrayContaining(['ventiliacija', 'slenkstis', 'magnetine-spyna']));
  });

  it('T31: visos detalės turi teigiamus matmenis; be galiojančio dydžio grąžina null', () => {
    const m = model({ modelId: 'lumen', optionIds: ['ventiliacija', 'slenkstis'] });
    for (const p of m.parts) {
      const dims = p.shape === 'box' ? p.size : p.size.slice(0, 2);
      for (const d of dims) expect(d).toBeGreaterThan(0);
    }
    expect(buildDoorModel3D(c, cfg({ heightCode: 999 }))).toBeNull();
  });
});
