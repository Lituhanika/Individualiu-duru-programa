import { describe, expect, it } from 'vitest';
import { buildDxf, defaultCatalog as c, defaultConfig, dxfText, DXF_LAYERS, encodeDxf, type DoorConfig } from './index';

const cfg = (over: Partial<DoorConfig> = {}): DoorConfig => ({ ...defaultConfig, ...over });

/** Išskaido DXF į (kodas, reikšmė) poras. */
const pairs = (dxf: string): [number, string][] => {
  const lines = dxf.trimEnd().split('\r\n');
  const out: [number, string][] = [];
  for (let i = 0; i < lines.length; i += 2) out.push([Number(lines[i]), lines[i + 1] ?? '']);
  return out;
};

/** Visų nurodyto tipo objektų grupių kodai. */
const entities = (dxf: string, type: string): Map<number, string>[] => {
  const result: Map<number, string>[] = [];
  let cur: Map<number, string> | null = null;
  for (const [code, v] of pairs(dxf)) {
    if (code === 0) {
      cur = v === type ? new Map() : null;
      if (cur) result.push(cur);
    } else if (cur && !cur.has(code)) cur.set(code, v);
  }
  return result;
};

describe('DXF eksportas (FR13)', () => {
  it('T22: sukuria taisyklingos struktūros R12 DXF failą su sluoksniais', () => {
    const dxf = buildDxf(c, cfg())!;
    const lines = dxf.trimEnd().split('\r\n');
    expect(lines.length % 2).toBe(0);
    for (let i = 0; i < lines.length; i += 2) expect(lines[i]).toMatch(/^-?\d+$/);
    expect(dxf).toContain('$ACADVER\r\n1\r\nAC1009');
    expect(dxf.trimEnd().endsWith('0\r\nEOF')).toBe(true);
    const layers = entities(dxf, 'LAYER').map((l) => l.get(2));
    expect(layers).toEqual(DXF_LAYERS.map((l) => l.name));
    const used = new Set(['LINE', 'CIRCLE', 'ARC', 'TEXT'].flatMap((t) => entities(dxf, t).map((e) => e.get(8))));
    for (const l of used) expect(layers).toContain(l);
  });

  it('T23: varčios ir staktos kontūrai atitinka matmenis (800 × 2000 mm, stakta 860 × 2030 mm)', () => {
    const lines = entities(buildDxf(c, cfg())!, 'LINE');
    const leaf = lines.filter((l) => l.get(8) === 'VARCIA');
    const xs = leaf.flatMap((l) => [Number(l.get(10)), Number(l.get(11))]);
    const ys = leaf.flatMap((l) => [Number(l.get(20)), Number(l.get(21))]).filter((y) => y >= 0);
    expect(Math.min(...xs)).toBe(30);
    expect(Math.max(...xs)).toBe(830);
    expect(Math.max(...ys)).toBe(2000);
    const frameYs = lines.filter((l) => l.get(8) === 'STAKTA').flatMap((l) => [Number(l.get(20)), Number(l.get(21))]);
    expect(Math.max(...frameYs)).toBe(2030);
    const texts = entities(buildDxf(c, cfg())!, 'TEXT').map((t) => t.get(1));
    expect(texts).toContain('860 mm (stakta)');
    expect(texts).toContain(dxfText('800 mm (varčia)'));
  });

  it('T24: varstymo lankas priklauso nuo vyrių pusės ir varstymo krypties', () => {
    const arc = (over: Partial<DoorConfig>) => {
      const a = entities(buildDxf(c, cfg(over))!, 'ARC')[0]!;
      return [Number(a.get(50)), Number(a.get(51)), Number(a.get(40))];
    };
    expect(arc({ hingeSide: 'kairines', swing: 'standartinis' })).toEqual([270, 0, 800]);
    expect(arc({ hingeSide: 'kairines', swing: 'atvirkstinis' })).toEqual([0, 90, 800]);
    expect(arc({ hingeSide: 'desinines', swing: 'standartinis' })).toEqual([180, 270, 800]);
    expect(arc({ hingeSide: 'desinines', swing: 'atvirkstinis' })).toEqual([90, 180, 800]);
  });

  it('T25: angos kontūras ir parinktys įtraukiami; lietuviškos raidės užkoduojamos', () => {
    const dxf = buildDxf(c, cfg({ openingWidthMm: 900, openingHeightMm: 2100, optionIds: ['trecias-vyris'] }))!;
    expect(entities(dxf, 'LINE').filter((l) => l.get(8) === 'ANGA')).toHaveLength(4);
    const base = entities(buildDxf(c, cfg())!, 'LINE').filter((l) => l.get(8) === 'FURNITURA').length;
    expect(entities(dxf, 'LINE').filter((l) => l.get(8) === 'FURNITURA')).toHaveLength(base + 4);
    expect(dxfText('„80“ × 2000 – Ąžuolas €')).toBe('"80" x 2000 - Ąžuolas \\U+20AC');
    expect(dxf).toContain('$DWGCODEPAGE\r\n3\r\nANSI_1257');
    const bytes = encodeDxf(dxfText('Varčia ąčęėįšųūž'));
    expect([...bytes.slice(2, 4)]).toEqual([0x72, 0xe8]);
    expect([...bytes.slice(-9)]).toEqual([0xe0, 0xe8, 0xe6, 0xeb, 0xe1, 0xf0, 0xf8, 0xfb, 0xfe]);
    expect([...encodeDxf(dxf)].includes(0x3f)).toBe(false);
  });

  it('T26: be galiojančio dydžio grąžina null', () => {
    expect(buildDxf(c, cfg({ sizeCode: 55 }))).toBeNull();
  });
});
