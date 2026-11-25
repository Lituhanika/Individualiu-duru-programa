import { describe, expect, it } from 'vitest';
import {
  calculatePrice,
  defaultCatalog as c,
  defaultConfig,
  findFrameInterval,
  frameOuter,
  hasErrors,
  requiredOpening,
  suggestParameters,
  validateCatalog,
  validateConfig,
  type DoorConfig,
} from './index';

const cfg = (over: Partial<DoorConfig> = {}): DoorConfig => ({ ...defaultConfig, ...over });

describe('Geometrija (FR2)', () => {
  it('T1: apskaičiuoja staktos išorinius matmenis ir reikalingą angą', () => {
    const size = c.sizes.find((s) => s.code === 80)!;
    const height = c.heights.find((h) => h.code === 200)!;
    expect(frameOuter(c, size, height)).toEqual({ widthMm: 860, heightMm: 2030 });
    expect(requiredOpening(c, size, height)).toEqual({ widthMm: 880, heightMm: 2040 });
  });

  it('T2: parenka staktos intervalą pagal sienos storį, ribinė reikšmė priskiriama pirmam intervalui', () => {
    expect(findFrameInterval(c, 100)?.id).toBe('B');
    expect(findFrameInterval(c, 95)?.id).toBe('A');
    expect(findFrameInterval(c, 300)).toBeUndefined();
  });
});

describe('Parametrų parinkimas pagal angą (FR2)', () => {
  it('T3: parenka didžiausią telpantį dydį, aukštį ir intervalą', () => {
    expect(suggestParameters(c, 900, 2100, 140)).toEqual({ sizeCode: 80, heightCode: 200, intervalId: 'C', messages: [] });
  });

  it('T4: praneša, kai į angą netelpa joks dydis', () => {
    const s = suggestParameters(c, 500, 2100, 100);
    expect(s.sizeCode).toBeUndefined();
    expect(s.messages).toHaveLength(1);
  });
});

describe('Parametrų tikrinimas (FR3)', () => {
  it('T5: teisinga konfigūracija neturi klaidų', () => {
    expect(validateConfig(c, cfg())).toEqual([]);
  });

  it('T6: per storai sienai grąžina klaidą', () => {
    const issues = validateConfig(c, cfg({ wallThicknessMm: 300 }));
    expect(hasErrors(issues)).toBe(true);
    expect(issues[0]?.field).toBe('wallThicknessMm');
  });

  it('T7: per siaurai angai grąžina klaidą, per plačiai – įspėjimą', () => {
    expect(validateConfig(c, cfg({ openingWidthMm: 870 }))[0]).toMatchObject({ field: 'openingWidthMm', level: 'klaida' });
    expect(validateConfig(c, cfg({ openingWidthMm: 960 }))[0]).toMatchObject({ field: 'openingWidthMm', level: 'ispejimas' });
  });

  it('T8: nežinomas modelis yra klaida', () => {
    expect(hasErrors(validateConfig(c, cfg({ modelId: 'nera' })))).toBe(true);
  });
});

describe('Kainos skaičiavimas (FR7, FR8)', () => {
  it('T9: bazinė kaina – varčia + stakta, PVM 21 %', () => {
    const p = calculatePrice(c, cfg());
    expect(p.lines.map((l) => l.amount)).toEqual([175, 85]);
    expect(p).toMatchObject({ net: 260, vat: 54.6, gross: 314.6, individual: false });
  });

  it('T10: pritaiko visas priemokas', () => {
    const p = calculatePrice(
      c,
      cfg({
        modelId: 'minimal', finishId: 'balta', sizeCode: 100, heightCode: 220, wallThicknessMm: 80,
        swing: 'atvirkstinis', handleId: 'auksine', optionIds: ['trecias-vyris', 'slenkstis'],
      }),
    );
    expect(p.lines).toHaveLength(8);
    expect(p).toMatchObject({ net: 350, vat: 73.5, gross: 423.5 });
  });

  it('T11: deriniui be kainos grąžina individualią kainą ir įspėjimą', () => {
    const config = cfg({ modelId: 'lumen', finishId: 'riesutas' });
    expect(calculatePrice(c, config)).toMatchObject({ individual: true, gross: 0 });
    expect(validateConfig(c, config)[0]?.level).toBe('ispejimas');
  });
});

describe('Katalogo tikrinimas (FR11)', () => {
  it('T12: neigiama kaina ir neteisingas intervalas aptinkami', () => {
    const bad = structuredClone(c);
    bad.handles[0]!.price = -5;
    bad.frameIntervals[0]!.maxWallMm = 10;
    expect(validateCatalog(c)).toEqual([]);
    expect(validateCatalog(bad)).toHaveLength(2);
  });

  it('T12a: aptinka katalogo struktūros klaidas', () => {
    const bad = structuredClone(c);
    bad.models.push({ id: 'minimal', name: '', construction: 'aklina' });
    bad.finishes[0]!.color = 'balta';
    bad.leafPrices.push({ modelId: 'nera', finishId: 'balta', price: 10 });
    bad.sizes[0]!.leafWidthMm = 0;
    const problems = validateCatalog(bad);
    expect(problems.some((p) => p.includes('kartojasi'))).toBe(true);
    expect(problems.some((p) => p.includes('pavadinimą'))).toBe(true);
    expect(problems.some((p) => p.includes('HEX'))).toBe(true);
    expect(problems.some((p) => p.includes('neegzistuojančiam'))).toBe(true);
    expect(problems.some((p) => p.includes('varčios plotis'))).toBe(true);
    expect(validateCatalog({ ...c, handles: [] })).toContain('Kataloge turi būti bent vienas įrašas: rankena.');
  });
});
