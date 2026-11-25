import { createRequire } from 'node:module';
import type { DatabaseSync as DatabaseSyncType } from 'node:sqlite';
import { defaultCatalog, type Catalog, type Construction, type DoorConfig, type Project, type Role, type User } from '@duru/shared';
import { hashPassword } from './auth';

// node:sqlite įkeliamas per require, nes Vite/Vitest 5 nepažįsta šio naujo įtaisyto modulio
// ir nukerpa „node:“ priešdėlį (klaida „Failed to load url sqlite“).
const { DatabaseSync } = createRequire(import.meta.url)('node:sqlite') as typeof import('node:sqlite');

/** Sesijos galiojimo trukmė. */
const SESSION_TTL_MS = 7 * 24 * 60 * 60 * 1000;

export const SCHEMA = `
CREATE TABLE IF NOT EXISTS settings (
  key   TEXT PRIMARY KEY,
  value TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS door_models (
  id           TEXT PRIMARY KEY,
  name         TEXT NOT NULL,
  construction TEXT NOT NULL CHECK (construction IN ('aklina', 'remine', 'istiklinta'))
);
CREATE TABLE IF NOT EXISTS finishes (
  id    TEXT PRIMARY KEY,
  name  TEXT NOT NULL,
  color TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS leaf_prices (
  model_id  TEXT NOT NULL REFERENCES door_models(id) ON DELETE CASCADE,
  finish_id TEXT NOT NULL REFERENCES finishes(id) ON DELETE CASCADE,
  price     REAL NOT NULL CHECK (price >= 0),
  PRIMARY KEY (model_id, finish_id)
);
CREATE TABLE IF NOT EXISTS frame_intervals (
  id          TEXT PRIMARY KEY,
  label       TEXT NOT NULL,
  min_wall_mm INTEGER NOT NULL,
  max_wall_mm INTEGER NOT NULL,
  price       REAL NOT NULL CHECK (price >= 0),
  CHECK (min_wall_mm < max_wall_mm)
);
CREATE TABLE IF NOT EXISTS sizes (
  code          INTEGER PRIMARY KEY,
  leaf_width_mm INTEGER NOT NULL,
  surcharge     REAL NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS heights (
  code           INTEGER PRIMARY KEY,
  leaf_height_mm INTEGER NOT NULL,
  surcharge      REAL NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS handles (
  id    TEXT PRIMARY KEY,
  name  TEXT NOT NULL,
  price REAL NOT NULL CHECK (price >= 0)
);
CREATE TABLE IF NOT EXISTS extra_options (
  id         TEXT PRIMARY KEY,
  name       TEXT NOT NULL,
  price      REAL NOT NULL CHECK (price >= 0),
  applies_to TEXT NOT NULL CHECK (applies_to IN ('varcia', 'stakta'))
);
CREATE TABLE IF NOT EXISTS projects (
  id                INTEGER PRIMARY KEY AUTOINCREMENT,
  name              TEXT NOT NULL,
  client_name       TEXT NOT NULL DEFAULT '',
  model_id          TEXT NOT NULL,
  finish_id         TEXT NOT NULL,
  size_code         INTEGER NOT NULL,
  height_code       INTEGER NOT NULL,
  wall_thickness_mm INTEGER NOT NULL,
  hinge_side        TEXT NOT NULL CHECK (hinge_side IN ('kairines', 'desinines')),
  swing             TEXT NOT NULL CHECK (swing IN ('standartinis', 'atvirkstinis')),
  handle_id         TEXT NOT NULL,
  opening_width_mm  INTEGER,
  opening_height_mm INTEGER,
  net_price         REAL,
  gross_price       REAL,
  created_at        TEXT NOT NULL,
  updated_at        TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS project_options (
  project_id INTEGER NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  option_id  TEXT NOT NULL,
  PRIMARY KEY (project_id, option_id)
);
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  username      TEXT NOT NULL UNIQUE COLLATE NOCASE,
  password_hash TEXT NOT NULL,
  role          TEXT NOT NULL CHECK (role IN ('klientas', 'vadybininkas', 'administratorius')),
  created_at    TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS sessions (
  token      TEXT PRIMARY KEY,
  user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  expires_at TEXT NOT NULL
);
`;

type Row = Record<string, string | number | null>;

export interface RepositoryOptions {
  /** Pradinio administratoriaus slaptažodis, jei naudotojų lentelė tuščia. */
  adminPassword?: string;
}

export class Repository {
  readonly db: DatabaseSyncType;

