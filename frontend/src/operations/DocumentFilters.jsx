import { useState } from 'react';
import { CatalogSelect } from './StockFields.jsx';
import { documentStatuses } from './operations.js';

export const emptyDocumentFilters = { search: '', status: '', fromDate: '', toDate: '', partnerId: '', cancelled: '' };
export function DocumentFilters({ value, onApply, resource, options, disabled }) {
  const [draft, setDraft] = useState(value);
  const field = (name, value) => setDraft(current => ({ ...current, [name]: value }));
  return <form className="filter-grid document-filters" onSubmit={event => { event.preventDefault(); onApply(draft); }}><fieldset className="operation-fieldset filter-grid" disabled={disabled}>
    <div className="field"><label htmlFor="document-search">Mã phiếu / tên đối tác</label><input id="document-search" maxLength={200} value={draft.search} onChange={event => field('search', event.target.value)} /></div>
    <div className="field"><label htmlFor="document-status">Trạng thái</label><select id="document-status" value={draft.status} onChange={event => field('status', event.target.value)}><option value="">Tất cả</option>{Object.entries(documentStatuses).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
    <div className="field"><label htmlFor="document-cancelled">Hiệu lực</label><select id="document-cancelled" value={draft.cancelled} onChange={event => field('cancelled', event.target.value)}><option value="">Tất cả</option><option value="false">Đang sử dụng</option><option value="true">Nháp đã hủy</option></select></div>
    <div className="field"><label htmlFor="document-from">Từ ngày tạo</label><input id="document-from" type="date" max={draft.toDate || undefined} value={draft.fromDate} onChange={event => field('fromDate', event.target.value)} /></div>
    <div className="field"><label htmlFor="document-to">Đến ngày tạo</label><input id="document-to" type="date" min={draft.fromDate || undefined} value={draft.toDate} onChange={event => field('toDate', event.target.value)} /></div>
    {resource !== 'stock-counts' && <CatalogSelect id="document-partner" label={resource === 'receipts' ? 'Nhà cung cấp' : 'Khách hàng'} optional allowInactive rows={resource === 'receipts' ? options.suppliers : options.customers} value={draft.partnerId} onChange={value => field('partnerId', value)} />}
    <div className="form-actions"><button className="button button-secondary">Áp dụng bộ lọc</button><button type="button" className="button button-quiet" onClick={() => { setDraft(emptyDocumentFilters); onApply(emptyDocumentFilters); }}>Xóa bộ lọc</button></div>
  </fieldset></form>;
}

export function CountScope({ scope, setScope, options, disabled }) {
  return <section className="panel count-scope"><div className="panel-body"><h2>Phạm vi kiểm kê mới</h2><p className="form-hint">Chọn nông sản hoặc vị trí để chia kho thành các đợt nhỏ, tối đa 1.000 dòng mỗi phiếu. Phạm vi được chụp khi bấm Bắt đầu kiểm kê.</p><fieldset className="operation-fieldset operation-grid" disabled={disabled}><CatalogSelect id="count-scope-product" label="Nông sản" optional allowInactive rows={options.products} value={scope.productId} onChange={productId => setScope(current => ({ ...current, productId }))} /><CatalogSelect id="count-scope-location" label="Vị trí" optional allowInactive rows={options.locations} value={scope.locationId} onChange={locationId => setScope(current => ({ ...current, locationId }))} /></fieldset></div></section>;
}
