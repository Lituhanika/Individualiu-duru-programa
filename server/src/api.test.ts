import type { AddressInfo } from 'node:net';
import type { Server } from 'node:http';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { defaultConfig, type Catalog, type Project, type User } from '@duru/shared';
import { createApp } from './app';
import { Repository } from './db';

let server: Server;
let base: string;
let repo: Repository;
let admin = '';

const ADMIN_PASSWORD = 'testas-admin-1';

const json = (method: string, body?: unknown, token?: string): RequestInit => ({
  method,
  headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
  body: body === undefined ? undefined : JSON.stringify(body),
});

const login = async (username: string, password: string) => {
  const r = await fetch(`${base}/auth/login`, json('POST', { username, password }));
  return { status: r.status, body: (await r.json()) as { token: string; user: User } };
};

beforeAll(async () => {
  repo = new Repository(':memory:', { adminPassword: ADMIN_PASSWORD });
  const app = createApp(repo);
  await new Promise<void>((resolve) => {
    server = app.listen(0, () => resolve());
  });
  base = `http://127.0.0.1:${(server.address() as AddressInfo).port}/api`;
  admin = (await login('admin', ADMIN_PASSWORD)).body.token;
});

afterAll(() => new Promise<void>((resolve) => server.close(() => resolve())));

describe('REST API', () => {
  it('T13: pateikia pradinį katalogą iš duomenų bazės be prisijungimo (FR4, FR5)', async () => {
    const c = (await (await fetch(`${base}/catalog`)).json()) as Catalog;
    expect(c.models).toHaveLength(3);
    expect(c.frameIntervals.map((i) => i.id)).toEqual(['A', 'B', 'C', 'D', 'E']);
    expect(c.vatRate).toBe(0.21);
  });

  it('T14: išsaugo, atnaujina, atidaro ir ištrina projektą; kainą perskaičiuoja serveris (FR1, FR9)', async () => {
    const draft: Project = { name: 'Butas, miegamasis', clientName: 'Testas', config: { ...defaultConfig, optionIds: ['slenkstis'] }, grossPrice: 1 };
    const created = await fetch(`${base}/projects`, json('POST', draft, admin));
    expect(created.status).toBe(201);
    const p = (await created.json()) as Project;
    expect(p.id).toBeTypeOf('number');
    expect(p.netPrice).toBe(286);
    expect(p.grossPrice).toBe(346.06);
    expect(p.config.optionIds).toEqual(['slenkstis']);
    expect(p.ownerName).toBe('admin');

    const updated = (await (await fetch(`${base}/projects/${p.id}`, json('PUT', { ...p, config: { ...p.config, optionIds: [] } }, admin))).json()) as Project;
    expect(updated.config.optionIds).toEqual([]);
    expect(updated.netPrice).toBe(260);

    const list = (await (await fetch(`${base}/projects`, json('GET', undefined, admin))).json()) as Project[];
    expect(list).toHaveLength(1);

    expect((await fetch(`${base}/projects/${p.id}`, json('DELETE', undefined, admin))).status).toBe(204);
    expect((await fetch(`${base}/projects/${p.id}`, json('GET', undefined, admin))).status).toBe(404);
  });

  it('T15: atmeta projektą su klaidingais parametrais (FR3)', async () => {
    const r = await fetch(`${base}/projects`, json('POST', { name: 'Bloga', clientName: '', config: { ...defaultConfig, wallThicknessMm: 400 } }, admin));
    expect(r.status).toBe(400);
    const body = (await r.json()) as { errors: string[] };
    expect(body.errors[0]).toContain('400 mm');
  });

  it('T16: administratorius pakeičia kainą, neteisingas katalogas atmetamas (FR11)', async () => {
    const c = (await (await fetch(`${base}/catalog`)).json()) as Catalog;
    c.handles[1]!.price = 20;
    const ok = (await (await fetch(`${base}/catalog`, json('PUT', c, admin))).json()) as Catalog;
    expect(ok.handles[1]!.price).toBe(20);

    c.handles[1]!.price = -1;
    expect((await fetch(`${base}/catalog`, json('PUT', c, admin))).status).toBe(400);
  });

  it('T17: administratorius prideda ir pašalina katalogo įrašus (FR11)', async () => {
    const c = (await (await fetch(`${base}/catalog`)).json()) as Catalog;
    c.models.push({ id: 'nova', name: 'Nova', construction: 'aklina' });
    c.leafPrices.push({ modelId: 'nova', finishId: 'balta', price: 199 });
    c.options = c.options.filter((o) => o.id !== 'ventiliacija');
    c.handles.push({ id: 'matine', name: 'Rankena Matinė', price: 9 });
    const saved = (await (await fetch(`${base}/catalog`, json('PUT', c, admin))).json()) as Catalog;
    expect(saved.models.map((m) => m.id)).toContain('nova');
    expect(saved.leafPrices).toContainEqual({ modelId: 'nova', finishId: 'balta', price: 199 });
    expect(saved.options.map((o) => o.id)).not.toContain('ventiliacija');
    expect(saved.handles.at(-1)?.name).toBe('Rankena Matinė');

    const bad = structuredClone(saved);
    bad.models.push({ id: 'nova', name: 'Dublikatas', construction: 'aklina' });
    expect((await fetch(`${base}/catalog`, json('PUT', bad, admin))).status).toBe(400);
  });
});