  constructor(file: string, opts: RepositoryOptions = {}) {
    this.db = new DatabaseSync(file);
    this.db.exec('PRAGMA foreign_keys = ON;');
    this.db.exec(SCHEMA);
    this.migrate();
    const count = this.db.prepare('SELECT COUNT(*) AS n FROM door_models').get() as { n: number };
    if (count.n === 0) this.saveCatalog(defaultCatalog);
    const users = this.db.prepare('SELECT COUNT(*) AS n FROM users').get() as { n: number };
    if (users.n === 0) this.createUser('admin', opts.adminPassword ?? 'admin12345', 'administratorius');
  }

  /** Papildo ankstesnės alfa versijos duomenų bazę naujais stulpeliais. */
  private migrate(): void {
    const cols = (this.db.prepare('PRAGMA table_info(projects)').all() as Row[]).map((r) => String(r.name));
    if (!cols.includes('owner_id')) {
      this.db.exec('ALTER TABLE projects ADD COLUMN owner_id INTEGER REFERENCES users(id) ON DELETE SET NULL');
    }
  }

  private tx<T>(fn: () => T): T {
    this.db.exec('BEGIN');
    try {
      const r = fn();
      this.db.exec('COMMIT');
      return r;
    } catch (e) {
      this.db.exec('ROLLBACK');
      throw e;
    }
  }

  getCatalog(): Catalog {
    const all = (sql: string) => this.db.prepare(sql).all() as Row[];
    const setting = (key: string) =>
      Number((this.db.prepare('SELECT value FROM settings WHERE key = ?').get(key) as Row | undefined)?.value);
    return {
      vatRate: setting('vat_rate'),
      reverseSwingSurcharge: setting('reverse_swing_surcharge'),
      geometry: { frameProfileMm: setting('frame_profile_mm'), mountingGapMm: setting('mounting_gap_mm') },
      models: all('SELECT * FROM door_models ORDER BY rowid').map((r) => ({
        id: String(r.id), name: String(r.name), construction: r.construction as Construction,
      })),
      finishes: all('SELECT * FROM finishes ORDER BY rowid').map((r) => ({
        id: String(r.id), name: String(r.name), color: String(r.color),
      })),
      leafPrices: all('SELECT * FROM leaf_prices ORDER BY rowid').map((r) => ({
        modelId: String(r.model_id), finishId: String(r.finish_id), price: Number(r.price),
      })),
      frameIntervals: all('SELECT * FROM frame_intervals ORDER BY min_wall_mm').map((r) => ({
        id: String(r.id), label: String(r.label), minWallMm: Number(r.min_wall_mm), maxWallMm: Number(r.max_wall_mm), price: Number(r.price),
      })),
      sizes: all('SELECT * FROM sizes ORDER BY code').map((r) => ({
        code: Number(r.code), leafWidthMm: Number(r.leaf_width_mm), surcharge: Number(r.surcharge),
      })),
      heights: all('SELECT * FROM heights ORDER BY code').map((r) => ({
        code: Number(r.code), leafHeightMm: Number(r.leaf_height_mm), surcharge: Number(r.surcharge),
      })),
      handles: all('SELECT * FROM handles ORDER BY rowid').map((r) => ({
        id: String(r.id), name: String(r.name), price: Number(r.price),
      })),
      options: all('SELECT * FROM extra_options ORDER BY rowid').map((r) => ({
        id: String(r.id), name: String(r.name), price: Number(r.price), appliesTo: r.applies_to as 'varcia' | 'stakta',
      })),
    };
  }

