import { useEffect, useState } from 'react';
import type { Catalog, Project } from '@duru/shared';
import { api, ApiError } from '../api';
import { money } from '../format';

interface Props {
  catalog: Catalog;
  onOpen: (p: Project) => void;
  refreshKey: number;
  /** Vadybininkui ir administratoriui rodomas projekto savininkas. */
  showOwner: boolean;
}

/** Išsaugotų projektų sąrašas (FR9). */
export function ProjectsPanel({ catalog, onOpen, refreshKey, showOwner }: Props) {
  const [projects, setProjects] = useState<Project[]>([]);
  const [error, setError] = useState('');

  const load = () =>
    api.listProjects().then(setProjects).catch((e: unknown) => setError(e instanceof ApiError ? e.message : 'Nepavyko įkelti projektų.'));

  useEffect(() => {
    void load();
  }, [refreshKey]);

  const remove = async (p: Project) => {
    if (p.id == null || !confirm(`Ištrinti projektą „${p.name}“?`)) return;
    try {
      await api.deleteProject(p.id);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Nepavyko ištrinti projekto.');
    }
    await load();
  };

  return (
    <section className="card">
      <h2>{showOwner ? 'Visi projektai' : 'Mano projektai'}</h2>
      {error && <div className="msg error">{error}</div>}
      {projects.length === 0 ? (
        <p className="muted">Projektų dar nėra. Suprojektuokite duris ir paspauskite „Išsaugoti“.</p>
      ) : (
        <table className="list">
          <thead>
            <tr><th>Pavadinimas</th><th>Klientas</th>{showOwner && <th>Sukūrė</th>}<th>Durys</th><th className="num">Kaina su PVM</th><th>Atnaujinta</th><th /></tr>
          </thead>
          <tbody>
            {projects.map((p) => (
              <tr key={p.id}>
                <td>{p.name}</td>
                <td>{p.clientName}</td>
                {showOwner && <td>{p.ownerName ?? '—'}</td>}
                <td>
                  {catalog.models.find((m) => m.id === p.config.modelId)?.name ?? p.config.modelId},{' '}
                  {catalog.finishes.find((f) => f.id === p.config.finishId)?.name ?? p.config.finishId},{' '}
                  „{p.config.sizeCode}“ × „{p.config.heightCode}“
                </td>
                <td className="num">{p.grossPrice == null ? 'individuali' : money(p.grossPrice)}</td>
                <td>{p.updatedAt ? new Date(p.updatedAt).toLocaleString('lt-LT') : ''}</td>
                <td className="actions">
                  <button type="button" onClick={() => onOpen(p)}>Atidaryti</button>
                  <button type="button" className="danger" onClick={() => void remove(p)}>Ištrinti</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}
