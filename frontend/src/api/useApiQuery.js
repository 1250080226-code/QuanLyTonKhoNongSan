import { useCallback, useEffect, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from './client.js';

export function useApiQuery(path, params = {}) {
  const { api } = useSession();
  const key = JSON.stringify(params);
  const request = JSON.stringify([path, key]);
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ loading: false, data: null, error: '' });
  const refresh = useCallback(() => setRevision(value => value + 1), []);
  useEffect(() => {
    if (!path) { setState({ request, loading: false, data: null, error: '' }); return; }
    let live = true;
    const controller = new AbortController();
    setState({ request, loading: true, data: null, error: '' });
    api.get(path, { params: JSON.parse(key), signal: controller.signal })
      .then(({ data }) => { if (live) setState({ request, loading: false, data, error: '' }); })
      .catch(error => { if (live) setState({ request, loading: false, data: null, error: apiMessage(error) }); });
    return () => { live = false; controller.abort(); };
  }, [api, path, key, request, revision]);
  // A new path/filter may render before its effect runs; never expose an old
  // response to a table expecting a different schema or warehouse scope.
  return { ...(state.request === request ? state : { loading: Boolean(path), data: null, error: '' }), refresh };
}
