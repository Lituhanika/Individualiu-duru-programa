import type { Catalog, DoorConfig } from './types';

/**
 * Pavyzdinis katalogas alfa versijai. Kainos ir matmenys yra iliustraciniai
 * (ne konkretaus gamintojo), jų struktūra atitinka analizuotą kainoraščio logiką:
 * varčia + stakta pagal reguliavimo intervalą + priemokos.
 */
export const defaultCatalog: Catalog = {
  vatRate: 0.21,
  reverseSwingSurcharge: 45,
  geometry: { frameProfileMm: 30, mountingGapMm: 10 },
  models: [
    { id: 'minimal', name: 'Minimal', construction: 'aklina' },
    { id: 'klasika', name: 'Klasika', construction: 'remine' },
    { id: 'lumen', name: 'Lumen', construction: 'istiklinta' },
  ],
  finishes: [
    { id: 'balta', name: 'Balta', color: '#f4f3ef' },
    { id: 'azuolas', name: 'Ąžuolas', color: '#c49a6c' },
    { id: 'riesutas', name: 'Riešutas', color: '#6b4a32' },
    { id: 'pilka', name: 'Pilka', color: '#a3a39f' },
  ],
  leafPrices: [
    { modelId: 'minimal', finishId: 'balta', price: 120 },
    { modelId: 'minimal', finishId: 'azuolas', price: 140 },
    { modelId: 'minimal', finishId: 'riesutas', price: 150 },
    { modelId: 'minimal', finishId: 'pilka', price: 130 },
    { modelId: 'klasika', finishId: 'balta', price: 150 },
    { modelId: 'klasika', finishId: 'azuolas', price: 175 },
    { modelId: 'klasika', finishId: 'riesutas', price: 185 },
    { modelId: 'klasika', finishId: 'pilka', price: 160 },
    { modelId: 'lumen', finishId: 'balta', price: 180 },
    { modelId: 'lumen', finishId: 'azuolas', price: 205 },
    { modelId: 'lumen', finishId: 'pilka', price: 190 },
    // Lumen + Riešutas sąmoningai be kainos – individualios kainos scenarijus.
  ],
  frameIntervals: [
    { id: 'A', label: 'A (75–95 mm)', minWallMm: 75, maxWallMm: 95, price: 80 },
    { id: 'B', label: 'B (95–135 mm)', minWallMm: 95, maxWallMm: 135, price: 85 },
    { id: 'C', label: 'C (135–175 mm)', minWallMm: 135, maxWallMm: 175, price: 92 },
    { id: 'D', label: 'D (175–215 mm)', minWallMm: 175, maxWallMm: 215, price: 100 },
    { id: 'E', label: 'E (215–255 mm)', minWallMm: 215, maxWallMm: 255, price: 110 },
  ],
  sizes: [
    { code: 60, leafWidthMm: 600, surcharge: 0 },
    { code: 70, leafWidthMm: 700, surcharge: 0 },
    { code: 80, leafWidthMm: 800, surcharge: 0 },
    { code: 90, leafWidthMm: 900, surcharge: 0 },
    { code: 100, leafWidthMm: 1000, surcharge: 15 },
    { code: 110, leafWidthMm: 1100, surcharge: 25 },
  ],
  heights: [
    { code: 200, leafHeightMm: 2000, surcharge: 0 },
    { code: 210, leafHeightMm: 2100, surcharge: 12 },
    { code: 220, leafHeightMm: 2200, surcharge: 20 },
  ],
  handles: [
    { id: 'standartine', name: 'Standartinė rankena (sidabrinė)', price: 0 },
    { id: 'juoda', name: 'Rankena Modern (juoda)', price: 18 },
    { id: 'auksine', name: 'Rankena Elegance (aukso spalvos)', price: 32 },
  ],
  options: [
    { id: 'trecias-vyris', name: 'Trečias vyris', price: 12, appliesTo: 'stakta' },
    { id: 'ventiliacija', name: 'Ventiliacinė anga', price: 10, appliesTo: 'varcia' },
    { id: 'slenkstis', name: 'Automatiškai nusileidžiantis slenkstis', price: 26, appliesTo: 'varcia' },
    { id: 'magnetine-spyna', name: 'Magnetinė spyna', price: 15, appliesTo: 'varcia' },
  ],
};

export const defaultConfig: DoorConfig = {
  modelId: 'klasika',
  finishId: 'azuolas',
  sizeCode: 80,
  heightCode: 200,
  wallThicknessMm: 100,
  hingeSide: 'kairines',
  swing: 'standartinis',
  handleId: 'standartine',
  optionIds: [],
  openingWidthMm: null,
  openingHeightMm: null,
};
