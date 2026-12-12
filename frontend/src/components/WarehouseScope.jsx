import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { loadOptions } from '../catalog/catalogs.js';

const WarehouseScope = createContext(null);

// Share the viewing filter; the API remains responsible for warehouse permissions.
export function WarehouseScopeProvider({ children }) {
  const { api } = useSession();
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ warehouses: [], warehouseId: '', loading: true, error: '' });

  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    setState(current => ({ ...current, loading: true, error: '' }));
    loadOptions(api, 'warehouses', {}, controller.signal)
      .then(warehouses => {
        if (!live) return;
        setState(current => ({ warehouses, warehouseId: warehouses.some(row => row.id === current.warehouseId) ? current.warehouseId : warehouses[0]?.id || '', loading: false, error: '' }));
      })
      .catch(failure => {
        if (live) setState(current => ({ ...current, loading: false, error: apiMessage(failure) }));
      });
    return () => { live = false; controller.abort(); };
  }, [api, revision]);

  const setWarehouseId = useCallback(id => {
    setState(current => current.warehouses.some(row => row.id === id) ? { ...current, warehouseId: id } : current);
  }, []);
  const retry = useCallback(() => setRevision(value => value + 1), []);
  const value = useMemo(() => ({ ...state, setWarehouseId, retry }), [state, setWarehouseId, retry]);
  return <WarehouseScope.Provider value={value}>{children}</WarehouseScope.Provider>;
}

export function useWarehouseScope() {
  const value = useContext(WarehouseScope);
  if (!value) throw new Error('WarehouseScopeProvider is required.');
  return value;
}