  /** Pakeičia visą katalogą vienoje transakcijoje. */
  saveCatalog(c: Catalog): void {
    this.tx(() => {
      for (const t of ['leaf_prices', 'door_models', 'finishes', 'frame_intervals', 'sizes', 'heights', 'handles', 'extra_options', 'settings']) {
        this.db.exec(`DELETE FROM ${t}`);
      }
      const setS = this.db.prepare('INSERT INTO settings (key, value) VALUES (?, ?)');
      setS.run('vat_rate', String(c.vatRate));
      setS.run('reverse_swing_surcharge', String(c.reverseSwingSurcharge));
      setS.run('frame_profile_mm', String(c.geometry.frameProfileMm));
      setS.run('mounting_gap_mm', String(c.geometry.mountingGapMm));
      const m = this.db.prepare('INSERT INTO door_models (id, name, construction) VALUES (?, ?, ?)');
      c.models.forEach((x) => m.run(x.id, x.name, x.construction));
      const f = this.db.prepare('INSERT INTO finishes (id, name, color) VALUES (?, ?, ?)');
      c.finishes.forEach((x) => f.run(x.id, x.name, x.color));
      const lp = this.db.prepare('INSERT INTO leaf_prices (model_id, finish_id, price) VALUES (?, ?, ?)');
      c.leafPrices.forEach((x) => lp.run(x.modelId, x.finishId, x.price));
      const fi = this.db.prepare('INSERT INTO frame_intervals (id, label, min_wall_mm, max_wall_mm, price) VALUES (?, ?, ?, ?, ?)');
      c.frameIntervals.forEach((x) => fi.run(x.id, x.label, x.minWallMm, x.maxWallMm, x.price));
      const s = this.db.prepare('INSERT INTO sizes (code, leaf_width_mm, surcharge) VALUES (?, ?, ?)');
      c.sizes.forEach((x) => s.run(x.code, x.leafWidthMm, x.surcharge));
      const h = this.db.prepare('INSERT INTO heights (code, leaf_height_mm, surcharge) VALUES (?, ?, ?)');
      c.heights.forEach((x) => h.run(x.code, x.leafHeightMm, x.surcharge));
      const hd = this.db.prepare('INSERT INTO handles (id, name, price) VALUES (?, ?, ?)');
      c.handles.forEach((x) => hd.run(x.id, x.name, x.price));
      const o = this.db.prepare('INSERT INTO extra_options (id, name, price, applies_to) VALUES (?, ?, ?, ?)');
      c.options.forEach((x) => o.run(x.id, x.name, x.price, x.appliesTo));
    });
  }

  private toProject(r: Row): Project {
    const optionIds = (this.db.prepare('SELECT option_id FROM project_options WHERE project_id = ? ORDER BY option_id').all(Number(r.id)) as Row[])
      .map((o) => String(o.option_id));
    const config: DoorConfig = {
      modelId: String(r.model_id),
      finishId: String(r.finish_id),
      sizeCode: Number(r.size_code),
      heightCode: Number(r.height_code),
      wallThicknessMm: Number(r.wall_thickness_mm),
      hingeSide: r.hinge_side as DoorConfig['hingeSide'],
      swing: r.swing as DoorConfig['swing'],
      handleId: String(r.handle_id),
      optionIds,
      openingWidthMm: r.opening_width_mm == null ? null : Number(r.opening_width_mm),
      openingHeightMm: r.opening_height_mm == null ? null : Number(r.opening_height_mm),
    };
    return {
      id: Number(r.id),
      name: String(r.name),
      clientName: String(r.client_name),
      ownerId: r.owner_id == null ? null : Number(r.owner_id),
      ownerName: r.owner_name == null ? null : String(r.owner_name),
      config,
      netPrice: r.net_price == null ? null : Number(r.net_price),
      grossPrice: r.gross_price == null ? null : Number(r.gross_price),
      createdAt: String(r.created_at),
      updatedAt: String(r.updated_at),
    };
  }

  private static readonly PROJECT_SELECT =
    'SELECT p.*, u.username AS owner_name FROM projects p LEFT JOIN users u ON u.id = p.owner_id';

  /** Visi projektai arba (nurodžius ownerId) tik to naudotojo projektai. */
  listProjects(ownerId?: number): Project[] {
    const order = 'ORDER BY p.updated_at DESC, p.id DESC';
    const rows = ownerId == null
      ? this.db.prepare(`${Repository.PROJECT_SELECT} ${order}`).all()
      : this.db.prepare(`${Repository.PROJECT_SELECT} WHERE p.owner_id = ? ${order}`).all(ownerId);
    return (rows as Row[]).map((r) => this.toProject(r));
  }

  getProject(id: number): Project | undefined {
    const r = this.db.prepare(`${Repository.PROJECT_SELECT} WHERE p.id = ?`).get(id) as Row | undefined;
    return r ? this.toProject(r) : undefined;
  }

