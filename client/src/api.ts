import type { Catalog, Project, Role, User } from '@duru/shared';

export class ApiError extends Error {
  constructor(public readonly messages: string[], public readonly status = 0) {
    super(messages.join(' '));
  }
}

const TOKEN_KEY = 'duru.token';
let token: string | null = localStorage.getItem(TOKEN_KEY);

export const setToken = (t: string | null) => {
  token = t;
  if (t) localStorage.setItem(TOKEN_KEY, t);
  else localStorage.removeItem(TOKEN_KEY);
};
export const hasToken = () => token != null;

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`/api${path}`, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...init?.headers,
    },
  });
  if (res.status === 204) return undefined as T;
  const body = await res.json().catch(() => ({}));
  if (!res.ok) throw new ApiError(body.errors ?? [`Užklausa nepavyko (${res.status}).`], res.status);
  return body as T;
}

const send = (method: string, body?: unknown): RequestInit => ({ method, body: body === undefined ? undefined : JSON.stringify(body) });

type AuthResult = { token: string; user: User };

export const api = {
  register: (username: string, password: string) => request<AuthResult>('/auth/register', send('POST', { username, password })),
  login: (username: string, password: string) => request<AuthResult>('/auth/login', send('POST', { username, password })),
  logout: () => request<void>('/auth/logout', send('POST')),
  me: () => request<User>('/auth/me'),

  getCatalog: () => request<Catalog>('/catalog'),
  saveCatalog: (c: Catalog) => request<Catalog>('/catalog', send('PUT', c)),

  listProjects: () => request<Project[]>('/projects'),
  getProject: (id: number) => request<Project>(`/projects/${id}`),
  saveProject: (p: Project) =>
    p.id == null ? request<Project>('/projects', send('POST', p)) : request<Project>(`/projects/${p.id}`, send('PUT', p)),
  deleteProject: (id: number) => request<void>(`/projects/${id}`, send('DELETE')),

  listUsers: () => request<User[]>('/users'),
  createUser: (username: string, password: string, role: Role) => request<User>('/users', send('POST', { username, password, role })),
  updateUser: (id: number, changes: { role?: Role; password?: string }) => request<User>(`/users/${id}`, send('PUT', changes)),
  deleteUser: (id: number) => request<void>(`/users/${id}`, send('DELETE')),
};
