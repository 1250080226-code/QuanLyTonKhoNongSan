import { rowClick } from '../components/rowClick.js';
import { useEffect, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { useApiQuery } from '../api/useApiQuery.js';
import { apiMessage } from '../api/client.js';
import { QueryState, Pagination } from '../components/QueryState.jsx';
import { Modal } from '../components/ui/Modal.jsx';
import { RecordCode } from '../components/RecordCode.jsx';
import { QualityBadge } from '../components/QualityBadge.jsx';
import { formatDecimal } from '../reports/reports.js';
import { useStockOptions } from '../operations/useStockOptions.js';
import { ProductLabel, WarehouseFilter } from '../operations/StockFields.jsx';
import { canManageStock } from '../operations/operations.js';
import { QualityCheckDialog } from './QualityCheckDialog.jsx';
import { checkResults, checkTypes, criterionLabel, failureActions, formatTime, grades, newCheck, requestStatuses, scheduleStates, scheduleTone, storageBuckets } from '../requests/requests.js';
import '../requests/requests.css';

const tabs = { schedule: 'Lịch kiểm tra định kỳ', checks: 'Phiếu kiểm tra', report: 'Báo cáo chất lượng', intervals: 'Chu kỳ theo nhóm hàng' };

export function QualityPage() {
  const { session } = useSession();
  const manager = canManageStock(session.profile);
  const stock = useStockOptions('customers');
  const [tab, setTab] = useState('schedule');
  const [checking, setChecking] = useState(null);
  const [notice, setNotice] = useState('');
  const [revision, setRevision] = useState(0);
  useEffect(() => setNotice(''), [stock.warehouseId, tab]);
  return <>
    <div className="page-heading"><div><span className="eyebrow">ĐẢM BẢO CHẤT LƯỢNG</span><h1 tabIndex={-1}>Kiểm tra chất lượng</h1>
      <p className="muted">Kiểm tra 3 điểm: lúc nhập (phân hạng loại 1/loại 2), định kỳ khi lưu kho theo nhóm hàng, và trước khi xuất theo yêu cầu khách. Quản lý kho thực hiện và kết luận.</p></div></div>
    <WarehouseFilter stock={stock} />
    <div className="quality-tabs" role="tablist" aria-label="Chức năng kiểm tra chất lượng">{Object.entries(tabs).map(([code, label]) => <button key={code} type="button" role="tab" aria-selected={tab === code} className={'button ' + (tab === code ? 'button-primary' : 'button-secondary')} onClick={() => setTab(code)}>{label}</button>)}</div>
    {notice && <p role="status" className="notice">{notice}</p>}
    {stock.warehouseId && tab === 'schedule' && <Schedule key={stock.warehouseId + ':' + revision} warehouseId={stock.warehouseId} manager={manager} onCheck={setChecking} />}
    {stock.warehouseId && tab === 'checks' && <Checks key={stock.warehouseId + ':' + revision} warehouseId={stock.warehouseId} />}
    {stock.warehouseId && tab === 'report' && <Report key={stock.warehouseId} warehouseId={stock.warehouseId} />}
    {tab === 'intervals' && <Intervals manager={manager} />}
    {checking && <QualityCheckDialog initial={checking} onClose={() => setChecking(null)} onSaved={data => { setChecking(null); setRevision(value => value + 1); setNotice(`Đã lưu phiếu ${data.code}: ${checkResults[data.result]}${data.failureAction ? ' – ' + failureActions[data.failureAction] : ''}.`); }} />}
  </>;
}

function Schedule({ warehouseId, manager, onCheck }) {
  const query = useApiQuery('/quality-checks/schedule', { warehouseId });
  const [onlyDue, setOnlyDue] = useState(false);
  const rows = (query.data || []).filter(row => !onlyDue || row.state !== 'OK');
  const overdue = (query.data || []).filter(row => ['OVERDUE', 'NEVER_OVERDUE'].includes(row.state)).length;
  const expired = (query.data || []).filter(row => row.state === 'EXPIRED').length;
  return <section className="panel" aria-label="Lịch kiểm tra định kỳ" aria-busy={query.loading}>
    <div className="panel-heading"><h2>Lô đang lưu kho</h2><label className="quality-toggle"><input type="checkbox" checked={onlyDue} onChange={event => setOnlyDue(event.target.checked)} /> Chỉ lô đến hạn / quá hạn / chưa kiểm tra</label><button type="button" className="button button-quiet" onClick={query.refresh}>Làm mới</button></div>
    {overdue > 0 && <p role="alert" className="error-message">{overdue} lô đã quá hạn kiểm tra định kỳ. Kiểm tra lại trước khi xuất; xuất theo yêu cầu khách luôn bắt buộc kiểm tra lúc xuất.</p>}
    {expired > 0 && <p role="alert" className="error-message">{expired} lô đã hết hạn nhưng còn tồn: không cần kiểm tra mà cần loại khỏi kho bằng phiếu Kiểm kê (lý do “Hết hạn”).</p>}
    <QueryState query={query}>{!rows.length ? <div className="empty-state"><h3>Không có lô cần hiển thị</h3><p>Lô xuất hiện sau khi phiếu nhập được ghi sổ và còn tồn.</p></div> :
      <div className="readable-table-wrap" role="region" aria-label="Bảng lịch kiểm tra"><table className="data-table readable-table"><thead><tr><th scope="col">Nông sản / lô</th><th scope="col">Chất lượng / hạng</th><th scope="col">Lần kiểm tra gần nhất</th><th scope="col">Hạn kiểm tra kế tiếp</th><th scope="col">Thao tác</th></tr></thead><tbody>
        {rows.map(row => <tr key={row.lotId}>
          <td><ProductLabel product={row.product} /><RecordCode value={row.batchCode} /><small>Tồn {formatDecimal(row.quantityOnHand)} · HSD {row.expiryDate}</small></td>
          <td data-label="Chất lượng / hạng"><QualityBadge status={row.qualityStatus} /><small>{grades[row.grade] || 'Chưa phân hạng'}</small></td>
          <td data-label="Lần kiểm tra gần nhất">{row.lastCheckedAt ? formatTime(row.lastCheckedAt) : 'Chưa kiểm tra'}<small>Nhập: {formatTime(row.receivedAt)}</small></td>
          <td data-label="Hạn kiểm tra kế tiếp"><span className={'expiry-tag ' + scheduleTone[row.state]}>{scheduleStates[row.state]}</span><small>{row.dueDate} · chu kỳ {row.intervalDays} ngày ({row.categoryName})</small></td>
          <td data-label="Thao tác">{row.state === 'EXPIRED' ? <small>Lập phiếu Kiểm kê, lý do “Hết hạn”</small> : manager ? <div className="lot-actions">
            {!row.lastCheckedAt && <button type="button" className="button button-secondary" onClick={() => onCheck(newCheck(row, 'NHAP'))}>Kiểm tra nhập</button>}
            <button type="button" className="button button-quiet" onClick={() => onCheck(newCheck(row, 'DINH_KY'))}>Kiểm tra định kỳ</button></div> : <small>Quản lý kho thực hiện</small>}</td>
        </tr>)}
      </tbody></table></div>}</QueryState>
  </section>;
}

function Checks({ warehouseId }) {
  const [filters, setFilters] = useState({ checkType: '', result: '' });
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState(null);
  const query = useApiQuery('/quality-checks', { warehouseId, ...filters, page, size: 20 });
  const detail = useApiQuery(selected ? `/quality-checks/${selected}` : null);
  const update = (field, value) => { setFilters(current => ({ ...current, [field]: value })); setPage(0); };
  return <section className="panel" aria-label="Phiếu kiểm tra" aria-busy={query.loading}>
    <div className="panel-heading"><h2>Phiếu kiểm tra đã lập</h2><button type="button" className="button button-quiet" onClick={query.refresh}>Làm mới</button></div>
    <div className="filter-grid">
      <div className="field"><label htmlFor="check-type">Thời điểm</label><select id="check-type" value={filters.checkType} onChange={event => update('checkType', event.target.value)}><option value="">Tất cả</option>{Object.entries(checkTypes).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
      <div className="field"><label htmlFor="check-result">Kết quả</label><select id="check-result" value={filters.result} onChange={event => update('result', event.target.value)}><option value="">Tất cả</option>{Object.entries(checkResults).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
    </div>
    <QueryState query={query}>{!query.data?.content.length ? <div className="empty-state"><h3>Chưa có phiếu kiểm tra</h3></div> :
      <div className="readable-table-wrap" role="region" aria-label="Bảng phiếu kiểm tra"><table className="data-table readable-table"><thead><tr><th scope="col">Mã phiếu</th><th scope="col">Nông sản / lô</th><th scope="col">Thời điểm</th><th scope="col">Kết quả</th><th scope="col">Người kiểm tra</th><th scope="col">Thao tác</th></tr></thead><tbody>
        {query.data.content.map(row => <tr key={row.id} {...rowClick(() => setSelected(row.id))}>
          <td><RecordCode value={row.code} /></td>
          <td data-label="Nông sản / lô"><ProductLabel product={row.product} /><RecordCode value={row.batchCode} /></td>
          <td data-label="Thời điểm">{checkTypes[row.checkType]}{row.requestCode && <small>Đơn {row.requestCode}</small>}</td>
          <td data-label="Kết quả"><span className={'expiry-tag ' + (row.result === 'DAT' ? 'is-good' : 'is-danger')}>{checkResults[row.result]}</span><small>{row.failureAction ? failureActions[row.failureAction] : grades[row.grade] || ''}</small></td>
          <td data-label="Người kiểm tra">{row.checkedByName}<small>{formatTime(row.checkedAt)}</small></td>
          <td data-label="Thao tác"><button type="button" className="button button-quiet" onClick={() => setSelected(row.id)}>Xem tiêu chí</button></td>
        </tr>)}
      </tbody></table></div>}</QueryState>
    <Pagination data={query.data} page={page} onChange={setPage} loading={query.loading} />
    {selected && <Modal title="Chi tiết phiếu kiểm tra" description={detail.data?.code || ''} onClose={() => setSelected(null)}>
      <QueryState query={detail}>{detail.data && <>
        <dl className="lot-history-summary">
          <div><dt>Lô</dt><dd>{detail.data.batchCode}</dd></div>
          <div><dt>Thời điểm</dt><dd>{checkTypes[detail.data.checkType]}</dd></div>
          <div><dt>Kết quả</dt><dd>{checkResults[detail.data.result]}{detail.data.failureAction && ' – ' + failureActions[detail.data.failureAction]}</dd></div>
          <div><dt>Hạng</dt><dd>{grades[detail.data.grade] || '—'}</dd></div>
          <div><dt>Lấy mẫu / cân lại</dt><dd>{detail.data.sampleRate ? detail.data.sampleRate + '%' : '—'} / {detail.data.weighedQuantity ? formatDecimal(detail.data.weighedQuantity) : '—'}</dd></div>
          <div><dt>Nhiệt độ / độ ẩm</dt><dd>{detail.data.temperature ?? '—'} °C / {detail.data.humidity ?? '—'} %</dd></div>
        </dl>
        <ul className="request-check-list" data-autofocus tabIndex={-1}>{detail.data.criteria.map(item => <li key={item.code}><strong>{criterionLabel[item.code]}</strong>: {item.passed ? 'Đạt' : 'Không đạt'}{item.value && ` · ${item.value}`}</li>)}</ul>
        {detail.data.note && <p className="muted">{detail.data.note}</p>}
        <p className="muted">{detail.data.checkedByName} · {formatTime(detail.data.checkedAt)}</p>
      </>}</QueryState>
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={() => setSelected(null)}>Đóng</button></div>
    </Modal>}
  </section>;
}

function Report({ warehouseId }) {
  const [range, setRange] = useState({ from: '', to: '' });
  const [applied, setApplied] = useState({});
  const query = useApiQuery('/quality-checks/summary', { warehouseId, ...applied });
  const data = query.data;
  return <section className="panel" aria-label="Báo cáo chất lượng" aria-busy={query.loading}>
    <div className="panel-heading"><h2>Báo cáo chất lượng và xuất theo khách hàng</h2></div>
    <form className="filter-grid" onSubmit={event => { event.preventDefault(); setApplied(Object.fromEntries(Object.entries(range).filter(([, value]) => value))); }}>
      <div className="field"><label htmlFor="report-from">Từ ngày</label><input id="report-from" type="date" value={range.from} onChange={event => setRange(current => ({ ...current, from: event.target.value }))} /></div>
      <div className="field"><label htmlFor="report-to">Đến ngày</label><input id="report-to" type="date" value={range.to} onChange={event => setRange(current => ({ ...current, to: event.target.value }))} /></div>
      <button className="button button-secondary">Xem báo cáo</button>
    </form>
    <QueryState query={query}>{data && <div className="panel-body">
      <p className="muted">Kỳ báo cáo: {data.from} → {data.to} (mặc định 90 ngày gần nhất).</p>
      <h3>Tỷ lệ không đạt theo mặt hàng</h3>
      {!data.byProduct.length ? <p className="muted">Chưa có phiếu kiểm tra trong kỳ.</p> : <div className="readable-table-wrap"><table className="data-table readable-table"><thead><tr><th scope="col">Nông sản</th><th scope="col">Tổng số lần / không đạt</th><th scope="col">Tỷ lệ không đạt</th><th scope="col">Không đạt khi xuất</th></tr></thead><tbody>
        {data.byProduct.map(row => <tr key={row.product.id}><td><ProductLabel product={row.product} /></td><td data-label="Tổng / không đạt" className="table-number">{row.total} / {row.failed}</td><td data-label="Tỷ lệ" className="table-number">{row.failureRate ?? '—'}%</td><td data-label="Khi xuất" className="table-number">{row.exportFailed} / {row.exportTotal}<small>{row.exportFailureRate ? row.exportFailureRate + '%' : '—'}</small></td></tr>)}
      </tbody></table></div>}
      <h3>Tỷ lệ không đạt theo thời gian lưu kho (kiểm tra định kỳ và lúc xuất)</h3>
      {!data.byStorageAge.length ? <p className="muted">Chưa có dữ liệu.</p> : <ul className="request-check-list">{data.byStorageAge.map(row => <li key={row.bucket}><strong>{storageBuckets[row.bucket]}</strong>: {row.failed}/{row.total} lần không đạt ({row.failureRate ?? '—'}%)</li>)}</ul>}
      <p className="form-hint">Tỷ lệ không đạt tăng theo thời gian lưu kho là dấu hiệu cần cải thiện bảo quản hoặc giảm lượng nhập, rút ngắn thời gian lưu.</p>
      <h3>Đơn thiếu hàng / xuất một phần</h3>
      {!data.shortages.length ? <p className="muted">Không có.</p> : <div className="readable-table-wrap"><table className="data-table readable-table"><thead><tr><th scope="col">Đơn / khách</th><th scope="col">Nông sản</th><th scope="col">Yêu cầu / duyệt / thực xuất</th></tr></thead><tbody>
        {data.shortages.map((row, index) => <tr key={index}><td><RecordCode value={row.requestCode} /><small>{row.customerName} · {requestStatuses[row.status]}</small></td><td data-label="Nông sản"><ProductLabel product={row.product} /></td><td data-label="Số lượng" className="table-number">{formatDecimal(row.requestedQuantity)} / {row.approvedQuantity ? formatDecimal(row.approvedQuantity) : '—'} / {row.issuedQuantity ? formatDecimal(row.issuedQuantity) : '—'}</td></tr>)}
      </tbody></table></div>}
      <h3>Xuất kho theo khách hàng</h3>
      {!data.issuedByCustomer.length ? <p className="muted">Chưa có đơn đã xuất trong kỳ.</p> : <div className="readable-table-wrap"><table className="data-table readable-table"><thead><tr><th scope="col">Khách hàng</th><th scope="col">Nông sản</th><th scope="col">Số đơn</th><th scope="col">Thực xuất</th></tr></thead><tbody>
        {data.issuedByCustomer.map((row, index) => <tr key={index}><td><strong>{row.customerName}</strong><small>{row.customerCode}</small></td><td data-label="Nông sản"><ProductLabel product={row.product} /></td><td data-label="Số đơn" className="table-number">{row.requestCount}</td><td data-label="Thực xuất" className="table-number">{formatDecimal(row.issuedQuantity)} {row.product.unitCode}</td></tr>)}
      </tbody></table></div>}
    </div>}</QueryState>
  </section>;
}

function Intervals({ manager }) {
  const { api } = useSession();
  const query = useApiQuery('/quality-checks/intervals');
  const [values, setValues] = useState({});
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState({ text: '', error: false });
  async function save(row) {
    setBusy(true); setMessage({ text: '', error: false });
    try { await api.patch(`/quality-checks/intervals/${row.categoryId}`, { days: Number(values[row.categoryId] ?? row.intervalDays) }); query.refresh(); setMessage({ text: `Đã cập nhật chu kỳ kiểm tra của ${row.name}.`, error: false }); }
    catch (failure) { setMessage({ text: apiMessage(failure), error: true }); }
    finally { setBusy(false); }
  }
  return <section className="panel" aria-label="Chu kỳ kiểm tra theo nhóm hàng" aria-busy={query.loading}>
    <div className="panel-heading"><h2>Chu kỳ kiểm tra định kỳ theo nhóm hàng</h2></div>
    <p className="form-hint">Ví dụ: rau quả tươi 1 ngày, trái cây 2–3 ngày, hạt khô/gạo 7 ngày. Lô quá chu kỳ chưa kiểm tra được cảnh báo ở lịch kiểm tra.</p>
    {message.text && <p role={message.error ? 'alert' : 'status'} className={message.error ? 'error-message' : 'notice'}>{message.text}</p>}
    <QueryState query={query}>{query.data && <div className="readable-table-wrap"><table className="data-table readable-table"><thead><tr><th scope="col">Nhóm hàng</th><th scope="col">Chu kỳ (ngày)</th>{manager && <th scope="col">Thao tác</th>}</tr></thead><tbody>
      {query.data.map(row => <tr key={row.categoryId}><td><strong>{row.name}</strong><small>{row.code}{row.isActive === false && ' · ngừng hoạt động'}</small></td>
        <td data-label="Chu kỳ (ngày)">{manager ? <input aria-label={'Chu kỳ ' + row.name} type="number" min={1} max={365} value={values[row.categoryId] ?? row.intervalDays} onChange={event => setValues(current => ({ ...current, [row.categoryId]: event.target.value }))} /> : row.intervalDays}</td>
        {manager && <td data-label="Thao tác"><button type="button" className="button button-secondary" disabled={busy} onClick={() => save(row)}>Lưu</button></td>}</tr>)}
    </tbody></table></div>}</QueryState>
  </section>;
}
