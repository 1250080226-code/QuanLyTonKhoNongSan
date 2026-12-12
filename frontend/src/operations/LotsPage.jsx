import { lazy, Suspense, useEffect, useState } from 'react';
import { LotList } from './LotList.jsx';
const LotLabelDialog = lazy(() => import('./LotLabelDialog.jsx').then(module => ({ default: module.LotLabelDialog })));
import { useSession } from '../auth/SessionContext.jsx';
import { useApiQuery } from '../api/useApiQuery.js';
import { apiMessage } from '../api/client.js';
import { QueryState, Pagination } from '../components/QueryState.jsx';
import { Modal } from '../components/ui/Modal.jsx';
import { QualityBadge } from '../components/QualityBadge.jsx';
import { formatDecimal } from '../reports/reports.js';
import { useStockOptions } from './useStockOptions.js';
import { CatalogSelect, ProductLabel, WarehouseFilter } from './StockFields.jsx';
import { canManageStock, qualityStatuses } from './operations.js';

export function LotsPage() {
  const { api, session } = useSession();
  const stock = useStockOptions();
  const [filters, setFilters] = useState({ search: '', productId: '', qualityStatus: '' });
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState(null);
  const [labelLot, setLabelLot] = useState(null);
  const [target, setTarget] = useState('');
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const manager = canManageStock(session.profile);
  const query = useApiQuery(stock.warehouseId ? '/lots' : null, { warehouseId: stock.warehouseId, ...filters, page, size: 20 });
  const history = useApiQuery(selected ? `/lots/${selected.id}/quality-history` : null);
  useEffect(() => { setPage(0); setSelected(null); setError(''); setNotice(''); }, [stock.warehouseId]);
  async function change(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      const { data } = await api.patch(`/lots/${selected.id}/quality`, { expectedVersion: selected.version, qualityStatus: target, reason });
      setSelected(data); setReason(''); query.refresh(); history.refresh(); setNotice('Đã cập nhật chất lượng lô và lưu lịch sử. Số lượng tồn được giữ nguyên.');
    } catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }
  const update = (field, value) => { setFilters(current => ({ ...current, [field]: value })); setPage(0); };
  return <>
    <div className="page-heading"><div><span className="eyebrow">THEO DÕI LÔ</span><h1 tabIndex={-1}>Chất lượng lô</h1><p className="muted">Cách ly lô cần kiểm tra, khóa xuất hàng hỏng và truy vết các lần thay đổi.</p></div></div>
    <WarehouseFilter stock={stock} disabled={busy} />
    <form className="filter-grid" onSubmit={event => { event.preventDefault(); update('search', search); }}><div className="field"><label htmlFor="lot-search">Tìm mã lô / nông sản</label><input id="lot-search" maxLength={200} value={search} onChange={event => setSearch(event.target.value)} /></div><CatalogSelect id="lot-product" label="Nông sản" optional rows={stock.options.products} value={filters.productId} onChange={value => update('productId', value)} /><div className="field"><label htmlFor="lot-status">Chất lượng</label><select id="lot-status" value={filters.qualityStatus} onChange={event => update('qualityStatus', event.target.value)}><option value="">Tất cả</option>{Object.entries(qualityStatuses).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div><button className="button button-secondary">Tìm kiếm</button></form>
    {!selected && notice && <p role="status" className="notice">{notice}</p>}
    {selected && <Modal title="Lịch sử chất lượng" description={'Lô ' + selected.batchCode} busy={busy} onClose={() => setSelected(null)} className="lot-history-dialog">
      <ProductLabel product={selected.product} />
      <dl className="lot-history-summary">
        <div><dt>Chất lượng</dt><dd><QualityBadge status={selected.qualityStatus} /></dd></div>
        <div><dt>Tồn vật lý</dt><dd>{formatDecimal(selected.quantityOnHand)} {selected.product.unitCode}</dd></div>
        <div><dt>Hạn sử dụng</dt><dd><time dateTime={selected.expiryDate}>{selected.expiryDate}</time></dd></div>
        <div><dt>Hạng / kiểm tra gần nhất</dt><dd>{selected.grade === 'LOAI_1' ? 'Loại 1' : selected.grade === 'LOAI_2' ? 'Loại 2' : 'Chưa phân hạng'} · {selected.lastCheckedAt ? new Date(selected.lastCheckedAt).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' }) : 'chưa kiểm tra'}</dd></div>
      </dl>
      <p className="form-hint">Phiếu kiểm tra chất lượng (lúc nhập, định kỳ, trước khi xuất) và phân hạng lô thực hiện ở mục Kiểm tra chất lượng.</p>
      <section className="lot-history-content" aria-label="Các lần thay đổi chất lượng">
        <h3 tabIndex={-1} data-autofocus>Các lần thay đổi</h3>
        <QueryState query={history}>{!history.data && !history.error ? <p role="status" className="muted">Đang tải lịch sử…</p> : !history.data?.length ? <p className="muted">Chưa có lần thay đổi chất lượng.</p> : <ol className="quality-history">{history.data.map(row => <li key={row.id}><strong>{qualityStatuses[row.previousStatus]} → {qualityStatuses[row.qualityStatus]}</strong><p>{row.reason}</p><small>{row.changedByName} · {new Date(row.changedAt).toLocaleString('vi-VN')}</small></li>)}</ol>}</QueryState>
      </section>
      {notice && <p role="status" className="notice">{notice}</p>}
      {manager && <details className="lot-quality-editor"><summary>Cập nhật chất lượng lô</summary>
        <form onSubmit={change}><fieldset className="operation-fieldset" disabled={busy}><div className="field"><label htmlFor="quality-target">Trạng thái mới</label><select id="quality-target" value={target} onChange={event => setTarget(event.target.value)}>{Object.entries(qualityStatuses).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div><div className="field"><label htmlFor="quality-reason">Lý do thay đổi *</label><textarea id="quality-reason" required maxLength={500} value={reason} onChange={event => setReason(event.target.value)} /></div><p className="form-hint">Lô cách ly/hư hỏng không được xuất. Để ghi nhận hủy hoặc hao hụt làm giảm số lượng, lập phiếu kiểm kê có lý do.</p><button className="button button-primary" disabled={target === selected.qualityStatus}>{busy ? 'Đang lưu…' : 'Lưu chất lượng'}</button></fieldset></form>
      </details>}
      {error && <p role="alert" className="error-message">{error}</p>}
      <div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} onClick={() => setSelected(null)}>Đóng chi tiết</button></div>
    </Modal>}
    {labelLot && <Suspense fallback={<p role="status">Đang chuẩn bị tem…</p>}><LotLabelDialog lots={[labelLot]} onClose={() => setLabelLot(null)} /></Suspense>}
    <section className="panel stock-results" aria-label="Danh sách lô" aria-busy={query.loading}>
      <div className="panel-heading"><h2>Các lô đã nhập</h2><button type="button" className="button button-quiet" onClick={query.refresh}>Làm mới</button></div>
      <QueryState query={query}>{!query.data?.content.length ? <div className="empty-state"><h3>Chưa có lô phù hợp</h3><p>Lô xuất hiện sau khi phiếu nhập được ghi sổ.</p></div> : <LotList lots={query.data.content} busy={busy} onInspect={row => { setSelected(row); setTarget(row.qualityStatus); setReason(''); setError(''); setNotice(''); }} onPrint={setLabelLot} />}</QueryState><Pagination data={query.data} page={page} onChange={setPage} loading={query.loading} />
    </section>
  </>;
}
