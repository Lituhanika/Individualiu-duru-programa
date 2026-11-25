import { useEffect, useState } from 'react';
import type { Role, User } from '@duru/shared';
import { api, ApiError } from '../api';
import { ROLE_LABEL } from '../format';

/** Naudotojų ir jų rolių tvarkymas (administratorius). */
export function UsersPanel({ me }: { me: User }) {
  const [users, setUsers] = useState<User[]>([]);
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<Role>('vadybininkas');

  const run = async (fn: () => Promise<unknown>, ok: string) => {
    try {
      await fn();
      setUsers(await api.listUsers());
      setMsg({ ok: true, text: ok });
      return true;
    } catch (e) {
      setMsg({ ok: false, text: e instanceof ApiError ? e.message : 'Veiksmas nepavyko.' });
      return false;
    }
  };

  useEffect(() => {
    api.listUsers().then(setUsers).catch(() => setMsg({ ok: false, text: 'Nepavyko įkelti naudotojų.' }));
  }, []);

  const create = async () => {
    if (await run(() => api.createUser(username, password, role), `Naudotojas „${username}“ sukurtas.`)) {
      setUsername('');
      setPassword('');
    }
  };

  const resetPassword = (u: User) => {
    const p = prompt(`Naujas naudotojo „${u.username}“ slaptažodis (ne trumpesnis kaip 8 simboliai):`);
    if (p) void run(() => api.updateUser(u.id, { password: p }), 'Slaptažodis pakeistas.');
  };

  const remove = (u: User) => {
    if (confirm(`Ištrinti naudotoją „${u.username}“? Jo projektai liks be savininko.`)) {
      void run(() => api.deleteUser(u.id), 'Naudotojas ištrintas.');
    }
  };

  return (
    <section className="card">
      <h2>Naudotojai (administratorius)</h2>
      <table className="list">
        <thead><tr><th>Prisijungimo vardas</th><th>Rolė</th><th>Sukurtas</th><th /></tr></thead>
        <tbody>
          {users.map((u) => (
            <tr key={u.id}>
              <td>{u.username}{u.id === me.id && <span className="muted"> (jūs)</span>}</td>
              <td>
                <select value={u.role} onChange={(e) => void run(() => api.updateUser(u.id, { role: e.target.value as Role }), 'Rolė pakeista.')}>
                  {Object.entries(ROLE_LABEL).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </td>
              <td>{u.createdAt ? new Date(u.createdAt).toLocaleDateString('lt-LT') : ''}</td>
              <td className="actions">
                <button type="button" onClick={() => resetPassword(u)}>Keisti slaptažodį</button>
                <button type="button" className="danger" disabled={u.id === me.id} onClick={() => remove(u)}>Ištrinti</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      <h3>Naujas naudotojas</h3>
      <div className="row">
        <label>Prisijungimo vardas<input value={username} onChange={(e) => setUsername(e.target.value)} /></label>
        <label>Slaptažodis<input type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} /></label>
        <label>Rolė
          <select value={role} onChange={(e) => setRole(e.target.value as Role)}>
            {Object.entries(ROLE_LABEL).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </select>
        </label>
      </div>
      <button type="button" className="primary" disabled={!username || !password} onClick={() => void create()}>Sukurti</button>
      {msg && <div className={msg.ok ? 'msg info' : 'msg error'}>{msg.text}</div>}
    </section>
  );
}
