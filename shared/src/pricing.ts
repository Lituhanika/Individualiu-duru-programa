import { findFrameInterval, findHeight, findSize } from './geometry';
import type { Catalog, DoorConfig, PriceBreakdown, PriceLine } from './types';

export const round2 = (n: number): number => Math.round((n + Number.EPSILON) * 100) / 100;

/**
 * Komplekto kainos skaičiavimas (FR7, FR8):
 * varčia (modelis × apdaila) + stakta (reguliavimo intervalas) + priemokos.
 * Prieš kviečiant konfigūracija turi būti patikrinta validateConfig().
 */
export function calculatePrice(c: Catalog, cfg: DoorConfig): PriceBreakdown {
  const lines: PriceLine[] = [];
  const model = c.models.find((m) => m.id === cfg.modelId);
  const finish = c.finishes.find((f) => f.id === cfg.finishId);
  const leaf = c.leafPrices.find((p) => p.modelId === cfg.modelId && p.finishId === cfg.finishId);

  if (!leaf) {
    return { lines: [], net: 0, vat: 0, gross: 0, individual: true };
  }
  lines.push({ label: `Varčia ${model?.name ?? cfg.modelId}, ${finish?.name ?? cfg.finishId}`, appliesTo: 'varcia', amount: leaf.price });

  const interval = findFrameInterval(c, cfg.wallThicknessMm);
  if (interval) lines.push({ label: `Stakta, reguliavimo intervalas ${interval.label}`, appliesTo: 'stakta', amount: interval.price });

  const size = findSize(c, cfg.sizeCode);
  if (size && size.surcharge > 0) lines.push({ label: `Priemoka už dydį „${size.code}“`, appliesTo: 'varcia', amount: size.surcharge });

  const height = findHeight(c, cfg.heightCode);
  if (height && height.surcharge > 0) lines.push({ label: `Priemoka už aukštį „${height.code}“`, appliesTo: 'varcia', amount: height.surcharge });

  if (cfg.swing === 'atvirkstinis' && c.reverseSwingSurcharge > 0) {
    lines.push({ label: 'Priemoka už atvirkštinį varstymą', appliesTo: 'stakta', amount: c.reverseSwingSurcharge });
  }

  const handle = c.handles.find((h) => h.id === cfg.handleId);
  if (handle && handle.price > 0) lines.push({ label: handle.name, appliesTo: 'varcia', amount: handle.price });

  for (const id of cfg.optionIds) {
    const o = c.options.find((x) => x.id === id);
    if (o) lines.push({ label: o.name, appliesTo: o.appliesTo, amount: o.price });
  }

  const net = round2(lines.reduce((s, l) => s + l.amount, 0));
  const vat = round2(net * c.vatRate);
  return { lines, net, vat, gross: round2(net + vat), individual: false };
}
