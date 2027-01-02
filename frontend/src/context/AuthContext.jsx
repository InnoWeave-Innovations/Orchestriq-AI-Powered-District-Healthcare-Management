import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import {
  fetchCurrentUser,
  loginRequest,
  logoutRequest,
} from '../services/authApi';
import { normalizeRole } from '../utils/roleRoutes';

const STORAGE_KEYS = {
  token: 'orchestriq.accessToken',
  expiresAt: 'orchestriq.expiresAt',
  user: 'orchestriq.user',
};

const AuthContext = createContext(null);

function readStoredSession() {
  try {
    const token = sessionStorage.getItem(STORAGE_KEYS.token);
    const expiresAtRaw = sessionStorage.getItem(STORAGE_KEYS.expiresAt);
    const userRaw = sessionStorage.getItem(STORAGE_KEYS.user);

    if (!token || !userRaw) return null;

    const expiresAt = Number(expiresAtRaw);
    if (Number.isFinite(expiresAt) && expiresAt > 0 && Date.now() >= expiresAt) {
      clearStoredSession();
      return null;
    }

    const user = JSON.parse(userRaw);
    if (!user?.userId || !user?.role) {
      clearStoredSession();
      return null;
    }

    return { token, expiresAt, user };
  } catch {
    clearStoredSession();
    return null;
  }
}

function saveStoredSession({ token, expiresAt, user }) {
  sessionStorage.setItem(STORAGE_KEYS.token, token);
  sessionStorage.setItem(STORAGE_KEYS.expiresAt, String(expiresAt));
  sessionStorage.setItem(STORAGE_KEYS.user, JSON.stringify(user));
}

function clearStoredSession() {
  sessionStorage.removeItem(STORAGE_KEYS.token);
  sessionStorage.removeItem(STORAGE_KEYS.expiresAt);
  sessionStorage.removeItem(STORAGE_KEYS.user);
}

export function AuthProvider({ children }) {
  const initialSession = useMemo(() => readStoredSession(), []);

  const [token, setToken] = useState(initialSession?.token ?? null);
  const [user, setUser] = useState(initialSession?.user ?? null);
  const [isVerifying, setIsVerifying] = useState(Boolean(initialSession?.token));

  const clearAuth = useCallback(() => {
    clearStoredSession();
    setToken(null);
    setUser(null);
  }, []);

  // Re-validate stored JWT against GET /api/v1/auth/me on initial load/refresh
  useEffect(() => {
    if (!initialSession?.token) {
      setIsVerifying(false);
      return;
    }

    let cancelled = false;

    fetchCurrentUser(initialSession.token)
      .then((context) => {
        if (cancelled) return;
        const verifiedUser = {
          userId: context.userId,
          fullName: context.fullName,
          role: normalizeRole(context.role),
        };
        setUser(verifiedUser);
        saveStoredSession({
          token: initialSession.token,
          expiresAt: initialSession.expiresAt,
          user: verifiedUser,
        });
      })
      .catch((error) => {
        if (cancelled) return;
        // Clear session only when token is invalid/revoked/forbidden.
        // For 409 (e.g., DOCTOR account without an active doctor profile yet),
        // retain the authenticated login identity so the user isn't locked out.
        if (error?.status === 401 || error?.status === 403) {
          clearAuth();
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsVerifying(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [initialSession, clearAuth]);

  // Auto-clear local state when the JWT expiry window elapses
  useEffect(() => {
    if (!token) return;
    const expiresAt = Number(sessionStorage.getItem(STORAGE_KEYS.expiresAt));
    if (!Number.isFinite(expiresAt) || expiresAt <= 0) return;

    const remainingMs = expiresAt - Date.now();
    if (remainingMs <= 0) {
      clearAuth();
      return;
    }

    const timer = window.setTimeout(clearAuth, remainingMs);
    return () => window.clearTimeout(timer);
  }, [token, clearAuth]);

  const login = useCallback(async ({ email, password }) => {
    const data = await loginRequest({ email, password });

    const nextUser = {
      userId: data.userId,
      fullName: data.fullName,
      role: normalizeRole(data.role),
    };

    const ttlMs = (Number(data.expiresIn) || 900) * 1000;
    const expiresAt = Date.now() + ttlMs;

    saveStoredSession({
      token: data.accessToken,
      expiresAt,
      user: nextUser,
    });

    setToken(data.accessToken);
    setUser(nextUser);
    setIsVerifying(false);

    return nextUser;
  }, []);

  const logout = useCallback(async () => {
    const activeToken = token ?? sessionStorage.getItem(STORAGE_KEYS.token);
    try {
      if (activeToken) {
        await logoutRequest(activeToken);
      }
    } catch {
      // Proceed with local sign-out even if token is already expired or server is down.
    } finally {
      clearAuth();
    }
  }, [token, clearAuth]);

  const value = useMemo(
    () => ({
      token,
      user,
      isAuthenticated: Boolean(token && user),
      isVerifying,
      login,
      logout,
    }),
    [token, user, isVerifying, login, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside an AuthProvider');
  }
  return context;
}
