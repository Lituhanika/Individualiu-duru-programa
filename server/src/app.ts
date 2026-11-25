import express, { type NextFunction, type Request, type Response } from 'express';
import {
  calculatePrice,
  hasErrors,
  validateCatalog,
  validateConfig,
  type Catalog,
  type Project,
  type Role,
  type User,
} from '@duru/shared';
import { MIN_PASSWORD_LENGTH, USERNAME_RE, newToken, verifyPassword } from './auth';
import { NotFoundError, type Repository } from './db';

const ROLES: Role[] = ['klientas', 'vadybininkas', 'administratorius'];

declare module 'express-serve-static-core' {
  interface Request {
    user?: User;
    token?: string;
  }
}

/** Vadybininkas ir administratorius mato ir tvarko visus projektus, klientas – tik savo. */
const seesAllProjects = (u: User) => u.role === 'vadybininkas' || u.role === 'administratorius';

const fail = (res: Response, status: number, ...errors: string[]) => res.status(status).json({ errors });

function credentialProblems(username: unknown, password: unknown): string[] {
  const problems: string[] = [];
  if (typeof username !== 'string' || !USERNAME_RE.test(username)) {
    problems.push('Prisijungimo vardas turi būti 3–40 simbolių (raidės, skaičiai, „.“, „_“, „-“).');
  }
  if (typeof password !== 'string' || password.length < MIN_PASSWORD_LENGTH) {
    problems.push(`Slaptažodis turi būti ne trumpesnis kaip ${MIN_PASSWORD_LENGTH} simboliai.`);
  }
  return problems;
}

/**
 * Sukuria REST API. Kaina visada perskaičiuojama serveryje – kliento siųsta kaina nenaudojama.
 * Autentifikacija – sesijos raktas antraštėje „Authorization: Bearer <raktas>“.
 */