  /**
   * Sukuria (be id) arba atnaujina (su id) projektą kartu su parinktimis.
   * Savininkas nustatomas tik kuriant; atnaujinant jis nekeičiamas.
   */
  saveProject(p: Project, net: number | null, gross: number | null): Project {
    const c = p.config;
    const now = new Date().toISOString();
    const id = this.tx(() => {
      let projectId: number;
      const values = [p.name, p.clientName, c.modelId, c.finishId, c.sizeCode, c.heightCode, c.wallThicknessMm, c.hingeSide,
        c.swing, c.handleId, c.openingWidthMm ?? null, c.openingHeightMm ?? null, net, gross, now] as const;
      if (p.id == null) {
        const r = this.db.prepare(`INSERT INTO projects (name, client_name, model_id, finish_id, size_code, height_code,
          wall_thickness_mm, hinge_side, swing, handle_id, opening_width_mm, opening_height_mm, net_price, gross_price,
          updated_at, created_at, owner_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`).run(...values, now, p.ownerId ?? null);
        projectId = Number(r.lastInsertRowid);
      } else {
        const r = this.db.prepare(`UPDATE projects SET name = ?, client_name = ?, model_id = ?, finish_id = ?, size_code = ?,
          height_code = ?, wall_thickness_mm = ?, hinge_side = ?, swing = ?, handle_id = ?, opening_width_mm = ?,
          opening_height_mm = ?, net_price = ?, gross_price = ?, updated_at = ? WHERE id = ?`).run(...values, p.id);
        if (Number(r.changes) === 0) throw new NotFoundError();
        projectId = p.id;
        this.db.prepare('DELETE FROM project_options WHERE project_id = ?').run(projectId);
      }
      const ins = this.db.prepare('INSERT INTO project_options (project_id, option_id) VALUES (?, ?)');
      for (const o of new Set(c.optionIds)) ins.run(projectId, o);
      return projectId;
    });
    return this.getProject(id)!;
  }

  deleteProject(id: number): boolean {
    return Number(this.db.prepare('DELETE FROM projects WHERE id = ?').run(id).changes) > 0;
  }

  // --- Naudotojai ir sesijos (NFR5) ---

  private toUser = (r: Row): User => ({
    id: Number(r.id), username: String(r.username), role: r.role as Role, createdAt: String(r.created_at),
  });

  listUsers(): User[] {
    return (this.db.prepare('SELECT id, username, role, created_at FROM users ORDER BY id').all() as Row[]).map(this.toUser);
  }

  getUser(id: number): User | undefined {
    const r = this.db.prepare('SELECT id, username, role, created_at FROM users WHERE id = ?').get(id) as Row | undefined;
    return r ? this.toUser(r) : undefined;
  }

  /** Grąžina naudotoją ir jo slaptažodžio maišą prisijungimui patikrinti. */
  findUserForLogin(username: string): (User & { passwordHash: string }) | undefined {
    const r = this.db.prepare('SELECT * FROM users WHERE username = ?').get(username) as Row | undefined;
    return r ? { ...this.toUser(r), passwordHash: String(r.password_hash) } : undefined;
  }

  usernameTaken(username: string): boolean {
    return this.db.prepare('SELECT 1 FROM users WHERE username = ?').get(username) !== undefined;
  }

  createUser(username: string, password: string, role: Role): User {
    const r = this.db.prepare('INSERT INTO users (username, password_hash, role, created_at) VALUES (?, ?, ?, ?)')
      .run(username, hashPassword(password), role, new Date().toISOString());
    return this.getUser(Number(r.lastInsertRowid))!;
  }

  updateUser(id: number, changes: { role?: Role; password?: string }): User | undefined {
    if (changes.role) this.db.prepare('UPDATE users SET role = ? WHERE id = ?').run(changes.role, id);
    if (changes.password) {
      this.db.prepare('UPDATE users SET password_hash = ? WHERE id = ?').run(hashPassword(changes.password), id);
      this.db.prepare('DELETE FROM sessions WHERE user_id = ?').run(id);
    }
    return this.getUser(id);
  }

  deleteUser(id: number): boolean {
    return Number(this.db.prepare('DELETE FROM users WHERE id = ?').run(id).changes) > 0;
  }

  countAdmins(): number {
    return Number((this.db.prepare("SELECT COUNT(*) AS n FROM users WHERE role = 'administratorius'").get() as Row).n);
  }

  createSession(token: string, userId: number): void {
    this.db.prepare('DELETE FROM sessions WHERE expires_at < ?').run(new Date().toISOString());
    this.db.prepare('INSERT INTO sessions (token, user_id, expires_at) VALUES (?, ?, ?)')
      .run(token, userId, new Date(Date.now() + SESSION_TTL_MS).toISOString());
  }

  userBySession(token: string): User | undefined {
    const r = this.db.prepare(`SELECT u.id, u.username, u.role, u.created_at FROM sessions s JOIN users u ON u.id = s.user_id
      WHERE s.token = ? AND s.expires_at > ?`).get(token, new Date().toISOString()) as Row | undefined;
    return r ? this.toUser(r) : undefined;
  }

  deleteSession(token: string): void {
    this.db.prepare('DELETE FROM sessions WHERE token = ?').run(token);
  }
}

export class NotFoundError extends Error {}
