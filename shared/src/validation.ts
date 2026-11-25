import { findFrameInterval, findHeight, findSize, requiredOpening } from './geometry';
import type { Catalog, DoorConfig, Issue } from './types';

/** Kiek angos plotis gali viršyti reikalingą, kol rodomas įspėjimas, mm. */
export const MAX_EXTRA_GAP_MM = 50;

const err = (field: Issue['field'], message: string): Issue => ({ field, level: 'klaida', message });
const warn = (field: Issue['field'], message: string): Issue => ({ field, level: 'ispejimas', message });

/** Tikrina durų parametrus pagal katalogo taisykles (FR3). */
export function validateConfig(c: Catalog, cfg: DoorConfig): Issue[] {
  const issues: Issue[] = [];

  if (!c.models.some((m) => m.id === cfg.modelId)) issues.push(err('modelId', 'Pasirinktas modelis kataloge nerastas.'));
  if (!c.finishes.some((f) => f.id === cfg.finishId)) issues.push(err('finishId', 'Pasirinkta apdaila kataloge nerasta.'));
  if (!c.handles.some((h) => h.id === cfg.handleId)) issues.push(err('handleId', 'Pasirinkta rankena kataloge nerasta.'));
  for (const id of cfg.optionIds) {
    if (!c.options.some((o) => o.id === id)) issues.push(err('optionIds', `Parinktis „${id}“ kataloge nerasta.`));
  }

  const size = findSize(c, cfg.sizeCode);
  const height = findHeight(c, cfg.heightCode);
  if (!size) issues.push(err('sizeCode', `Dydis „${cfg.sizeCode}“ kataloge nerastas.`));
  if (!height) issues.push(err('heightCode', `Aukštis „${cfg.heightCode}“ kataloge nerastas.`));

  if (!Number.isFinite(cfg.wallThicknessMm) || cfg.wallThicknessMm <= 0) {
    issues.push(err('wallThicknessMm', 'Įveskite sienos storį milimetrais.'));
  } else if (!findFrameInterval(c, cfg.wallThicknessMm)) {
    const min = Math.min(...c.frameIntervals.map((i) => i.minWallMm));
    const max = Math.max(...c.frameIntervals.map((i) => i.maxWallMm));
    issues.push(
      err('wallThicknessMm', `Sienos storis ${cfg.wallThicknessMm} mm nepatenka į staktos reguliavimo intervalus (${min}–${max} mm).`),
    );
  }

  if (size && height) {
    const need = requiredOpening(c, size, height);
    const w = cfg.openingWidthMm;
    const h = cfg.openingHeightMm;
    if (w != null) {
      if (w < need.widthMm) {
        issues.push(err('openingWidthMm', `Durys netelpa į angą: reikalingas angos plotis – ne mažiau kaip ${need.widthMm} mm.`));
      } else if (w - need.widthMm > MAX_EXTRA_GAP_MM) {
        issues.push(warn('openingWidthMm', `Anga ${w - need.widthMm} mm platesnė nei reikia – apsvarstykite didesnį dydį arba angos siaurinimą.`));
      }
    }
    if (h != null && h < need.heightMm) {
      issues.push(err('openingHeightMm', `Durys netelpa į angą: reikalingas angos aukštis – ne mažiau kaip ${need.heightMm} mm.`));
    }
  }

  const hasPrice = c.leafPrices.some((p) => p.modelId === cfg.modelId && p.finishId === cfg.finishId);
  if (!hasPrice && c.models.some((m) => m.id === cfg.modelId) && c.finishes.some((f) => f.id === cfg.finishId)) {
    issues.push(warn('finishId', 'Šiam modelio ir apdailos deriniui kaina nenurodyta – ją pateiks vadybininkas individualiai.'));
  }

  return issues;
}

export const hasErrors = (issues: Issue[]): boolean => issues.some((i) => i.level === 'klaida');

const CONSTRUCTIONS = ['aklina', 'remine', 'istiklinta'];
const APPLIES_TO = ['varcia', 'stakta'];

