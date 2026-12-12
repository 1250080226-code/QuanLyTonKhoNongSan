import { useState } from 'react';
import { CatalogSelect } from '../operations/StockFields.jsx';
import { countReasons, qualityStatuses } from '../operations/operations.js';
import { emptyReportFilters } from './reports.js';

export function ReportFilters({ mode, options, onApply, disabled, initial = emptyReportFilters }) {
  const [draft, setDraft] = useState(initial);
  const change = (key, value) => setDraft(current => ({ ...current, [key]: value }));
  const period = ['period', 'losses', 'dashboard'].includes(mode);
  return <form onSubmit={event => { event.preventDefault(); onApply(draft); }}><fieldset disabled={disabled} className="operation-fieldset filter-grid">
    {mode !== 'dashboard' && <CatalogSelect id="report-product" label="Nông sản" optional allowInactive rows={options.products} value={draft.productId} onChange={value => change('productId', value)} />}
    {!['dashboard', 'low-stock'].includes(mode) && <CatalogSelect id="report-location" label="Vị trí" optional allowInactive rows={options.locations} value={draft.locationId} onChange={value => change('locationId', value)} />}
    {period && <><div className="field"><label htmlFor="report-from">Từ ngày</label><input id="report-from" type="date" max={draft.toDate || undefined} value={draft.fromDate} onChange={event => change('fromDate', event.target.value)} /><small>Để trống: từ đầu tháng của ngày kết thúc.</small></div><div className="field"><label htmlFor="report-to">Đến ngày</label><input id="report-to" type="date" min={draft.fromDate || undefined} value={draft.toDate} onChange={event => change('toDate', event.target.value)} /><small>Để trống: hôm nay. Mỗi kỳ tối đa 366 ngày.</small></div></>}
    {['inventory', 'expiry'].includes(mode) && <div className="field"><label htmlFor="report-quality">Chất lượng</label><select id="report-quality" value={draft.qualityStatus} onChange={event => change('qualityStatus', event.target.value)}><option value="">Tất cả</option>{Object.entries(qualityStatuses).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>}
    {mode === 'expiry' && <><div className="field"><label htmlFor="report-days">Hạn còn dưới</label><select id="report-days" value={draft.withinDays} onChange={event => change('withinDays', event.target.value)}>{[7, 15, 30].map(days => <option value={days} key={days}>{days} ngày</option>)}</select></div><label className="checkbox-field"><input type="checkbox" checked={draft.includeExpired} onChange={event => change('includeExpired', event.target.checked)} /> Kèm hàng đã hết hạn</label></>}
    {mode === 'losses' && <div className="field"><label htmlFor="report-reason">Lý do</label><select id="report-reason" value={draft.reasonCode} onChange={event => change('reasonCode', event.target.value)}><option value="">Tất cả lý do</option>{Object.entries(countReasons).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>}
    <div className="form-actions"><button className="button button-secondary">Xem báo cáo</button><button type="button" className="button button-quiet" onClick={() => { setDraft(emptyReportFilters); onApply(emptyReportFilters); }}>Đặt lại</button></div>
  </fieldset></form>;
}