export function createApp(repo: Repository) {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  // Nustato prisijungusį naudotoją (jei raktas galioja).
  app.use((req, _res, next) => {
    const m = /^Bearer\s+(\S+)$/i.exec(req.headers.authorization ?? '');
    if (m?.[1]) {
      req.token = m[1];
      req.user = repo.userBySession(m[1]);
    }
    next();
  });

  const requireUser = (req: Request, res: Response, next: NextFunction) => {
    if (!req.user) return fail(res, 401, 'Prisijunkite.');
    next();
  };
  const requireRole = (...roles: Role[]) => (req: Request, res: Response, next: NextFunction) => {
    if (!req.user) return fail(res, 401, 'Prisijunkite.');
    if (!roles.includes(req.user.role)) return fail(res, 403, 'Šiam veiksmui neturite teisių.');
    next();
  };

  // --- Autentifikacija ---

  app.post('/api/auth/register', (req, res) => {
    const { username, password } = req.body ?? {};
    const problems = credentialProblems(username, password);
    if (problems.length) return fail(res, 400, ...problems);
    if (repo.usernameTaken(username)) return fail(res, 409, 'Toks prisijungimo vardas jau užimtas.');
    const user = repo.createUser(username, password, 'klientas');
    const token = newToken();
    repo.createSession(token, user.id);
    res.status(201).json({ token, user });
  });

  app.post('/api/auth/login', (req, res) => {
    const { username, password } = req.body ?? {};
    const found = typeof username === 'string' ? repo.findUserForLogin(username) : undefined;
    if (!found || typeof password !== 'string' || !verifyPassword(password, found.passwordHash)) {
      return fail(res, 401, 'Neteisingas prisijungimo vardas arba slaptažodis.');
    }
    const { passwordHash: _omit, ...user } = found;
    const token = newToken();
    repo.createSession(token, user.id);
    res.json({ token, user });
  });

  app.post('/api/auth/logout', (req, res) => {
    if (req.token) repo.deleteSession(req.token);
    res.status(204).end();
  });

  app.get('/api/auth/me', requireUser, (req, res) => {
    res.json(req.user);
  });

  // --- Katalogas ---

  app.get('/api/catalog', (_req, res) => {
    res.json(repo.getCatalog());
  });

  app.put('/api/catalog', requireRole('administratorius'), (req, res) => {
    const catalog = req.body as Catalog;
    const problems = validateCatalog(catalog);
    if (problems.length) return res.status(400).json({ errors: problems });
    repo.saveCatalog(catalog);
    res.json(repo.getCatalog());
  });

  // --- Projektai ---

  const canAccess = (u: User, p: Project) => seesAllProjects(u) || p.ownerId === u.id;

  app.get('/api/projects', requireUser, (req, res) => {
    const u = req.user!;
    res.json(repo.listProjects(seesAllProjects(u) ? undefined : u.id));
  });

  app.get('/api/projects/:id', requireUser, (req, res) => {
    const p = repo.getProject(Number(req.params.id));
    if (!p || !canAccess(req.user!, p)) return fail(res, 404, 'Projektas nerastas.');
    res.json(p);
  });

  const save = (req: Request, res: Response, id?: number) => {
    const body = req.body as Project;
    if (!body?.config || typeof body.name !== 'string' || !body.name.trim()) {
      return fail(res, 400, 'Nurodykite projekto pavadinimą ir durų parametrus.');
    }
    const user = req.user!;
    let ownerId: number | null = user.id;
    if (id != null) {
      const existing = repo.getProject(id);
      if (!existing || !canAccess(user, existing)) return fail(res, 404, 'Projektas nerastas.');
      ownerId = existing.ownerId ?? null;
    }
    const catalog = repo.getCatalog();
    const issues = validateConfig(catalog, body.config);
    if (hasErrors(issues)) return res.status(400).json({ errors: issues.map((i) => i.message), issues });
    const price = calculatePrice(catalog, body.config);
    const saved = repo.saveProject(
      { ...body, id, ownerId, name: body.name.trim(), clientName: (body.clientName ?? '').trim() },
      price.individual ? null : price.net,
      price.individual ? null : price.gross,
    );
    res.status(id == null ? 201 : 200).json(saved);
  };

  app.post('/api/projects', requireUser, (req, res) => save(req, res));
  app.put('/api/projects/:id', requireUser, (req, res) => save(req, res, Number(req.params.id)));

  app.delete('/api/projects/:id', requireUser, (req, res) => {
    const p = repo.getProject(Number(req.params.id));
    if (!p || !canAccess(req.user!, p)) return fail(res, 404, 'Projektas nerastas.');
    repo.deleteProject(p.id!);
    res.status(204).end();
  });

  // --- Naudotojų valdymas (administratorius) ---

  app.get('/api/users', requireRole('administratorius'), (_req, res) => {
    res.json(repo.listUsers());
  });

  app.post('/api/users', requireRole('administratorius'), (req, res) => {
    const { username, password, role } = req.body ?? {};
    const problems = credentialProblems(username, password);
    if (!ROLES.includes(role)) problems.push('Pasirinkite rolę.');
    if (problems.length) return fail(res, 400, ...problems);
    if (repo.usernameTaken(username)) return fail(res, 409, 'Toks prisijungimo vardas jau užimtas.');
    res.status(201).json(repo.createUser(username, password, role));
  });

  app.put('/api/users/:id', requireRole('administratorius'), (req, res) => {
    const id = Number(req.params.id);
    const target = repo.getUser(id);
    if (!target) return fail(res, 404, 'Naudotojas nerastas.');
    const { role, password } = req.body ?? {};
    if (role !== undefined && !ROLES.includes(role)) return fail(res, 400, 'Neteisinga rolė.');
    if (password !== undefined && (typeof password !== 'string' || password.length < MIN_PASSWORD_LENGTH)) {
      return fail(res, 400, `Slaptažodis turi būti ne trumpesnis kaip ${MIN_PASSWORD_LENGTH} simboliai.`);
    }
    if (target.role === 'administratorius' && role && role !== 'administratorius' && repo.countAdmins() <= 1) {
      return fail(res, 400, 'Sistemoje turi likti bent vienas administratorius.');
    }
    res.json(repo.updateUser(id, { role, password }));
  });

  app.delete('/api/users/:id', requireRole('administratorius'), (req, res) => {
    const id = Number(req.params.id);
    if (id === req.user!.id) return fail(res, 400, 'Negalite ištrinti savo paskyros.');
    if (!repo.deleteUser(id)) return fail(res, 404, 'Naudotojas nerastas.');
    res.status(204).end();
  });

  app.use((err: unknown, _req: Request, res: Response, _next: NextFunction) => {
    if (err instanceof NotFoundError) return fail(res, 404, 'Projektas nerastas.');
    if (err instanceof SyntaxError) return fail(res, 400, 'Neteisingas užklausos formatas.');
    console.error(err);
    fail(res, 500, 'Serverio klaida.');
  });

  return app;
}
