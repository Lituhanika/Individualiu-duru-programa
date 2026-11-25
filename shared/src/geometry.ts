import type { Catalog, FrameInterval, HeightOption, SizeOption } from './types';

export interface Dimensions {
  widthMm: number;
  heightMm: number;
}

export const findSize = (c: Catalog, code: number): SizeOption | undefined =>
  c.sizes.find((s) => s.code === code);

export const findHeight = (c: Catalog, code: number): HeightOption | undefined =>
  c.heights.find((h) => h.code === code);

/** Pirmas intervalas, į kurį patenka sienos storis (ribos imtinai). */
export function findFrameInterval(c: Catalog, wallMm: number): FrameInterval | undefined {
  return [...c.frameIntervals]
    .sort((a, b) => a.minWallMm - b.minWallMm)
    .find((i) => wallMm >= i.minWallMm && wallMm <= i.maxWallMm);
}

/** Staktos išoriniai matmenys: varčia + profilis iš šonų ir viršaus (apačioje – grindys). */
export function frameOuter(c: Catalog, size: SizeOption, height: HeightOption): Dimensions {
  const p = c.geometry.frameProfileMm;
  return { widthMm: size.leafWidthMm + 2 * p, heightMm: height.leafHeightMm + p };
}

/** Mažiausia anga, į kurią telpa stakta su montavimo tarpais. */
export function requiredOpening(c: Catalog, size: SizeOption, height: HeightOption): Dimensions {
  const outer = frameOuter(c, size, height);
  const g = c.geometry.mountingGapMm;
  return { widthMm: outer.widthMm + 2 * g, heightMm: outer.heightMm + g };
}

export interface Suggestion {
  sizeCode?: number;
  heightCode?: number;
  intervalId?: string;
  messages: string[];
}

/**
 * Parametrų parinkimas pagal išmatuotą angą ir sienos storį:
 * parenkamas didžiausias dydis ir aukštis, kurie telpa į angą,
 * ir staktos reguliavimo intervalas.
 */
export function suggestParameters(
  c: Catalog,
  openingWidthMm: number,
  openingHeightMm: number,
  wallMm: number,
): Suggestion {
  const messages: string[] = [];
  const anyHeight = [...c.heights].sort((a, b) => a.leafHeightMm - b.leafHeightMm)[0];
  const anySize = [...c.sizes].sort((a, b) => a.leafWidthMm - b.leafWidthMm)[0];

  const size = anyHeight
    ? [...c.sizes]
        .sort((a, b) => b.leafWidthMm - a.leafWidthMm)
        .find((s) => requiredOpening(c, s, anyHeight).widthMm <= openingWidthMm)
    : undefined;
  const height = anySize
    ? [...c.heights]
        .sort((a, b) => b.leafHeightMm - a.leafHeightMm)
        .find((h) => requiredOpening(c, anySize, h).heightMm <= openingHeightMm)
    : undefined;
  const interval = findFrameInterval(c, wallMm);

  if (!size) messages.push(`Į ${openingWidthMm} mm pločio angą netelpa nė vienas kataloge esantis dydis.`);
  if (!height) messages.push(`Į ${openingHeightMm} mm aukščio angą netelpa nė vienas kataloge esantis aukštis.`);
  if (!interval) messages.push(`Sienos storiui ${wallMm} mm netinka nė vienas staktos reguliavimo intervalas.`);

  return { sizeCode: size?.code, heightCode: height?.code, intervalId: interval?.id, messages };
}
