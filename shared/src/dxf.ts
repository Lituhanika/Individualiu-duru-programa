import { findFrameInterval, findHeight, findSize, frameOuter } from './geometry';
import type { Catalog, DoorConfig } from './types';

/**
 * Durų brėžinio eksportas DXF formatu (FR13).
 * Generuojamas AutoCAD R12 (AC1009) ASCII DXF failas milimetrais, kurį atidaro AutoCAD,
 * LibreCAD, DraftSight, QCAD ir kitos CAD programos. Brėžinys atitinka ekrane rodomą SVG:
 * priekinis vaizdas (grindys – y = 0) ir po juo – planas su varstymo kryptimi.
 */

export const DXF_LAYERS = [
  { name: 'STAKTA', color: 1 },
  { name: 'VARCIA', color: 3 },
  { name: 'FURNITURA', color: 5 },
  { name: 'SIENA', color: 8 },
  { name: 'ANGA', color: 6, ltype: 'DASHED' },
  { name: 'VARSTYMAS', color: 4, ltype: 'DASHED' },
  { name: 'MATMENYS', color: 2 },
  { name: 'TEKSTAS', color: 7 },
] as const;

export type DxfLayer = (typeof DXF_LAYERS)[number]['name'];

const num = (n: number): string => String(Math.round(n * 1000) / 1000);

/**
 * R12 DXF failai nenaudoja Unicode, todėl tekstas koduojamas Baltijos kodų lentele Windows-1257
 * (antraštėje $DWGCODEPAGE = ANSI_1257). Lentelė apima lietuviškas raides.
 */
const CP1257: Record<string, number> = {
  Ą: 0xc0, Į: 0xc1, Ę: 0xc6, Č: 0xc8, Ė: 0xcb, Š: 0xd0, Ų: 0xd8, Ū: 0xdb, Ž: 0xde,
  ą: 0xe0, į: 0xe1, ę: 0xe6, č: 0xe8, ė: 0xeb, š: 0xf0, ų: 0xf8, ū: 0xfb, ž: 0xfe,
};

/**
 * Paruošia tekstą DXF failui: tipografinius ženklus pakeičia ASCII atitikmenimis,
 * lietuviškas raides palieka (jos užkoduojamos encodeDxf), kitus simbolius užrašo \U+XXXX forma.
 */
export const dxfText = (s: string): string =>
  [...s.replace(/[„“”]/g, '"').replace(/×/g, 'x').replace(/[–—]/g, '-')].map((ch) => {
    const code = ch.codePointAt(0)!;
    return code < 128 || ch in CP1257 ? ch : `\\U+${code.toString(16).toUpperCase().padStart(4, '0')}`;
  }).join('');

/** Užkoduoja buildDxf rezultatą Windows-1257 baitais, kuriuos reikia įrašyti į .dxf failą. */
export function encodeDxf(dxf: string): Uint8Array {
  const out = new Uint8Array(dxf.length);
  let n = 0;
  for (const ch of dxf) {
    const code = ch.codePointAt(0)!;
    out[n++] = code < 128 ? code : CP1257[ch] ?? 0x3f; // '?' – neturėtų pasitaikyti po dxfText
  }
  return out.subarray(0, n);
}

class DxfWriter {
  private out: string[] = [];
  minX = Infinity;
  minY = Infinity;
  maxX = -Infinity;
  maxY = -Infinity;

  private pair(code: number, value: string | number) {
    this.out.push(String(code), typeof value === 'number' ? num(value) : value);
  }

  private extend(x: number, y: number) {
    this.minX = Math.min(this.minX, x);
    this.minY = Math.min(this.minY, y);
    this.maxX = Math.max(this.maxX, x);
    this.maxY = Math.max(this.maxY, y);
  }

  line(layer: DxfLayer, x1: number, y1: number, x2: number, y2: number) {
    this.pair(0, 'LINE');
    this.pair(8, layer);
    this.pair(10, x1); this.pair(20, y1); this.pair(30, 0);
    this.pair(11, x2); this.pair(21, y2); this.pair(31, 0);
    this.extend(x1, y1);
    this.extend(x2, y2);
  }

  rect(layer: DxfLayer, x: number, y: number, w: number, h: number) {
    this.line(layer, x, y, x + w, y);
    this.line(layer, x + w, y, x + w, y + h);
    this.line(layer, x + w, y + h, x, y + h);
    this.line(layer, x, y + h, x, y);
  }

  circle(layer: DxfLayer, cx: number, cy: number, r: number) {
    this.pair(0, 'CIRCLE');
    this.pair(8, layer);
    this.pair(10, cx); this.pair(20, cy); this.pair(30, 0);
    this.pair(40, r);
    this.extend(cx - r, cy - r);
    this.extend(cx + r, cy + r);
  }

  /** Lankas prieš laikrodžio rodyklę nuo startDeg iki endDeg. */
  arc(layer: DxfLayer, cx: number, cy: number, r: number, startDeg: number, endDeg: number) {
    this.pair(0, 'ARC');
    this.pair(8, layer);
    this.pair(10, cx); this.pair(20, cy); this.pair(30, 0);
    this.pair(40, r);
    this.pair(50, startDeg);
    this.pair(51, endDeg);
    this.extend(cx - r, cy - r);
    this.extend(cx + r, cy + r);
  }

