const eur = new Intl.NumberFormat('lt-LT', { style: 'currency', currency: 'EUR' });

export const money = (n: number): string => eur.format(n);

export const HINGE_LABEL = { kairines: 'Kairinės', desinines: 'Dešininės' } as const;
export const SWING_LABEL = { standartinis: 'Standartinis', atvirkstinis: 'Atvirkštinis' } as const;
export const ROLE_LABEL = { klientas: 'Klientas', vadybininkas: 'Vadybininkas', administratorius: 'Administratorius' } as const;
export const CONSTRUCTION_LABEL = { aklina: 'Aklina', remine: 'Rėminė (filingai)', istiklinta: 'Įstiklinta' } as const;
export const APPLIES_LABEL = { varcia: 'Varčia', stakta: 'Stakta' } as const;

const LT: Record<string, string> = { ą: 'a', č: 'c', ę: 'e', ė: 'e', į: 'i', š: 's', ų: 'u', ū: 'u', ž: 'z' };

/** Katalogo įrašo kodas iš pavadinimo, pvz., „Ąžuolas tamsus“ → „azuolas-tamsus“. */
export function slugify(name: string, taken: string[]): string {
  const base = name.toLowerCase().replace(/[ąčęėįšųūž]/g, (ch) => LT[ch] ?? ch)
    .replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '') || 'irasas';
  let id = base;
  for (let n = 2; taken.includes(id); n++) id = `${base}-${n}`;
  return id;
}
