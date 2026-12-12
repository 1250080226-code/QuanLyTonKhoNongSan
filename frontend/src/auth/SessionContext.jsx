import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { createApiClient, apiMessage } from '../api/client.js';

const SessionContext = createContext(null);

export function SessionProvider({ children }) {
  const [session, setSession] = useState(null);
  const [notice, setNotice] = useState('');
  const [alerts, setAlerts] = useState([]);
  const alertId = useRef(0);
  const dismissAlert = useCallback(id => setAlerts(rows => rows.filter(row => row.id !== id)), []);
  const notifyFailure = useCallback(failure => {
    const status = failure.response.status;
    const message = apiMessage(failure);
    const id = ++alertId.current;
    setAlerts(rows => rows.some(row => row.status === status && row.message === message) ? rows : [...rows.slice(-2), { id, status, message }]);
  }, []);
  const current = useRef(null);
  const clearSession = useCallback((message = '') => {
    current.current = null;
    setSession(null);
    setNotice(message);
    setAlerts([]);
  }, []);
  const api = useMemo(() => createApiClient({
    baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
    getToken: () => current.current?.accessToken,
    onUnauthorized: () => clearSession('Phiên làm việc đã kết thúc. Vui lòng đăng nhập lại.'),
    onFailure: notifyFailure,
  }), [clearSession, notifyFailure]);

  const login = useCallback(async (username, password) => {
    setNotice('');
    const { data } = await api.post('/auth/login', { username, password });
    if (typeof data.accessToken !== 'string' || !Number.isFinite(Date.parse(data.expiresAt))
        || typeof data.profile?.id !== 'string' || !Array.isArray(data.profile.roleCodes)) {
      throw new Error('Invalid authentication response.');
    }
    current.current = data;
    setSession(data);
  }, [api]);

  const logout = useCallback(async () => {
    await api.post('/auth/logout');
    clearSession('Bạn đã đăng xuất.');
  }, [api, clearSession]);

  useEffect(() => {
    if (!session) return;
    const delay = Math.max(0, Date.parse(session.expiresAt) - Date.now());
    const timeout = setTimeout(() => clearSession('Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.'), delay);
    return () => clearTimeout(timeout);
  }, [session, clearSession]);

  // Credentials stay in memory: no localStorage/sessionStorage persistence.
  const value = useMemo(() => ({ session, notice, alerts, dismissAlert, api, login, logout, clearSession }),
    [session, notice, alerts, dismissAlert, api, login, logout, clearSession]);
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const value = useContext(SessionContext);
  if (!value) throw new Error('SessionProvider is required.');
  return value;
}