  /** Tekstas; align: 0 – kairė, 1 – centras. rotation – laipsniais. */
  text(layer: DxfLayer, x: number, y: number, height: number, value: string, align: 0 | 1 = 0, rotation = 0) {
    this.pair(0, 'TEXT');
    this.pair(8, layer);
    this.pair(10, x); this.pair(20, y); this.pair(30, 0);
    this.pair(40, height);
    this.pair(1, dxfText(value));
    if (rotation) this.pair(50, rotation);
    if (align) {
      this.pair(72, align);
      this.pair(11, x); this.pair(21, y); this.pair(31, 0);
    }
    this.extend(x, y);
  }

  entities(): string[] {
    return this.out;
  }
}

const TEXT_H = 55;

function hDim(w: DxfWriter, x1: number, x2: number, y: number, label: string) {
  w.line('MATMENYS', x1, y, x2, y);
  w.line('MATMENYS', x1, y - 30, x1, y + 30);
  w.line('MATMENYS', x2, y - 30, x2, y + 30);
  w.text('MATMENYS', (x1 + x2) / 2, y + 18, TEXT_H, label, 1);
}

function vDim(w: DxfWriter, y1: number, y2: number, x: number, label: string) {
  w.line('MATMENYS', x, y1, x, y2);
  w.line('MATMENYS', x - 30, y1, x + 30, y1);
  w.line('MATMENYS', x - 30, y2, x + 30, y2);
  w.text('MATMENYS', x - 18, (y1 + y2) / 2, TEXT_H, label, 1, 90);
}

/** Sukuria DXF failo turinį. Grąžina null, jei konfigūracijoje nėra galiojančio dydžio ar aukščio. */
export function buildDxf(c: Catalog, cfg: DoorConfig): string | null {
  const size = findSize(c, cfg.sizeCode);
  const height = findHeight(c, cfg.heightCode);
  if (!size || !height) return null;

  const model = c.models.find((m) => m.id === cfg.modelId);
  const finish = c.finishes.find((f) => f.id === cfg.finishId);
  const interval = findFrameInterval(c, cfg.wallThicknessMm);
  const p = c.geometry.frameProfileMm;
  const { widthMm: W, heightMm: H } = frameOuter(c, size, height);
  const L = size.leafWidthMm;
  const LH = height.leafHeightMm;
  const left = cfg.hingeSide === 'kairines';
  const reverse = cfg.swing === 'atvirkstinis';
  const has = (id: string) => cfg.optionIds.includes(id);
  const w = new DxfWriter();

  // Stačiakampis SVG koordinatėmis (y žemyn nuo staktos viršaus) → DXF (y aukštyn nuo grindų).
  const svgRect = (layer: DxfLayer, x: number, ySvg: number, rw: number, rh: number) => w.rect(layer, x, H - ySvg - rh, rw, rh);

  // --- Priekinis vaizdas ---
  w.text('TEKSTAS', -320, H + 120, TEXT_H, 'Priekinis vaizdas (iš varstymo pusės)');

  const ow = cfg.openingWidthMm ?? null;
  const oh = cfg.openingHeightMm ?? null;
  if (ow != null && oh != null) w.rect('ANGA', (W - ow) / 2, 0, ow, oh);

  // Stakta: išorinis ir vidinis kontūras (apačioje atvira – grindys).
  w.line('STAKTA', 0, 0, 0, H);
  w.line('STAKTA', 0, H, W, H);
  w.line('STAKTA', W, H, W, 0);
  w.line('STAKTA', W - p, 0, W - p, LH);
  w.line('STAKTA', W - p, LH, p, LH);
  w.line('STAKTA', p, LH, p, 0);
  w.line('STAKTA', 0, 0, p, 0);
  w.line('STAKTA', W - p, 0, W, 0);

  w.rect('VARCIA', p, 0, L, LH);
  if (model?.construction === 'remine') {
    svgRect('VARCIA', p + 110, p + 150, L - 220, LH * 0.45 - 150);
    svgRect('VARCIA', p + 110, p + LH * 0.52, L - 220, LH * 0.48 - 150);
  } else if (model?.construction === 'istiklinta') {
    svgRect('VARCIA', p + 140, p + 180, L - 280, LH * 0.62 - 180);
  }

  if (has('ventiliacija')) {
    svgRect('FURNITURA', p + L / 2 - 150, p + LH - 190, 300, 90);
    for (let i = 0; i < 4; i++) {
      const y = H - (p + LH - 170 + i * 17);
      w.line('FURNITURA', p + L / 2 - 120, y, p + L / 2 + 120, y);
    }
  }
  if (has('slenkstis')) svgRect('FURNITURA', p + 20, p + LH - 18, L - 40, 14);

  const hingeX = left ? p - 8 : p + L - 8;
  for (const y of [p + 200, p + LH - 300, ...(has('trecias-vyris') ? [p + LH / 2 - 50] : [])]) {
    svgRect('FURNITURA', hingeX, y, 16, 100);
  }
  const handleX = left ? p + L - 75 : p + 75;
  const handleY = 1000;
  w.circle('FURNITURA', handleX, handleY, 32);
  w.rect('FURNITURA', left ? handleX - 150 : handleX, handleY - 12, 150, 24);
  if (has('magnetine-spyna')) w.rect('FURNITURA', handleX - 10, handleY - 135, 20, 45);

  w.line('SIENA', -250, 0, W + 250, 0);

  hDim(w, 0, W, -190, `${W} mm (stakta)`);
  hDim(w, p, p + L, -360, `${L} mm (varčia)`);
  vDim(w, 0, H, W + 200, `${H} mm (stakta)`);
  vDim(w, 0, LH, W + 380, `${LH} mm (varčia)`);

  // --- Planas ---
  const wall = Math.max(40, cfg.wallThicknessMm);
  const planTop = -520 - (reverse ? L : 0); // sienos viršaus (varstymo pusės) linija
  const planBottom = planTop - wall;
  w.text('TEKSTAS', -320, planTop + (reverse ? L : 0) + 60, TEXT_H,
    `Planas: ${left ? 'kairinės' : 'dešininės'}, ${reverse ? 'atvirkštinis' : 'standartinis'} varstymas, siena ${cfg.wallThicknessMm} mm`);
  w.rect('SIENA', -250, planBottom, 250, wall);
  w.rect('SIENA', W, planBottom, 250, wall);
  w.rect('STAKTA', 0, planBottom, p, wall);
  w.rect('STAKTA', W - p, planBottom, p, wall);

  // Standartinis varstymas – varčia atsidaro žemyn (nuo sienos apatinės plokštumos), atvirkštinis – aukštyn.
  const face = reverse ? planTop : planBottom;
  const hx = left ? p : W - p;
  const openDir = reverse ? 90 : 270;
  const closedDir = left ? 0 : 180;
  w.line('VARCIA', hx, face, hx, reverse ? face + L : face - L);
  // Lankas visada 90°, braižomas prieš laikrodžio rodyklę.
  const start = (closedDir + 90) % 360 === openDir ? closedDir : openDir;
  w.arc('VARSTYMAS', hx, face, L, start, (start + 90) % 360);

  // --- Užrašas ---
  const infoY = planBottom - (reverse ? 0 : L) - 160;
  const info = [
    `Modelis: ${model?.name ?? cfg.modelId}, apdaila ${finish?.name ?? cfg.finishId}`,
    `Varčia „${size.code}“ × „${height.code}“: ${L} × ${LH} mm; stakta ${W} × ${H} mm`,
    `Sienos storis ${cfg.wallThicknessMm} mm, staktos intervalas ${interval?.label ?? '—'}`,
    ...(ow != null && oh != null ? [`Anga ${ow} × ${oh} mm`] : []),
  ];
  info.forEach((t, i) => w.text('TEKSTAS', -320, infoY - i * 90, TEXT_H, t));

  return assemble(w);
}

