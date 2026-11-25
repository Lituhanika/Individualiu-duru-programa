import { lazy, Suspense, useEffect, useMemo, useState } from 'react';
import { calculatePrice, defaultConfig, hasErrors, validateConfig, type Catalog, type DoorConfig, type Project, type User } from '@duru/shared';
import { api, ApiError, hasToken, setToken } from './api';
import { CatalogEditor } from './components/CatalogEditor';
import { DoorDrawing } from './components/DoorDrawing';
import { DoorForm } from './components/DoorForm';
import { LoginForm } from './components/LoginForm';
import { PriceSummary } from './components/PriceSummary';
import { ProjectsPanel } from './components/ProjectsPanel';
import { UsersPanel } from './components/UsersPanel';
import { ROLE_LABEL } from './format';
import { exportDxf } from './dxf';
import { exportPdf } from './pdf';

// Three.js įkeliamas tik atidarius 3D peržiūrą, kad pradinis puslapis krautųsi greitai.
const Door3D = lazy(() => import('./components/Door3D'));

type Tab = 'projektavimas' | 'projektai' | 'katalogas' | 'naudotojai' | 'prisijungimas';

const TAB_LABEL: Record<Exclude<Tab, 'prisijungimas'>, string> = {
  projektavimas: 'Projektavimas',
  projektai: 'Projektai',
  katalogas: 'Katalogas',
  naudotojai: 'Naudotojai',
};

