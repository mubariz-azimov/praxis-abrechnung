import { useState, type FormEvent } from 'react';
import { useAuth } from '../auth/AuthContext';
import { ErrorMessage } from '../components/ErrorMessage';

export function LoginPage() {
  const { login } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(username, password);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="login">
      <form className="panel login-form" onSubmit={submit}>
        <h1>Praxis-Abrechnung</h1>
        <p className="muted">Anmeldung für Praxen, Prüfer und Administration.</p>
        <label>
          Benutzername
          <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" required />
        </label>
        <label>
          Passwort
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
                 autoComplete="current-password" required />
        </label>
        <ErrorMessage error={error} />
        <button className="primary" disabled={busy}>{busy ? 'Anmelden …' : 'Anmelden'}</button>
        <p className="hint">Demo: praxis1 / pruefer1 / admin, Passwort jeweils &lt;name&gt;-demo</p>
      </form>
    </main>
  );
}
