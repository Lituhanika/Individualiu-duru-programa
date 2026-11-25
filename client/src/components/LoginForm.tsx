import { useState, type FormEvent } from 'react';
import type { User } from '@duru/shared';
import { api, ApiError, setToken } from '../api';

interface Props {
  onLoggedIn: (u: User) => void;
  onCancel: () => void;
}

/** Prisijungimas ir kliento registracija. */
export function LoginForm({ onLoggedIn, onCancel }: Props) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState<string[]>([]);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      const r = mode === 'login' ? await api.login(username, password) : await api.register(username, password);
      setToken(r.token);
      onLoggedIn(r.user);
    } catch (err) {
      setErrors(err instanceof ApiError ? err.messages : ['Nepavyko prisijungti prie serverio.']);
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="card narrow">
      <h2>{mode === 'login' ? 'Prisijungimas' : 'Registracija'}</h2>
      <form onSubmit={(e) => void submit(e)}>
        <label>Prisijungimo vardas
          <input autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} />
        </label>
        <label>Slaptažodis
          <input type="password" autoComplete={mode === 'login' ? 'current-password' : 'new-password'} value={password}
            onChange={(e) => setPassword(e.target.value)} />
        </label>
        {mode === 'register' && <div className="muted">Slaptažodis – ne trumpesnis kaip 8 simboliai.</div>}
        {errors.map((t) => <div key={t} className="msg error">{t}</div>)}
        <div className="buttons">
          <button type="submit" className="primary" disabled={busy || !username || !password}>
            {mode === 'login' ? 'Prisijungti' : 'Užsiregistruoti'}
          </button>
          <button type="button" onClick={onCancel}>Atšaukti</button>
        </div>
      </form>
      <p className="muted">
        {mode === 'login' ? 'Neturite paskyros? ' : 'Jau turite paskyrą? '}
        <button type="button" className="link" onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setErrors([]); }}>
          {mode === 'login' ? 'Užsiregistruokite' : 'Prisijunkite'}
        </button>
      </p>
    </section>
  );
}
