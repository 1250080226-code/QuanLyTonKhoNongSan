import axios, { AxiosHeaders } from 'axios';
import { newIdempotencyKey } from './idempotency.js';

export function createApiClient({ baseURL, getToken, onUnauthorized = () => {}, onFailure = () => {} }) {
  const origin = globalThis.location?.origin || 'http://localhost';
  const boundary = new URL(baseURL, origin);
  const prefix = boundary.pathname.replace(/\/$/, '');
  const api = axios.create({ baseURL, timeout: 10000, withCredentials: false });

  api.interceptors.request.use((config) => {
    // getUri follows Axios URL-combination rules, including leading slashes.
    // Check the resolved origin AND path before any credential is attached.
    const target = new URL(api.getUri(config), origin);
    if (target.origin !== boundary.origin || !(target.pathname === prefix || target.pathname.startsWith(`${prefix}/`))) {
      throw new Error('Request target is outside the configured API.');
    }
    config.headers = AxiosHeaders.from(config.headers);
    config.headers.delete('Authorization');
    const token = target.pathname === `${prefix}/auth/login` ? null : getToken();
    if (token) config.headers.set('Authorization', `Bearer ${token}`);
    if (config.method?.toLowerCase() === 'post' && ['receipts', 'issues', 'stock-counts'].some(resource => target.pathname === `${prefix}/${resource}`)
        && !config.headers.has('Idempotency-Key')) config.headers.set('Idempotency-Key', newIdempotencyKey());
    return config;
  });

  api.interceptors.response.use((response) => response, (error) => {
    const token = getToken();
    const authorization = AxiosHeaders.from(error.config?.headers).get('Authorization');
    // A delayed failure from an old session must not sign out a newer login.
    if (error.response?.status === 401 && token && authorization === `Bearer ${token}`) onUnauthorized();
    if ([403, 409, 503].includes(error.response?.status) && token && authorization === `Bearer ${token}`) onFailure(error);
    return Promise.reject(error);
  });
  return api;
}

export function apiMessage(error) {
  return error.response?.data?.message || 'Không kết nối được với hệ thống. Vui lòng thử lại.';
}
