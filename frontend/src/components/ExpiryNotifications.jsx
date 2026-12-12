import { useEffect, useState } from 'react';
import { Bell, CalendarClock } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useApiQuery } from '../api/useApiQuery.js';
import { QueryState, Pagination } from './QueryState.jsx';
import { Modal } from './ui/Modal.jsx';
import { useWarehouseScope } from './WarehouseScope.jsx';

export function ExpiryNotifications() {
  const { warehouses, warehouseId, setWarehouseId, loading, error, retry } = useWarehouseScope();
  const [open, setOpen] = useState(false);
  const [pagination, setPagination] = useState({ warehouseId: '', page: 0 });
  const page = pagination.warehouseId === warehouseId ? pagination.page : 0;
  const setPage = value => setPagination({ warehouseId, page: typeof value === 'function' ? value(page) : value });
  useEffect(() => setPagination({ warehouseId, page: 0 }), [warehouseId]);
  const query = useApiQuery(warehouseId && !loading && !error ? '/reports/expiry' : null, { warehouseId, withinDays: 7, includeExpired: true, page, size: 5 });
  const count = !query.loading && query.data?.warehouseId === warehouseId ? query.data.totalElements : null;
  const warehouse = warehouses.find(row => row.id === warehouseId);
  const label = `Thông báo hạn dùng${warehouse ? ` tại ${warehouse.code}` : ''}${count !== null ? `: ${count} cảnh báo lô–vị trí` : ''}`;
  return <>
    <button type="button" className="icon-button notification-trigger" aria-label={label} aria-haspopup="dialog" aria-expanded={open} onClick={() => { setOpen(true); query.refresh(); }}><Bell size={19} aria-hidden="true" />{count > 0 && <span className="notification-count" aria-hidden="true">{count > 99 ? '99+' : count}</span>}</button>
    {open && <Modal title="Cảnh báo hạn dùng" description="Lô còn dưới 7 ngày và lô hết hạn đang còn tồn; mỗi dòng là một lô tại một vị trí." onClose={() => setOpen(false)} className="notification-dialog">
      <div className="field"><label htmlFor="notification-warehouse">Kho cảnh báo</label><select id="notification-warehouse" disabled={loading} value={warehouseId} onChange={event => { setWarehouseId(event.target.value); setPage(0); }}>{!warehouses.length && <option value="">{loading ? 'Đang tải kho…' : 'Chưa có kho'}</option>}{warehouses.map(row => <option key={row.id} value={row.id}>{row.code} · {row.name}</option>)}</select></div>
      {error ? <div role="alert" className="error-message">{error}<button type="button" className="button button-secondary" onClick={retry}>Thử lại</button></div> : loading ? <p className="muted" role="status">Đang tải kho được cấp…</p> : !warehouseId ? <p className="muted">Chưa có kho được cấp.</p> : <QueryState query={query}>{!query.data?.content.length ? <p className="notice" role="status">Không có lô rủi ro trong phạm vi cảnh báo.</p> : <ul className="notification-list">{query.data.content.map(row => <li key={`${row.lotId}:${row.locationId}`}><CalendarClock size={18} aria-hidden="true" /><div><strong>{row.product.name}</strong><small>{row.batchCode} · {row.locationCode}</small><span className={`expiry-tag ${row.daysToExpiry < 0 ? 'is-expired' : 'is-near'}`}>{row.daysToExpiry < 0 ? `Quá hạn ${-row.daysToExpiry} ngày` : row.daysToExpiry === 0 ? 'Đến hạn hôm nay' : `Còn ${row.daysToExpiry} ngày`}</span></div></li>)}</ul>}</QueryState>}
      <Pagination data={query.data} page={page} onChange={setPage} loading={query.loading} /><Link className="button button-secondary" to="/bao-cao" onClick={() => setOpen(false)}>Trang báo cáo và cảnh báo</Link>
    </Modal>}
  </>;
}
