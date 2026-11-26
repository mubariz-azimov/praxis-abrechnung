import { useAuth } from './auth/AuthContext';
import { AdminPage } from './pages/AdminPage';
import { LoginPage } from './pages/LoginPage';
import { PracticePage } from './pages/PracticePage';
import { ReviewerPage } from './pages/ReviewerPage';

const roleLabel = { PRACTICE: 'Praxis', REVIEWER: 'Prüfer', ADMIN: 'Administration' } as const;

export function App() {
  const { user, restoring, logout } = useAuth();

  if (restoring) return <p className="muted placeholder">Sitzung wird geladen …</p>;
  if (!user) return <LoginPage />;

  return (
    <>
      <header className="topbar">
        <strong>Praxis-Abrechnung</strong>
        <span className="muted">{user.username}, {roleLabel[user.role]}</span>
        <button className="link" onClick={logout}>Abmelden</button>
      </header>
      <main className="content">
        {user.role === 'PRACTICE' && <PracticePage />}
        {user.role === 'REVIEWER' && <ReviewerPage />}
        {user.role === 'ADMIN' && <AdminPage />}
      </main>
    </>
  );
}
