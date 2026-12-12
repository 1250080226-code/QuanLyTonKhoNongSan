import { useEffect, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { loadOptions } from '../catalog/catalogs.js';
import { apiMessage } from '../api/client.js';

export function useStockOptions(partner = 'suppliers') {
  const { api } = useSession();
  const [warehouseId, setWarehouseId] = useState('');
  const [options, setOptions] = useState({ warehouses: [], products: [], suppliers: [], customers: [], locations: [] });
  const [baseReady, setBaseReady] = useState(false);
  const [locationsReady, setLocationsReady] = useState(false);
  const [error, setError] = useState('');
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    setBaseReady(false); setError('');
    const resources = ['warehouses', 'products', partner, 'units'];
    Promise.all(resources.map(async key => [key, await loadOptions(api, key, {}, controller.signal)]))
      .then(entries => {
        if (!live) return;
        const found = Object.fromEntries(entries);
        found.products = found.products.map(row => ({ ...row, unitCode: found.units.find(unit => unit.id === row.unitId)?.code || '' }));
        setOptions(current => ({ ...current, ...found }));
        setWarehouseId(current => found.warehouses.some(row => row.id === current) ? current : found.warehouses[0]?.id || '');
        setBaseReady(true);
      }).catch(failure => { if (live) setError(apiMessage(failure)); });
    return () => { live = false; controller.abort(); };
  }, [api, partner, reload]);
  useEffect(() => {
    if (!warehouseId) { setLocationsReady(true); return; }
    let live = true;
    const controller = new AbortController();
    setLocationsReady(false);
    loadOptions(api, 'locations', { warehouseId }, controller.signal).then(locations => {
      if (live) { setOptions(current => ({ ...current, locations })); setLocationsReady(true); }
    }).catch(failure => { if (live) setError(apiMessage(failure)); });
    return () => { live = false; controller.abort(); };
  }, [api, warehouseId, reload]);
  return { warehouseId, setWarehouseId, options, loading: !baseReady || !locationsReady, error, retry: () => setReload(value => value + 1) };
}
