import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { http } from '../api/api';
import type { TokenResponse, User } from '../api/types';

interface AuthState {
  user: User | null;
  restoring: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

const toUser = (tokens: TokenResponse): User => ({ username: tokens.username, role: tokens.role });

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [restoring, setRestoring] = useState(true);

  // After a reload the access token is gone (memory only); the refresh cookie restores the session.
  useEffect(() => {
    http.refresh()
      .then((tokens) => setUser(tokens ? toUser(tokens) : null))
      .catch(() => setUser(null))
      .finally(() => setRestoring(false));
    const expired = () => setUser(null);
    window.addEventListener('session-expired', expired);
    return () => window.removeEventListener('session-expired', expired);
  }, []);

  const login = useCallback(async (username: string, password: string) => {
    setUser(toUser(await http.login(username, password)));
  }, []);

  const logout = useCallback(async () => {
    await http.logout();
    setUser(null);
  }, []);

  return <AuthContext.Provider value={{ user, restoring, login, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}