/** Katalogo struktūros ir reikšmių vientisumo patikrinimas prieš išsaugant (FR11). */
export function validateCatalog(c: Catalog): string[] {
  const problems: string[] = [];
  const lists = ['models', 'finishes', 'leafPrices', 'frameIntervals', 'sizes', 'heights', 'handles', 'options'] as const;
  if (!c || typeof c !== 'object' || !c.geometry || lists.some((k) => !Array.isArray(c[k]))) {
    return ['Katalogo duomenys neteisingi.'];
  }
  if (!(c.vatRate >= 0 && c.vatRate < 1)) problems.push('PVM tarifas turi būti tarp 0 ir 1.');

  const required: [string, unknown[]][] = [
    ['modelis', c.models], ['apdaila', c.finishes], ['staktos intervalas', c.frameIntervals],
    ['dydis', c.sizes], ['aukštis', c.heights], ['rankena', c.handles],
  ];
  for (const [name, list] of required) {
    if (list.length === 0) problems.push(`Kataloge turi būti bent vienas įrašas: ${name}.`);
  }

  const unique = (name: string, keys: (string | number)[]) => {
    const seen = new Set<string | number>();
    for (const k of keys) {
      if (k === '' || k == null) problems.push(`${name}: tuščias kodas.`);
      else if (seen.has(k)) problems.push(`${name}: kodas „${k}“ kartojasi.`);
      seen.add(k);
    }
  };
  unique('Modeliai', c.models.map((m) => m.id));
  unique('Apdailos', c.finishes.map((f) => f.id));
  unique('Staktos intervalai', c.frameIntervals.map((i) => i.id));
  unique('Dydžiai', c.sizes.map((s) => s.code));
  unique('Aukščiai', c.heights.map((h) => h.code));
  unique('Rankenos', c.handles.map((h) => h.id));
  unique('Parinktys', c.options.map((o) => o.id));

  const named: [string, { name: string }[]][] = [
    ['modelio', c.models], ['apdailos', c.finishes], ['rankenos', c.handles], ['parinkties', c.options],
  ];
  for (const [what, list] of named) {
    if (list.some((x) => typeof x.name !== 'string' || !x.name.trim())) problems.push(`Įveskite kiekvienos ${what} pavadinimą.`);
  }
  for (const m of c.models) {
    if (!CONSTRUCTIONS.includes(m.construction)) problems.push(`Modelio „${m.name}“ konstrukcija neteisinga.`);
  }
  for (const f of c.finishes) {
    if (!/^#[0-9a-fA-F]{6}$/.test(f.color)) problems.push(`Apdailos „${f.name}“ spalva turi būti HEX formatu (pvz., #c49a6c).`);
  }
  for (const o of c.options) {
    if (!APPLIES_TO.includes(o.appliesTo)) problems.push(`Parinkties „${o.name}“ taikymo dalis neteisinga.`);
  }
  for (const p of c.leafPrices) {
    if (!c.models.some((m) => m.id === p.modelId) || !c.finishes.some((f) => f.id === p.finishId)) {
      problems.push(`Varčios kaina ${p.modelId}/${p.finishId} nurodyta neegzistuojančiam modeliui ar apdailai.`);
    }
  }

  const positive: [string, number][] = [
    ['staktos profilio plotis', c.geometry.frameProfileMm],
    ...c.sizes.map((s): [string, number] => [`dydžio ${s.code} varčios plotis`, s.leafWidthMm]),
    ...c.heights.map((h): [string, number] => [`aukščio ${h.code} varčios aukštis`, h.leafHeightMm]),
  ];
  for (const [name, v] of positive) {
    if (!Number.isFinite(v) || v <= 0) problems.push(`Neteisingas ${name}: ${v}.`);
  }
  if (!Number.isFinite(c.geometry.mountingGapMm) || c.geometry.mountingGapMm < 0) {
    problems.push(`Neteisingas montavimo tarpas: ${c.geometry.mountingGapMm}.`);
  }

  const prices: [string, number][] = [
    ['atvirkštinio varstymo priemoka', c.reverseSwingSurcharge],
    ...c.leafPrices.map((p): [string, number] => [`varčios kaina ${p.modelId}/${p.finishId}`, p.price]),
    ...c.frameIntervals.map((i): [string, number] => [`staktos intervalo ${i.id} kaina`, i.price]),
    ...c.sizes.map((s): [string, number] => [`dydžio ${s.code} priemoka`, s.surcharge]),
    ...c.heights.map((h): [string, number] => [`aukščio ${h.code} priemoka`, h.surcharge]),
    ...c.handles.map((h): [string, number] => [`rankenos ${h.id} kaina`, h.price]),
    ...c.options.map((o): [string, number] => [`parinkties ${o.id} kaina`, o.price]),
  ];
  for (const [name, v] of prices) {
    if (!Number.isFinite(v) || v < 0) problems.push(`Neteisinga ${name}: ${v}.`);
  }
  for (const i of c.frameIntervals) {
    if (!(i.minWallMm < i.maxWallMm)) problems.push(`Intervale ${i.id} mažiausia reikšmė turi būti mažesnė už didžiausią.`);
  }
  return problems;
}
