import { useEffect, useState } from 'react';
import { useSession } from '../../auth/SessionContext.jsx';
import { apiMessage } from '../../api/client.js';
import { DashboardDataError, loadDashboardAnalytics } from './dashboard.js';

export function useDashboardAnalytics(params, revision, enabled) {
  const { api } = useSession();
  const key = JSON.stringify(params);
  const [state, setState] = useState({ key: '', revision: '', data: null, loading: false, error: '' });
  useEffect(() => {
    if (!enabled) return;
    let live = true;
    const controller = new AbortController();
    setState({ key, revision, data: null, loading: true, error: '' });
    loadDashboardAnalytics(api, JSON.parse(key), controller.signal)
      .then(data => { if (live) setState({ key, revision, data, loading: false, error: '' }); })
      .catch(error => {
        if (live) setState({ key, revision, data: null, loading: false, error: error instanceof DashboardDataError ? error.message : apiMessage(error) });
      });
    return () => { live = false; controller.abort(); };
  }, [api, enabled, key, revision]);
  return state.key === key && state.revision === revision ? state : { data: null, loading: enabled, error: '' };
}
