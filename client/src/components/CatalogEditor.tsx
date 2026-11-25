import { useState } from 'react';
import { validateCatalog, type AppliesTo, type Catalog, type Construction } from '@duru/shared';
import { api, ApiError } from '../api';
import { APPLIES_LABEL, CONSTRUCTION_LABEL, slugify } from '../format';

interface Props {
  catalog: Catalog;
  onSaved: (c: Catalog) => void;
}

const NumInput = ({ value, onChange, step = 1 }: { value: number | undefined; onChange: (v: number) => void; step?: number }) => (
  <input type="number" step={step} className="num" value={value ?? ''} onChange={(e) => onChange(e.target.value === '' ? NaN : Number(e.target.value))} />
);

const TextInput = ({ value, onChange }: { value: string; onChange: (v: string) => void }) => (
  <input value={value} onChange={(e) => onChange(e.target.value)} />
);

const Del = ({ onClick, title }: { onClick: () => void; title: string }) => (
  <button type="button" className="danger small" title={title} aria-label={title} onClick={onClick}>Šalinti</button>
);

/** Naujo įrašo pridėjimas pagal pavadinimą. */
function AddByName({ placeholder, onAdd }: { placeholder: string; onAdd: (name: string) => void }) {
  const [name, setName] = useState('');
  const add = () => {
    if (!name.trim()) return;
    onAdd(name.trim());
    setName('');
  };
  return (
    <div className="add-row">
      <input value={name} placeholder={placeholder} onChange={(e) => setName(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && add()} />
      <button type="button" onClick={add} disabled={!name.trim()}>Pridėti</button>
    </div>
  );
}

const intervalLabel = (id: string, min: number, max: number) => `${id} (${min}–${max} mm)`;

/** Modelių, apdailų, furnitūros, kainų ir priemokų katalogo tvarkymas (FR11, administratorius). */
export function CatalogEditor({ catalog, onSaved }: Props) {
  const [draft, setDraft] = useState<Catalog>(() => structuredClone(catalog));
  const [messages, setMessages] = useState<{ ok: boolean; text: string }[]>([]);
  const [dirty, setDirty] = useState(false);
  const update = (fn: (c: Catalog) => void) => {
    setDirty(true);
    setDraft((d) => {
      const n = structuredClone(d);
      fn(n);
      return n;
    });
  };

  const leafPrice = (m: string, f: string) => draft.leafPrices.find((p) => p.modelId === m && p.finishId === f)?.price;
  const setLeafPrice = (m: string, f: string, v: number) =>
    update((c) => {
      c.leafPrices = c.leafPrices.filter((p) => !(p.modelId === m && p.finishId === f));
      if (Number.isFinite(v)) c.leafPrices.push({ modelId: m, finishId: f, price: v });
    });

  const setFrameInterval = (k: number, patch: { minWallMm?: number; maxWallMm?: number; price?: number }) =>
    update((c) => {
      const i = c.frameIntervals[k]!;
      Object.assign(i, patch);
      i.label = intervalLabel(i.id, i.minWallMm, i.maxWallMm);
    });

  const save = async () => {
    const local = validateCatalog(draft);
    if (local.length) {
      setMessages(local.map((text) => ({ ok: false, text })));
      return;
    }
    try {
      const saved = await api.saveCatalog(draft);
      onSaved(saved);
      setDraft(structuredClone(saved));
      setDirty(false);
      setMessages([{ ok: true, text: 'Katalogas išsaugotas.' }]);
    } catch (e) {
      setMessages((e instanceof ApiError ? e.messages : ['Nepavyko išsaugoti.']).map((text) => ({ ok: false, text })));
    }
  };

  const discard = () => {
    setDraft(structuredClone(catalog));
    setDirty(false);
    setMessages([]);
  };

  const ids = (list: { id: string }[]) => list.map((x) => x.id);

  return (
    <section className="card catalog">
      <h2>Katalogas (administratorius)</h2>
      <p className="muted">
        Visos kainos – Eur be PVM. Tuščias varčios kainos laukelis reiškia individualią kainą.
        Pašalinus įrašą, jį naudojantys išsaugoti projektai bus pažymėti kaip turintys klaidų.
      </p>

      <div className="grid2">
        <div>
          <h3>Durų modeliai</h3>
          <table className="list">
            <thead><tr><th>Pavadinimas</th><th>Konstrukcija</th><th /></tr></thead>
            <tbody>
              {draft.models.map((m, k) => (
                <tr key={m.id}>
                  <td><TextInput value={m.name} onChange={(v) => update((c) => { c.models[k]!.name = v; })} /></td>
                  <td>
                    <select value={m.construction} onChange={(e) => update((c) => { c.models[k]!.construction = e.target.value as Construction; })}>
                      {Object.entries(CONSTRUCTION_LABEL).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                    </select>
                  </td>
                  <td><Del title={`Šalinti modelį ${m.name}`} onClick={() => update((c) => {
                    c.models.splice(k, 1);
                    c.leafPrices = c.leafPrices.filter((p) => p.modelId !== m.id);
                  })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <AddByName placeholder="Naujo modelio pavadinimas" onAdd={(name) => update((c) => {
            c.models.push({ id: slugify(name, ids(c.models)), name, construction: 'aklina' });
          })} />
        </div>

        <div>
          <h3>Apdailos</h3>
          <table className="list">
            <thead><tr><th>Pavadinimas</th><th>Spalva</th><th /></tr></thead>
            <tbody>
              {draft.finishes.map((f, k) => (
                <tr key={f.id}>
                  <td><TextInput value={f.name} onChange={(v) => update((c) => { c.finishes[k]!.name = v; })} /></td>
                  <td><input type="color" value={f.color} onChange={(e) => update((c) => { c.finishes[k]!.color = e.target.value; })} /></td>
                  <td><Del title={`Šalinti apdailą ${f.name}`} onClick={() => update((c) => {
                    c.finishes.splice(k, 1);
                    c.leafPrices = c.leafPrices.filter((p) => p.finishId !== f.id);
                  })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <AddByName placeholder="Naujos apdailos pavadinimas" onAdd={(name) => update((c) => {
            c.finishes.push({ id: slugify(name, ids(c.finishes)), name, color: '#cccccc' });
          })} />
        </div>
      </div>

      <h3>Varčių kainos pagal modelį ir apdailą</h3>
      <div className="scroll-x">
        <table className="list">
          <thead>
            <tr><th>Modelis</th>{draft.finishes.map((f) => <th key={f.id}>{f.name}</th>)}</tr>
          </thead>
          <tbody>
            {draft.models.map((m) => (
              <tr key={m.id}>
                <td>{m.name}</td>
                {draft.finishes.map((f) => (
                  <td key={f.id}><NumInput value={leafPrice(m.id, f.id)} onChange={(v) => setLeafPrice(m.id, f.id, v)} /></td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="grid2">
        <div>
          <h3>Staktos reguliavimo intervalai</h3>
          <table className="list">
            <thead><tr><th>Intervalas</th><th>Nuo, mm</th><th>Iki, mm</th><th>Kaina</th><th /></tr></thead>
            <tbody>
              {draft.frameIntervals.map((i, k) => (
                <tr key={i.id}>
                  <td>{i.id}</td>
                  <td><NumInput value={i.minWallMm} onChange={(v) => setFrameInterval(k, { minWallMm: v })} /></td>
                  <td><NumInput value={i.maxWallMm} onChange={(v) => setFrameInterval(k, { maxWallMm: v })} /></td>
                  <td><NumInput value={i.price} onChange={(v) => setFrameInterval(k, { price: v })} /></td>
                  <td><Del title={`Šalinti intervalą ${i.id}`} onClick={() => update((c) => { c.frameIntervals.splice(k, 1); })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <button type="button" onClick={() => update((c) => {
            const last = [...c.frameIntervals].sort((a, b) => a.maxWallMm - b.maxWallMm).at(-1);
            const id = [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'].find((l) => !c.frameIntervals.some((x) => x.id === l))
              ?? slugify('I', ids(c.frameIntervals));
            const min = last?.maxWallMm ?? 75;
            c.frameIntervals.push({ id, label: intervalLabel(id, min, min + 40), minWallMm: min, maxWallMm: min + 40, price: last?.price ?? 0 });
          })}>Pridėti intervalą</button>

          <h3>Dydžiai (varčios plotis)</h3>
          <table className="list">
            <thead><tr><th>Kodas</th><th>Plotis, mm</th><th>Priemoka</th><th /></tr></thead>
            <tbody>
              {draft.sizes.map((s, k) => (
                <tr key={`s${k}`}>
                  <td><NumInput value={s.code} onChange={(v) => update((c) => { c.sizes[k]!.code = v; })} /></td>
                  <td><NumInput value={s.leafWidthMm} onChange={(v) => update((c) => { c.sizes[k]!.leafWidthMm = v; })} /></td>
                  <td><NumInput value={s.surcharge} onChange={(v) => update((c) => { c.sizes[k]!.surcharge = v; })} /></td>
                  <td><Del title={`Šalinti dydį ${s.code}`} onClick={() => update((c) => { c.sizes.splice(k, 1); })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <button type="button" onClick={() => update((c) => {
            const code = Math.max(0, ...c.sizes.map((s) => s.code)) + 10;
            c.sizes.push({ code, leafWidthMm: code * 10, surcharge: 0 });
          })}>Pridėti dydį</button>

          <h3>Aukščiai</h3>
          <table className="list">
            <thead><tr><th>Kodas</th><th>Aukštis, mm</th><th>Priemoka</th><th /></tr></thead>
            <tbody>
              {draft.heights.map((h, k) => (
                <tr key={`h${k}`}>
                  <td><NumInput value={h.code} onChange={(v) => update((c) => { c.heights[k]!.code = v; })} /></td>
                  <td><NumInput value={h.leafHeightMm} onChange={(v) => update((c) => { c.heights[k]!.leafHeightMm = v; })} /></td>
                  <td><NumInput value={h.surcharge} onChange={(v) => update((c) => { c.heights[k]!.surcharge = v; })} /></td>
                  <td><Del title={`Šalinti aukštį ${h.code}`} onClick={() => update((c) => { c.heights.splice(k, 1); })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <button type="button" onClick={() => update((c) => {
            const code = Math.max(0, ...c.heights.map((h) => h.code)) + 10;
            c.heights.push({ code, leafHeightMm: code * 10, surcharge: 0 });
          })}>Pridėti aukštį</button>
        </div>

        <div>
          <h3>Rankenos</h3>
          <table className="list">
            <thead><tr><th>Pavadinimas</th><th>Kaina</th><th /></tr></thead>
            <tbody>
              {draft.handles.map((h, k) => (
                <tr key={h.id}>
                  <td><TextInput value={h.name} onChange={(v) => update((c) => { c.handles[k]!.name = v; })} /></td>
                  <td><NumInput value={h.price} onChange={(v) => update((c) => { c.handles[k]!.price = v; })} /></td>
                  <td><Del title={`Šalinti rankeną ${h.name}`} onClick={() => update((c) => { c.handles.splice(k, 1); })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <AddByName placeholder="Naujos rankenos pavadinimas" onAdd={(name) => update((c) => {
            c.handles.push({ id: slugify(name, ids(c.handles)), name, price: 0 });
          })} />

          <h3>Papildomos parinktys</h3>
          <table className="list">
            <thead><tr><th>Pavadinimas</th><th>Dalis</th><th>Kaina</th><th /></tr></thead>
            <tbody>
              {draft.options.map((o, k) => (
                <tr key={o.id}>
                  <td><TextInput value={o.name} onChange={(v) => update((c) => { c.options[k]!.name = v; })} /></td>
                  <td>
                    <select value={o.appliesTo} onChange={(e) => update((c) => { c.options[k]!.appliesTo = e.target.value as AppliesTo; })}>
                      {Object.entries(APPLIES_LABEL).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                    </select>
                  </td>
                  <td><NumInput value={o.price} onChange={(v) => update((c) => { c.options[k]!.price = v; })} /></td>
                  <td><Del title={`Šalinti parinktį ${o.name}`} onClick={() => update((c) => { c.options.splice(k, 1); })} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <AddByName placeholder="Naujos parinkties pavadinimas" onAdd={(name) => update((c) => {
            c.options.push({ id: slugify(name, ids(c.options)), name, price: 0, appliesTo: 'varcia' });
          })} />

          <h3>Bendrieji nustatymai</h3>
          <table className="list">
            <tbody>
              <tr>
                <td>Priemoka už atvirkštinį varstymą</td>
                <td><NumInput value={draft.reverseSwingSurcharge} onChange={(v) => update((c) => { c.reverseSwingSurcharge = v; })} /></td>
              </tr>
              <tr>
                <td>PVM tarifas (0–1)</td>
                <td><NumInput step={0.01} value={draft.vatRate} onChange={(v) => update((c) => { c.vatRate = v; })} /></td>
              </tr>
              <tr>
                <td>Staktos profilio plotis, mm</td>
                <td><NumInput value={draft.geometry.frameProfileMm} onChange={(v) => update((c) => { c.geometry.frameProfileMm = v; })} /></td>
              </tr>
              <tr>
                <td>Montavimo tarpas, mm</td>
                <td><NumInput value={draft.geometry.mountingGapMm} onChange={(v) => update((c) => { c.geometry.mountingGapMm = v; })} /></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div className="buttons sticky-save">
        <button type="button" className="primary" onClick={() => void save()}>Išsaugoti katalogą</button>
        <button type="button" disabled={!dirty} onClick={discard}>Atšaukti pakeitimus</button>
        {dirty && <span className="muted">Yra neišsaugotų pakeitimų.</span>}
      </div>
      {messages.map((m) => <div key={m.text} className={m.ok ? 'msg info' : 'msg error'}>{m.text}</div>)}
    </section>
  );
}
