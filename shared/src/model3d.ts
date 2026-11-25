import { findFrameInterval, findHeight, findSize, frameOuter } from './geometry';
import type { Catalog, DoorConfig } from './types';

/**
 * 3D durų modelio sudarymas (FR12). Funkcija grąžina detalių sąrašą milimetrais
 * ir nepriklauso nuo atvaizdavimo bibliotekos – sąsaja jį paverčia Three.js objektais.
 *
 * Koordinatės: x – per angos plotį (0 – kairysis staktos kraštas, žiūrint iš varstymo pusės),
 * y – aukštyn nuo grindų, z – per sienos storį (+z – varstymo pusė, standartinis varstymas).
 */

export type Material3D = 'frame' | 'leaf' | 'panel' | 'glass' | 'metal' | 'grille' | 'seal' | 'wall' | 'floor';

export interface Part3D {
  id: string;
  shape: 'box' | 'cylinder';
  /** box: [plotis x, aukštis y, gylis z]; cylinder: [spindulys, ilgis, 0]. */
  size: [number, number, number];
  /** Detalės centras. Varčios detalėms – varčios koordinatėmis (nuo vyrių ašies). */
  position: [number, number, number];
  /** Cilindro ašis. */
  axis?: 'x' | 'y' | 'z';
  material: Material3D;
  /** true – detalė priklauso varčiai ir sukasi kartu su ja. */
  moving: boolean;
}

export interface DoorModel3D {
  parts: Part3D[];
  /** Vyrių ašies taškas pasaulio koordinatėmis. */
  pivot: [number, number, number];
  /** Sukimo apie y ašį ženklas, kad varčia atsidarytų į varstymo pusę. */
  openSign: 1 | -1;
  /** Kuria z kryptimi varčia atsidaro (+1 – į žiūrovo pusę). */
  swingSide: 1 | -1;
  frame: { widthMm: number; heightMm: number; depthMm: number };
  leaf: { widthMm: number; heightMm: number; thicknessMm: number };
}

export const LEAF_THICKNESS_MM = 40;
const WALL_EXTRA_MM = 700;
const WALL_ABOVE_MM = 500;

