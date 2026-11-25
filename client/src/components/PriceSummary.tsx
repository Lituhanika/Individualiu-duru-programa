import type { PriceBreakdown } from '@duru/shared';
import { money } from '../format';

const PART = { varcia: 'Varčia', stakta: 'Stakta', komplektas: 'Komplektas' } as const;

/** Kainos sudėtis su PVM ir be PVM (FR8). */
export function PriceSummary({ price, blocked }: { price: PriceBreakdown; blocked: boolean }) {
  if (blocked) return <div className="msg error">Ištaisykite parametrų klaidas – tada bus apskaičiuota kaina.</div>;
  if (price.individual) return <div className="msg warn">Kaina pateikiama individualiai – kreipkitės į vadybininką.</div>;
  return (
    <table className="price">
      <thead>
        <tr><th>Pozicija</th><th>Dalis</th><th className="num">Eur be PVM</th></tr>
      </thead>
      <tbody>
        {price.lines.map((l) => (
          <tr key={l.label}><td>{l.label}</td><td>{PART[l.appliesTo]}</td><td className="num">{money(l.amount)}</td></tr>
        ))}
      </tbody>
      <tfoot>
        <tr><td colSpan={2}>Iš viso be PVM</td><td className="num">{money(price.net)}</td></tr>
        <tr><td colSpan={2}>PVM</td><td className="num">{money(price.vat)}</td></tr>
        <tr className="total"><td colSpan={2}>Iš viso su PVM</td><td className="num">{money(price.gross)}</td></tr>
      </tfoot>
    </table>
  );
}
