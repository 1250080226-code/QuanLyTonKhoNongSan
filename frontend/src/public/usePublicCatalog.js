import { useCallback, useEffect, useState } from 'react';
import { createApiClient, apiMessage } from '../api/client.js';
import { loadOptions } from '../catalog/catalogs.js';

// Separate from SessionContext: public navigation never carries or expires a staff token.
export const publicApi = createApiClient({ baseURL: `${(import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\/$/, '')}/public`, getToken: () => null });

export function usePublicQuery(path, params = {}) {
  const key = JSON.stringify(params);
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ loading: true, data: null, error: '', status: null });
  const refresh = useCallback(() => setRevision(value => value + 1), []);
  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    setState({ loading: true, data: null, error: '', status: null });
    publicApi.get(path, { params: JSON.parse(key), signal: controller.signal })
      .then(({ data }) => { if (live) setState({ loading: false, data, error: '', status: 200 }); })
      .catch(error => { if (live) setState({ loading: false, data: null, error: apiMessage(error), status: error.response?.status }); });
    return () => { live = false; controller.abort(); };
  }, [path, key, revision]);
  return { ...state, refresh };
}

export function usePublicCategories() {
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ loading: true, rows: [], error: '' });
  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    setState({ loading: true, rows: [], error: '' });
    loadOptions(publicApi, 'categories', {}, controller.signal)
      .then(rows => { if (live) setState({ loading: false, rows, error: '' }); })
      .catch(error => { if (live) setState({ loading: false, rows: [], error: apiMessage(error) }); });
    return () => { live = false; controller.abort(); };
  }, [revision]);
  return { ...state, refresh: () => setRevision(value => value + 1) };
}