export function App() {
  const [catalog, setCatalog] = useState<Catalog | null>(null);
  const [loadError, setLoadError] = useState('');
  const [user, setUser] = useState<User | null>(null);
  const [tab, setTab] = useState<Tab>('projektavimas');
  const [config, setConfig] = useState<DoorConfig>(defaultConfig);
  const [projectId, setProjectId] = useState<number | undefined>();
  const [name, setName] = useState('');
  const [client, setClient] = useState('');
  const [status, setStatus] = useState<{ ok: boolean; text: string } | null>(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [view, setView] = useState<'2d' | '3d'>('2d');

  useEffect(() => {
    api.getCatalog().then(setCatalog).catch(() => setLoadError('Nepavyko prisijungti prie serverio. Ar paleistas „npm run dev“?'));
    if (hasToken()) api.me().then(setUser).catch(() => setToken(null));
  }, []);

  // Tikrinimas ir kaina perskaičiuojami po kiekvieno pakeitimo (NFR1).
  const issues = useMemo(() => (catalog ? validateConfig(catalog, config) : []), [catalog, config]);
  const blocked = hasErrors(issues);
  const price = useMemo(() => (catalog && !blocked ? calculatePrice(catalog, config) : null), [catalog, config, blocked]);
  const openingOk = !issues.some((i) => i.level === 'klaida' && (i.field === 'openingWidthMm' || i.field === 'openingHeightMm'));

  if (loadError) return <div className="msg error page">{loadError}</div>;
  if (!catalog) return <p className="page muted">Įkeliamas katalogas…</p>;

  const isAdmin = user?.role === 'administratorius';
  const isStaff = isAdmin || user?.role === 'vadybininkas';
  const tabs: (keyof typeof TAB_LABEL)[] = [
    'projektavimas',
    ...(user ? (['projektai'] as const) : []),
    ...(isAdmin ? (['katalogas', 'naudotojai'] as const) : []),
  ];

  const logout = async () => {
    await api.logout().catch(() => undefined);
    setToken(null);
    setUser(null);
    setProjectId(undefined);
    setStatus(null);
    setTab('projektavimas');
  };

  const save = async () => {
    if (!user) {
      setStatus({ ok: false, text: 'Norėdami išsaugoti projektą, prisijunkite arba užsiregistruokite.' });
      setTab('prisijungimas');
      return;
    }
    try {
      const p = await api.saveProject({ id: projectId, name, clientName: client, config });
      setProjectId(p.id);
      setStatus({ ok: true, text: `Projektas „${p.name}“ išsaugotas.` });
      setRefreshKey((k) => k + 1);
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        setToken(null);
        setUser(null);
        setTab('prisijungimas');
      }
      setStatus({ ok: false, text: e instanceof ApiError ? e.message : 'Nepavyko išsaugoti.' });
    }
  };

  const open = (p: Project) => {
    setConfig(p.config);
    setProjectId(p.id);
    setName(p.name);
    setClient(p.clientName);
    setStatus(null);
    setTab('projektavimas');
  };

  const reset = () => {
    setConfig(defaultConfig);
    setProjectId(undefined);
    setName('');
    setClient('');
    setStatus(null);
  };

  return (
    <div className="page">
      <header>
        <h1>Individualių durų projektavimas</h1>
        <nav>
          {tabs.map((t) => (
            <button key={t} type="button" className={tab === t ? 'tab active' : 'tab'} onClick={() => setTab(t)}>
              {TAB_LABEL[t]}
            </button>
          ))}
        </nav>
        <div className="user">
          {user ? (
            <>
              <span><strong>{user.username}</strong> <span className="muted">({ROLE_LABEL[user.role]})</span></span>
              <button type="button" onClick={() => void logout()}>Atsijungti</button>
            </>
          ) : (
            <button type="button" onClick={() => setTab('prisijungimas')}>Prisijungti</button>
          )}
          <span className="badge">alfa 0.2</span>
        </div>
      </header>

      {tab === 'projektavimas' && (
        <main className="layout">
          <section className="card">
            <h2>Parametrai</h2>
            <DoorForm catalog={catalog} config={config} issues={issues} onChange={setConfig} />
          </section>
          <section className="card drawing">
            <div className="card-head">
              <h2>{view === '2d' ? 'Brėžinys' : '3D peržiūra'}</h2>
              <div className="segmented" role="group" aria-label="Vaizdas">
                <button type="button" className={view === '2d' ? 'tab active' : 'tab'} onClick={() => setView('2d')}>2D brėžinys</button>
                <button type="button" className={view === '3d' ? 'tab active' : 'tab'} onClick={() => setView('3d')}>3D peržiūra</button>
              </div>
            </div>
            {view === '2d' ? (
              <DoorDrawing catalog={catalog} config={config} openingOk={openingOk} />
            ) : (
              <Suspense fallback={<p className="muted">Įkeliama 3D peržiūra…</p>}>
                <Door3D catalog={catalog} config={config} />
              </Suspense>
            )}
          </section>
          <section className="card">
            <h2>Kaina</h2>
            {price ? <PriceSummary price={price} blocked={false} /> : <PriceSummary price={{ lines: [], net: 0, vat: 0, gross: 0, individual: false }} blocked />}
            <h2>Projektas</h2>
            <label>Pavadinimas<input value={name} onChange={(e) => setName(e.target.value)} placeholder="pvz., Butas, miegamasis" /></label>
            <label>Klientas<input value={client} onChange={(e) => setClient(e.target.value)} /></label>
            <div className="buttons">
              <button type="button" className="primary" disabled={blocked} onClick={() => void save()}>
                {projectId ? 'Išsaugoti pakeitimus' : 'Išsaugoti'}
              </button>
              <button type="button" disabled={blocked || !price}
                onClick={() => price && exportPdf({ catalog, config, price, projectName: name, clientName: client })}>
                Eksportuoti PDF
              </button>
              <button type="button" disabled={blocked} title="Brėžinys CAD programoms (AutoCAD, LibreCAD ir kt.)"
                onClick={() => exportDxf(catalog, config, name)}>
                Eksportuoti DXF
              </button>
              <button type="button" onClick={reset}>Naujas projektas</button>
            </div>
            {!user && <div className="muted">Projektuoti ir eksportuoti PDF ar DXF galima neprisijungus; išsaugoti – prisijungus.</div>}
            {status && <div className={status.ok ? 'msg info' : 'msg error'}>{status.text}</div>}
          </section>
        </main>
      )}

      {tab === 'prisijungimas' && (
        <LoginForm
          onLoggedIn={(u) => {
            setUser(u);
            setStatus(null);
            setTab('projektavimas');
          }}
          onCancel={() => setTab('projektavimas')}
        />
      )}
      {tab === 'projektai' && user && <ProjectsPanel catalog={catalog} onOpen={open} refreshKey={refreshKey} showOwner={isStaff} />}
      {tab === 'katalogas' && isAdmin && <CatalogEditor catalog={catalog} onSaved={setCatalog} />}
      {tab === 'naudotojai' && isAdmin && user && <UsersPanel me={user} />}
    </div>
  );
}