function assemble(w: DxfWriter): string {
  const o: string[] = [];
  const pair = (code: number, v: string | number) => o.push(String(code), typeof v === 'number' ? num(v) : v);

  pair(0, 'SECTION'); pair(2, 'HEADER');
  pair(9, '$ACADVER'); pair(1, 'AC1009');
  pair(9, '$DWGCODEPAGE'); pair(3, 'ANSI_1257');
  pair(9, '$INSUNITS'); pair(70, 4); // milimetrai
  pair(9, '$EXTMIN'); pair(10, w.minX); pair(20, w.minY); pair(30, 0);
  pair(9, '$EXTMAX'); pair(10, w.maxX); pair(20, w.maxY); pair(30, 0);
  pair(0, 'ENDSEC');

  pair(0, 'SECTION'); pair(2, 'TABLES');
  pair(0, 'TABLE'); pair(2, 'LTYPE'); pair(70, 2);
  pair(0, 'LTYPE'); pair(2, 'CONTINUOUS'); pair(70, 0); pair(3, 'Solid line'); pair(72, 65); pair(73, 0); pair(40, 0);
  pair(0, 'LTYPE'); pair(2, 'DASHED'); pair(70, 0); pair(3, '__ __ __'); pair(72, 65); pair(73, 2); pair(40, 50);
  pair(49, 30); pair(49, -20);
  pair(0, 'ENDTAB');
  pair(0, 'TABLE'); pair(2, 'LAYER'); pair(70, DXF_LAYERS.length);
  for (const l of DXF_LAYERS) {
    pair(0, 'LAYER'); pair(2, l.name); pair(70, 0); pair(62, l.color); pair(6, 'ltype' in l ? l.ltype : 'CONTINUOUS');
  }
  pair(0, 'ENDTAB');
  pair(0, 'ENDSEC');

  pair(0, 'SECTION'); pair(2, 'ENTITIES');
  o.push(...w.entities());
  pair(0, 'ENDSEC');
  pair(0, 'EOF');
  return `${o.join('\r\n')}\r\n`;
}
