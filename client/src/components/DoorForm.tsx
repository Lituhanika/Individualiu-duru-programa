import { useState } from 'react';
import { findFrameInterval, suggestParameters, type Catalog, type DoorConfig, type Issue } from '@duru/shared';
import { HINGE_LABEL, SWING_LABEL, money } from '../format';

interface Props {
  catalog: Catalog;
  config: DoorConfig;
  issues: Issue[];
  onChange: (c: DoorConfig) => void;
}

/** Rodoma, kai pasirinkta reikšmė pašalinta iš katalogo, kad naudotojas galėtų pasirinkti kitą. */
const Missing = ({ value, present }: { value: string | number; present: boolean }) =>
  present ? null : <option value={value} disabled>— pasirinkite —</option>;

const numOrNull = (v: string): number | null => (v.trim() === '' ? null : Number(v));

/** Durų parametrų forma (FR2, FR4, FR5) su parametrų parinkimu pagal angą. */
export function DoorForm({ catalog, config, issues, onChange }: Props) {
  const [hint, setHint] = useState<string[]>([]);
  const set = <K extends keyof DoorConfig>(k: K, v: DoorConfig[K]) => onChange({ ...config, [k]: v });
  const fieldIssues = (f: Issue['field']) => issues.filter((i) => i.field === f);
  const interval = findFrameInterval(catalog, config.wallThicknessMm);

  const suggest = () => {
    if (config.openingWidthMm == null || config.openingHeightMm == null) {
      setHint(['Įveskite angos plotį ir aukštį.']);
      return;
    }
    const s = suggestParameters(catalog, config.openingWidthMm, config.openingHeightMm, config.wallThicknessMm);
    onChange({ ...config, sizeCode: s.sizeCode ?? config.sizeCode, heightCode: s.heightCode ?? config.heightCode });
    setHint(s.messages.length ? s.messages : [`Parinkta: dydis „${s.sizeCode}“, aukštis „${s.heightCode}“, staktos intervalas ${s.intervalId}.`]);
  };

  const Msgs = ({ f }: { f: Issue['field'] }) => (
    <>
      {fieldIssues(f).map((i) => (
        <div key={i.message} className={i.level === 'klaida' ? 'msg error' : 'msg warn'}>{i.message}</div>
      ))}
    </>
  );

  return (
    <div className="form">
      <fieldset>
        <legend>1. Anga ir siena</legend>
        <div className="row">
          <label>Angos plotis, mm
            <input type="number" value={config.openingWidthMm ?? ''} onChange={(e) => set('openingWidthMm', numOrNull(e.target.value))} placeholder="pvz., 900" />
          </label>
          <label>Angos aukštis, mm
            <input type="number" value={config.openingHeightMm ?? ''} onChange={(e) => set('openingHeightMm', numOrNull(e.target.value))} placeholder="pvz., 2100" />
          </label>
        </div>
        <label>Sienos storis, mm
          <input type="number" value={Number.isFinite(config.wallThicknessMm) ? config.wallThicknessMm : ''}
            onChange={(e) => set('wallThicknessMm', Number(e.target.value))} />
        </label>
        <div className="muted">Staktos intervalas: {interval ? interval.label : '—'}</div>
        <Msgs f="wallThicknessMm" />
        <button type="button" onClick={suggest}>Parinkti dydį pagal angą</button>
        {hint.map((h) => <div key={h} className="msg info">{h}</div>)}
        <Msgs f="openingWidthMm" />
        <Msgs f="openingHeightMm" />
      </fieldset>

      <fieldset>
        <legend>2. Dydis</legend>
        <div className="row">
          <label>Dydis (varčios plotis)
            <select value={config.sizeCode} onChange={(e) => set('sizeCode', Number(e.target.value))}>
              <Missing value={config.sizeCode} present={catalog.sizes.some((s) => s.code === config.sizeCode)} />
              {catalog.sizes.map((s) => (
                <option key={s.code} value={s.code}>„{s.code}“ – {s.leafWidthMm} mm{s.surcharge ? ` (+${money(s.surcharge)})` : ''}</option>
              ))}
            </select>
          </label>
          <label>Aukštis
            <select value={config.heightCode} onChange={(e) => set('heightCode', Number(e.target.value))}>
              <Missing value={config.heightCode} present={catalog.heights.some((h) => h.code === config.heightCode)} />
              {catalog.heights.map((h) => (
                <option key={h.code} value={h.code}>„{h.code}“ – {h.leafHeightMm} mm{h.surcharge ? ` (+${money(h.surcharge)})` : ''}</option>
              ))}
            </select>
          </label>
        </div>
        <Msgs f="sizeCode" />
        <Msgs f="heightCode" />
      </fieldset>

      <fieldset>
        <legend>3. Modelis ir apdaila</legend>
        <div className="row">
          <label>Modelis
            <select value={config.modelId} onChange={(e) => set('modelId', e.target.value)}>
              <Missing value={config.modelId} present={catalog.models.some((m) => m.id === config.modelId)} />
              {catalog.models.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
            </select>
          </label>
          <label>Apdaila
            <select value={config.finishId} onChange={(e) => set('finishId', e.target.value)}>
              <Missing value={config.finishId} present={catalog.finishes.some((f) => f.id === config.finishId)} />
              {catalog.finishes.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
            </select>
          </label>
        </div>
        <Msgs f="modelId" />
        <Msgs f="finishId" />
        <div className="row">
          <label>Vyrių pusė
            <select value={config.hingeSide} onChange={(e) => set('hingeSide', e.target.value as DoorConfig['hingeSide'])}>
              {Object.entries(HINGE_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </label>
          <label>Varstymas
            <select value={config.swing} onChange={(e) => set('swing', e.target.value as DoorConfig['swing'])}>
              {Object.entries(SWING_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </label>
        </div>
      </fieldset>

      <fieldset>
        <legend>4. Furnitūra ir parinktys</legend>
        <label>Rankena
          <select value={config.handleId} onChange={(e) => set('handleId', e.target.value)}>
            <Missing value={config.handleId} present={catalog.handles.some((h) => h.id === config.handleId)} />
            {catalog.handles.map((h) => <option key={h.id} value={h.id}>{h.name}{h.price ? ` (+${money(h.price)})` : ''}</option>)}
          </select>
        </label>
        <Msgs f="handleId" />
        {catalog.options.map((o) => (
          <label key={o.id} className="check">
            <input
              type="checkbox"
              checked={config.optionIds.includes(o.id)}
              onChange={(e) =>
                set('optionIds', e.target.checked ? [...config.optionIds, o.id] : config.optionIds.filter((x) => x !== o.id))
              }
            />
            {o.name} (+{money(o.price)})
          </label>
        ))}
        <Msgs f="optionIds" />
        {config.optionIds.some((id) => !catalog.options.some((o) => o.id === id)) && (
          <button type="button" onClick={() => set('optionIds', config.optionIds.filter((id) => catalog.options.some((o) => o.id === id)))}>
            Pašalinti nebegaliojančias parinktis
          </button>
        )}
      </fieldset>
    </div>
  );
}
