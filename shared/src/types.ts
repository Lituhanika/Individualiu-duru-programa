/** Varčios vyrių pusė, žiūrint iš varstymo pusės. */
export type HingeSide = 'kairines' | 'desinines';
/** Varstymo būdas: standartinis arba atvirkštinis (su atvirkštine užlaida). */
export type Swing = 'standartinis' | 'atvirkstinis';
/** Varčios konstrukcija – nuo jos priklauso brėžinio užpildas. */
export type Construction = 'aklina' | 'remine' | 'istiklinta';
/** Kuriai komplekto daliai taikoma priemoka. */
export type AppliesTo = 'varcia' | 'stakta';

export interface DoorModel {
  id: string;
  name: string;
  construction: Construction;
}

export interface Finish {
  id: string;
  name: string;
  /** Spalva brėžiniui (HEX). */
  color: string;
}

/** Varčios kaina pagal modelį ir apdailą, Eur be PVM. */
export interface LeafPrice {
  modelId: string;
  finishId: string;
  price: number;
}

/** Staktos reguliavimo intervalas pagal sienos storį. */
export interface FrameInterval {
  id: string;
  label: string;
  minWallMm: number;
  maxWallMm: number;
  price: number;
}

export interface SizeOption {
  /** Dydžio kodas, pvz., 80. */
  code: number;
  leafWidthMm: number;
  surcharge: number;
}

export interface HeightOption {
  code: number;
  leafHeightMm: number;
  surcharge: number;
}

export interface Handle {
  id: string;
  name: string;
  price: number;
}

export interface ExtraOption {
  id: string;
  name: string;
  price: number;
  appliesTo: AppliesTo;
}

export interface Geometry {
  /** Staktos profilio plotis, mm. */
  frameProfileMm: number;
  /** Montavimo tarpas tarp staktos ir angos krašto, mm. */
  mountingGapMm: number;
}

export interface Catalog {
  vatRate: number;
  reverseSwingSurcharge: number;
  geometry: Geometry;
  models: DoorModel[];
  finishes: Finish[];
  leafPrices: LeafPrice[];
  frameIntervals: FrameInterval[];
  sizes: SizeOption[];
  heights: HeightOption[];
  handles: Handle[];
  options: ExtraOption[];
}

/** Vieno durų projekto parametrai. */
export interface DoorConfig {
  modelId: string;
  finishId: string;
  sizeCode: number;
  heightCode: number;
  wallThicknessMm: number;
  hingeSide: HingeSide;
  swing: Swing;
  handleId: string;
  optionIds: string[];
  openingWidthMm?: number | null;
  openingHeightMm?: number | null;
}

/** Sistemos naudotojų rolės (2 lentelė). */
export type Role = 'klientas' | 'vadybininkas' | 'administratorius';

export interface User {
  id: number;
  username: string;
  role: Role;
  createdAt?: string;
}

export interface Project {
  id?: number;
  name: string;
  clientName: string;
  /** Projekto savininkas (naudotojo id); null – senesni projektai be savininko. */
  ownerId?: number | null;
  /** Savininko prisijungimo vardas (tik skaitymui). */
  ownerName?: string | null;
  config: DoorConfig;
  netPrice?: number | null;
  grossPrice?: number | null;
  createdAt?: string;
  updatedAt?: string;
}

export type IssueLevel = 'klaida' | 'ispejimas';

export interface Issue {
  field: keyof DoorConfig | 'catalog';
  level: IssueLevel;
  message: string;
}

export interface PriceLine {
  label: string;
  appliesTo: AppliesTo | 'komplektas';
  amount: number;
}

export interface PriceBreakdown {
  lines: PriceLine[];
  net: number;
  vat: number;
  gross: number;
  /** true – kaina kataloge nenurodyta, ją pateikia vadybininkas individualiai. */
  individual: boolean;
}