describe('Naudotojai ir rolės (NFR5)', () => {
  it('T18: slaptažodis saugomas kaip maiša, neteisingas slaptažodis atmetamas', async () => {
    const r = await fetch(`${base}/auth/register`, json('POST', { username: 'jonas', password: 'slaptas123' }));
    expect(r.status).toBe(201);
    const { user } = (await r.json()) as { user: User };
    expect(user.role).toBe('klientas');
    expect(user).not.toHaveProperty('passwordHash');

    const row = repo.db.prepare('SELECT password_hash FROM users WHERE username = ?').get('jonas') as { password_hash: string };
    expect(row.password_hash).not.toContain('slaptas123');
    expect(row.password_hash).toMatch(/^scrypt\$[0-9a-f]{32}\$[0-9a-f]{128}$/);

    expect((await login('jonas', 'neteisingas')).status).toBe(401);
    expect((await login('jonas', 'slaptas123')).status).toBe(200);
    expect((await fetch(`${base}/auth/register`, json('POST', { username: 'jonas', password: 'kitas12345' }))).status).toBe(409);
    expect((await fetch(`${base}/auth/register`, json('POST', { username: 'x', password: '123' }))).status).toBe(400);
  });

  it('T19: klientas mato tik savo projektus, vadybininkas – visus', async () => {
    const jonas = (await login('jonas', 'slaptas123')).body.token;
    await fetch(`${base}/auth/register`, json('POST', { username: 'ona', password: 'slaptas456' }));
    const ona = (await login('ona', 'slaptas456')).body.token;

    const own = (await (await fetch(`${base}/projects`, json('POST', { name: 'Jono durys', clientName: '', config: defaultConfig }, jonas))).json()) as Project;
    await fetch(`${base}/projects`, json('POST', { name: 'Onos durys', clientName: '', config: defaultConfig }, ona));

    const jonoList = (await (await fetch(`${base}/projects`, json('GET', undefined, jonas))).json()) as Project[];
    expect(jonoList.map((p) => p.name)).toEqual(['Jono durys']);
    expect((await fetch(`${base}/projects/${own.id}`, json('GET', undefined, ona))).status).toBe(404);
    expect((await fetch(`${base}/projects/${own.id}`, json('DELETE', undefined, ona))).status).toBe(404);

    const created = await fetch(`${base}/users`, json('POST', { username: 'vadyb', password: 'vadyb1234', role: 'vadybininkas' }, admin));
    expect(created.status).toBe(201);
    const manager = (await login('vadyb', 'vadyb1234')).body.token;
    const all = (await (await fetch(`${base}/projects`, json('GET', undefined, manager))).json()) as Project[];
    expect(all.map((p) => p.name).sort()).toEqual(['Jono durys', 'Onos durys']);
  });

  it('T20: be prisijungimo ar be teisių katalogo ir naudotojų keisti negalima', async () => {
    const c = (await (await fetch(`${base}/catalog`)).json()) as Catalog;
    expect((await fetch(`${base}/catalog`, json('PUT', c))).status).toBe(401);
    expect((await fetch(`${base}/projects`)).status).toBe(401);
    const jonas = (await login('jonas', 'slaptas123')).body.token;
    expect((await fetch(`${base}/catalog`, json('PUT', c, jonas))).status).toBe(403);
    expect((await fetch(`${base}/users`, json('GET', undefined, jonas))).status).toBe(403);
    const manager = (await login('vadyb', 'vadyb1234')).body.token;
    expect((await fetch(`${base}/catalog`, json('PUT', c, manager))).status).toBe(403);
  });

  it('T21: atsijungus sesijos raktas nebegalioja; paskutinio administratoriaus rolės pakeisti negalima', async () => {
    const { token } = (await login('jonas', 'slaptas123')).body;
    expect((await fetch(`${base}/auth/me`, json('GET', undefined, token))).status).toBe(200);
    await fetch(`${base}/auth/logout`, json('POST', undefined, token));
    expect((await fetch(`${base}/auth/me`, json('GET', undefined, token))).status).toBe(401);

    const me = (await (await fetch(`${base}/auth/me`, json('GET', undefined, admin))).json()) as User;
    expect((await fetch(`${base}/users/${me.id}`, json('PUT', { role: 'klientas' }, admin))).status).toBe(400);
    expect((await fetch(`${base}/users/${me.id}`, json('DELETE', undefined, admin))).status).toBe(400);
  });
});