export function buildDoorModel3D(c: Catalog, cfg: DoorConfig): DoorModel3D | null {
  const size = findSize(c, cfg.sizeCode);
  const height = findHeight(c, cfg.heightCode);
  if (!size || !height) return null;

  const model = c.models.find((m) => m.id === cfg.modelId);
  const p = c.geometry.frameProfileMm;
  const g = c.geometry.mountingGapMm;
  const { widthMm: W, heightMm: H } = frameOuter(c, size, height);
  const L = size.leafWidthMm;
  const LH = height.leafHeightMm;
  const T = LEAF_THICKNESS_MM;
  // Stakta reguliuojama pagal sienos storį; jei storis netinka nė vienam intervalui – artimiausia riba.
  const interval = findFrameInterval(c, cfg.wallThicknessMm);
  const D = Math.max(T + 20, interval ? cfg.wallThicknessMm : Math.max(60, cfg.wallThicknessMm || 100));

  const left = cfg.hingeSide === 'kairines';
  const zs: 1 | -1 = cfg.swing === 'atvirkstinis' ? -1 : 1; // varstymo pusė
  const dir = left ? 1 : -1; // kuria x kryptimi varčia tęsiasi nuo vyrių
  const has = (id: string) => cfg.optionIds.includes(id);

  const parts: Part3D[] = [];
  const box = (id: string, material: Material3D, moving: boolean, size3: [number, number, number], pos: [number, number, number]) =>
    parts.push({ id, shape: 'box', size: size3, position: pos, material, moving });
  const cyl = (id: string, material: Material3D, moving: boolean, r: number, len: number, axis: 'x' | 'y' | 'z', pos: [number, number, number]) =>
    parts.push({ id, shape: 'cylinder', size: [r, len, 0], axis, position: pos, material, moving });

  // Varčios detalė pagal varčios koordinates: x nuo vyrių krašto [a, b], y [y1, y2], gylis – visas storis.
  const leafCenterZ = -zs * (T / 2);
  const leafBox = (id: string, material: Material3D, a: number, b: number, y1: number, y2: number, depth = T) =>
    box(id, material, true, [b - a, y2 - y1, depth], [dir * (a + b) / 2, (y1 + y2) / 2, leafCenterZ]);

  // --- Statinės dalys: grindys, siena, stakta ---
  box('grindys', 'floor', false, [W + 2 * WALL_EXTRA_MM, 10, 1800], [W / 2, -5, 0]);
  box('siena-kaire', 'wall', false, [WALL_EXTRA_MM - g, H + g + WALL_ABOVE_MM, D], [-g - (WALL_EXTRA_MM - g) / 2, (H + g + WALL_ABOVE_MM) / 2, 0]);
  box('siena-desine', 'wall', false, [WALL_EXTRA_MM - g, H + g + WALL_ABOVE_MM, D], [W + g + (WALL_EXTRA_MM - g) / 2, (H + g + WALL_ABOVE_MM) / 2, 0]);
  box('siena-virsus', 'wall', false, [W + 2 * g, WALL_ABOVE_MM, D], [W / 2, H + g + WALL_ABOVE_MM / 2, 0]);

  box('stakta-kaire', 'frame', false, [p, H, D], [p / 2, H / 2, 0]);
  box('stakta-desine', 'frame', false, [p, H, D], [W - p / 2, H / 2, 0]);
  box('stakta-virsus', 'frame', false, [W - 2 * p, p, D], [W / 2, LH + p / 2, 0]);

  // --- Varčia ---
  if (model?.construction === 'istiklinta') {
    const sx = 140;
    const top = 180;
    const glassBottom = LH * 0.38;
    leafBox('varcia-kaire', 'leaf', 0, sx, 0, LH);
    leafBox('varcia-desine', 'leaf', L - sx, L, 0, LH);
    leafBox('varcia-apacia', 'leaf', sx, L - sx, 0, glassBottom);
    leafBox('varcia-virsus', 'leaf', sx, L - sx, LH - top, LH);
    leafBox('stiklas', 'glass', sx, L - sx, glassBottom, LH - top, 8);
  } else {
    leafBox('varcia', 'leaf', 0, L, 0, LH);
    if (model?.construction === 'remine') {
      leafBox('filingas-virsus', 'panel', 110, L - 110, LH * 0.55, LH - 150, T + 8);
      leafBox('filingas-apacia', 'panel', 110, L - 110, 150, LH * 0.48, T + 8);
    }
  }

  // Rankena abiejose varčios pusėse: rozetė, kaklelis ir svirtis, nukreipta į vyrių pusę.
  const hx = dir * (L - 75);
  const handleY = 1000;
  for (const [side, face] of [['priekis', 0], ['galas', -zs * T]] as const) {
    const out = side === 'priekis' ? zs : -zs; // kryptis nuo varčios paviršiaus
    cyl(`rozete-${side}`, 'metal', true, 32, 10, 'z', [hx, handleY, face + out * 5]);
    cyl(`kaklelis-${side}`, 'metal', true, 10, 40, 'z', [hx, handleY, face + out * 25]);
    box(`svirtis-${side}`, 'metal', true, [150, 24, 18], [hx - dir * 75, handleY, face + out * 45]);
  }
  if (has('magnetine-spyna')) {
    box('magnetine-spyna', 'metal', true, [20, 45, 4], [hx, handleY - 112, zs * 2]);
  }
  if (has('ventiliacija')) leafBox('ventiliacija', 'grille', L / 2 - 150, L / 2 + 150, 100, 190, T + 4);
  if (has('slenkstis')) leafBox('slenkstis', 'seal', 20, L - 20, 4, 18, T - 10);

  // Vyriai – ant vyrių ašies (statiniai, ašis nejuda).
  const pivot: [number, number, number] = [left ? p : W - p, 0, zs * (D / 2)];
  const hingeYs = [LH - 250, 250, ...(has('trecias-vyris') ? [LH / 2] : [])];
  hingeYs.forEach((y, i) => cyl(`vyris-${i + 1}`, 'metal', false, 8, 100, 'y', [pivot[0], y, pivot[2]]));

  return {
    parts,
    pivot,
    openSign: (-dir * zs) as 1 | -1,
    swingSide: zs,
    frame: { widthMm: W, heightMm: H, depthMm: D },
    leaf: { widthMm: L, heightMm: LH, thicknessMm: T },
  };
}

/**
 * Taško varčios koordinatėmis padėtis pasaulio koordinatėmis, kai varčia atidaryta kampu angleDeg.
 * Naudojama testuose ir gali būti naudojama susidūrimams tikrinti.
 */
export function leafPointToWorld(m: DoorModel3D, point: [number, number, number], angleDeg: number): [number, number, number] {
  const a = (m.openSign * angleDeg * Math.PI) / 180;
  const [x, y, z] = point;
  // Sukimas apie y ašį (dešinės rankos taisyklė, kaip Three.js).
  const xr = x * Math.cos(a) + z * Math.sin(a);
  const zr = -x * Math.sin(a) + z * Math.cos(a);
  return [m.pivot[0] + xr, m.pivot[1] + y, m.pivot[2] + zr];
}
