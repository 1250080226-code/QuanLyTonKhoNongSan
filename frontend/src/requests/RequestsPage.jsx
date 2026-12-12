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
import { CatalogSelect, ProductLabel, WarehouseFilter } from '../operations/StockFields.jsx';
import { canManageStock } from '../operations/operations.js';
import { QualityCheckDialog } from '../quality/QualityCheckDialog.jsx';
import { approvalPayload, checkResults, checkTypes, defaultApproval, formatMoney, formatTime, grades, isPartialApproval, newCheck, newRequest, newRequestLine, normalizeMoney, paymentMethods, paymentPayload, paymentStatuses, requestPayload, requestStatuses, requestStatusTone, requirementText, trimDecimal } from './requests.js';
import './requests.css';

const StatusTag = ({ status }) => <span className={'expiry-tag ' + (requestStatusTone[status] || '')}>{requestStatuses[status] || status}</span>;
const STEPS = [['CHO_DUYET', 'Chờ duyệt'], ['DA_DUYET', 'Đã duyệt · giữ hàng'], ['DANG_SOAN', 'Soạn hàng · kiểm tra'], ['DA_XUAT', 'Đã xuất'], ['HOAN_TAT', 'Hoàn tất']];
const NEXT_STEP = { CHO_DUYET: 'Quản lý duyệt (hoặc từ chối) dựa trên tồn khả dụng.', DA_DUYET: 'Lập phiếu xuất nháp để soạn hàng.', DANG_SOAN: 'Kiểm tra chất lượng từng lô rồi xác nhận xuất.', DA_XUAT: 'Xác nhận thanh toán (nếu có) và hoàn tất khi khách nhận hàng.', HOAN_TAT: 'Đơn đã hoàn tất. Xem truy xuất nguồn gốc bên dưới.' };
function RequestStepper({ status }) {
  if (['TU_CHOI', 'DA_HUY'].includes(status)) return <p className="request-closed" role="status">{status === 'TU_CHOI' ? 'Đơn đã bị từ chối.' : 'Đơn đã hủy.'}</p>;
  const current = STEPS.findIndex(([code]) => code === status);
  return <div className="request-stepper-wrap"><ol className="request-stepper" aria-label="Tiến trình đơn">{STEPS.map(([code, label], index) => <li key={code} className={index < current ? 'is-done' : index === current ? 'is-current' : ''} aria-current={index === current ? 'step' : undefined}><span>{index < current ? '✓' : index + 1}</span>{label}</li>)}</ol>
    <p className="form-hint"><strong>Bước tiếp theo:</strong> {NEXT_STEP[status]}</p></div>;
}
const PaymentTag = ({ request }) => <span className={'expiry-tag ' + (request.paymentStatus === 'DA_TT' ? 'is-good' : 'is-near')}>{paymentStatuses[request.paymentStatus] || '—'}</span>;

export function RequestsPage() {
  const stock = useStockOptions('customers');
  const [filters, setFilters] = useState({ status: '', search: '' });
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const [selected, setSelected] = useState(null);
  const [notice, setNotice] = useState('');
  const query = useApiQuery(stock.warehouseId ? '/issue-requests' : null, { warehouseId: stock.warehouseId, ...filters, page, size: 20 });
  useEffect(() => { setPage(0); setSelected(null); setNotice(''); }, [stock.warehouseId]);
  const update = (field, value) => { setFilters(current => ({ ...current, [field]: value })); setPage(0); };
  return <>
    <div className="page-heading"><div><span className="eyebrow">XUẤT KHO THEO ĐƠN</span><h1 tabIndex={-1}>Yêu cầu xuất của khách hàng</h1>
      <p className="muted">Ghi nhận đơn và yêu cầu chất lượng của khách → duyệt theo tồn khả dụng (có giữ hàng) → soạn hàng FEFO → kiểm tra chất lượng trước khi xuất → ghi sổ → hoàn tất.</p></div>
      <button type="button" className="button button-primary" disabled={!stock.warehouseId || stock.loading} onClick={() => setCreating(true)}>Tạo yêu cầu</button></div>
    <WarehouseFilter stock={stock} />
    <form className="filter-grid" onSubmit={event => { event.preventDefault(); update('search', search); }}>
      <div className="field"><label htmlFor="request-search">Tìm mã đơn / khách hàng</label><input id="request-search" maxLength={200} value={search} onChange={event => setSearch(event.target.value)} /></div>
      <div className="field"><label htmlFor="request-status">Trạng thái</label><select id="request-status" value={filters.status} onChange={event => update('status', event.target.value)}><option value="">Tất cả</option>{Object.entries(requestStatuses).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
      <button className="button button-secondary">Tìm kiếm</button>
    </form>
    {notice && <p role="status" className="notice">{notice}</p>}
    <section className="panel" aria-label="Danh sách yêu cầu xuất" aria-busy={query.loading}>
      <div className="panel-heading"><h2>Các yêu cầu</h2><button type="button" className="button button-quiet" onClick={query.refresh}>Làm mới</button></div>
      <QueryState query={query}>{!query.data?.content.length ? <div className="empty-state"><h3>Chưa có yêu cầu</h3><p>Chọn “Tạo yêu cầu” để ghi nhận đơn của khách hàng.</p></div> :
        <div className="readable-table-wrap" role="region" aria-label="Bảng yêu cầu xuất"><table className="data-table readable-table"><thead><tr><th scope="col">Mã đơn</th><th scope="col">Khách hàng</th><th scope="col">Ngày muốn nhận</th><th scope="col">Trạng thái</th><th scope="col">Thanh toán</th><th scope="col">Người lập</th><th scope="col">Thao tác</th></tr></thead><tbody>
          {query.data.content.map(row => <tr key={row.id} {...rowClick(() => setSelected(row.id))}>
            <td><RecordCode value={row.code} /><small>{row.lineCount} mặt hàng</small></td>
            <td data-label="Khách hàng"><strong>{row.customerName}</strong><small>{row.customerCode}</small></td>
            <td data-label="Ngày muốn nhận"><time dateTime={row.desiredDate}>{row.desiredDate}</time></td>
            <td data-label="Trạng thái"><StatusTag status={row.status} />{row.shortage && <small className="request-shortage">Thiếu hàng / xuất một phần</small>}</td>
            <td data-label="Thanh toán">{['TU_CHOI', 'DA_HUY'].includes(row.status) ? '—' : <><PaymentTag request={row} />{row.paymentAmount && <small>{formatMoney(row.paymentAmount)}</small>}</>}</td>
            <td data-label="Người lập">{row.createdByName}<small>{formatTime(row.createdAt)}</small></td>
            <td data-label="Thao tác"><button type="button" className="button button-quiet" onClick={() => setSelected(row.id)} aria-label={'Xem yêu cầu ' + row.code}>Xem / xử lý →</button></td>
          </tr>)}
        </tbody></table></div>}</QueryState>
      <Pagination data={query.data} page={page} onChange={setPage} loading={query.loading} />
    </section>
    {creating && <RequestForm stock={stock} onClose={() => setCreating(false)} onSaved={data => { setCreating(false); query.refresh(); setNotice(`Đã tạo yêu cầu ${data.code}. Chờ quản lý duyệt.`); setSelected(data.id); }} />}
    {selected && <RequestDetail id={selected} onClose={() => setSelected(null)} onChanged={query.refresh} />}
  </>;
}

function RequestForm({ stock, onClose, onSaved }) {
  const { api } = useSession();
  const [draft, setDraft] = useState(() => newRequest(stock.warehouseId));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const setLine = (index, field, value) => setDraft(current => ({ ...current, lines: current.lines.map((line, position) => position === index ? { ...line, [field]: value } : line) }));
  async function submit(event) {
    event.preventDefault(); setBusy(true); setError('');
    try { const { data } = await api.post('/issue-requests', requestPayload(draft)); onSaved(data); }
    catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }
  return <Modal title="Tạo yêu cầu xuất" description="Nhập đơn thay khách hàng; tồn kho chưa bị trừ cho đến khi phiếu xuất được ghi sổ." busy={busy} onClose={onClose} className="request-dialog">
    <form onSubmit={submit}><fieldset className="operation-fieldset" disabled={busy}>
      <div className="quality-form-grid">
        <CatalogSelect id="request-customer" label="Khách hàng" rows={stock.options.customers} value={draft.customerId} onChange={value => setDraft(current => ({ ...current, customerId: value }))} />
        <div className="field"><label htmlFor="request-date">Ngày muốn nhận *</label><input id="request-date" type="date" required value={draft.desiredDate} onChange={event => setDraft(current => ({ ...current, desiredDate: event.target.value }))} /></div>
        <div className="field"><label htmlFor="request-address">Địa chỉ giao</label><input id="request-address" maxLength={300} value={draft.deliveryAddress} onChange={event => setDraft(current => ({ ...current, deliveryAddress: event.target.value }))} /></div>
        <div className="field"><label htmlFor="request-note">Ghi chú</label><input id="request-note" maxLength={1000} value={draft.note} onChange={event => setDraft(current => ({ ...current, note: event.target.value }))} /></div>
      </div>
      <h3>Nông sản và yêu cầu chất lượng</h3>
      {draft.lines.map((line, index) => <fieldset className="request-line" key={index}><legend>Mặt hàng {index + 1}</legend>
        <div className="quality-form-grid">
          <CatalogSelect id={`request-product-${index}`} label="Nông sản" rows={stock.options.products} value={line.productId} onChange={value => setLine(index, 'productId', value)} />
          <div className="field"><label htmlFor={`request-quantity-${index}`}>Số lượng *</label><input id={`request-quantity-${index}`} required inputMode="decimal" maxLength={20} pattern="[0-9]+([.][0-9]{1,3})?" value={line.quantity} onChange={event => setLine(index, 'quantity', event.target.value)} /></div>
          <div className="field"><label htmlFor={`request-grade-${index}`}>Hạng yêu cầu</label><select id={`request-grade-${index}`} value={line.grade} onChange={event => setLine(index, 'grade', event.target.value)}><option value="">Không yêu cầu</option>{Object.entries(grades).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
          <div className="field"><label htmlFor={`request-shelf-${index}`}>Hạn dùng còn tối thiểu (ngày)</label><input id={`request-shelf-${index}`} type="number" min={0} max={3650} value={line.minShelfLifeDays} onChange={event => setLine(index, 'minShelfLifeDays', event.target.value)} /></div>
          <div className="field"><label htmlFor={`request-ripe-${index}`}>Độ chín</label><input id={`request-ripe-${index}`} maxLength={100} placeholder="VD: chín 70%" value={line.ripeness} onChange={event => setLine(index, 'ripeness', event.target.value)} /></div>
          <div className="field"><label htmlFor={`request-pack-${index}`}>Quy cách đóng gói</label><input id={`request-pack-${index}`} maxLength={200} placeholder="VD: thùng carton 10 kg" value={line.packaging} onChange={event => setLine(index, 'packaging', event.target.value)} /></div>
          <div className="field quality-note"><label htmlFor={`request-other-${index}`}>Yêu cầu khác</label><input id={`request-other-${index}`} maxLength={500} placeholder="VD: kích cỡ đồng đều, không trầy" value={line.otherRequirements} onChange={event => setLine(index, 'otherRequirements', event.target.value)} /></div>
        </div>
        {draft.lines.length > 1 && <button type="button" className="button button-quiet" onClick={() => setDraft(current => ({ ...current, lines: current.lines.filter((_, position) => position !== index) }))}>Bỏ mặt hàng này</button>}
      </fieldset>)}
      <button type="button" className="button button-secondary" onClick={() => setDraft(current => ({ ...current, lines: [...current.lines, newRequestLine()] }))}>Thêm mặt hàng</button>
      <p className="form-hint">Chỉ lô có trạng thái Đạt, đúng hạng và còn đủ hạn dùng mới được tính vào tồn khả dụng và gợi ý xuất.</p>
      {error && <p role="alert" className="error-message">{error}</p>}
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={onClose}>Đóng</button><button className="button button-primary">{busy ? 'Đang lưu…' : 'Gửi yêu cầu'}</button></div>
    </fieldset></form>
  </Modal>;
}

function RequestDetail({ id, onClose, onChanged }) {
  const { api, session } = useSession();
  const manager = canManageStock(session.profile);
  const query = useApiQuery(`/issue-requests/${id}`);
  const request = query.data;
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [approved, setApproved] = useState({});
  const [approvalNote, setApprovalNote] = useState('');
  const [reason, setReason] = useState('');
  const [mode, setMode] = useState('AUTO');
  const [manualReason, setManualReason] = useState('');
  const [manual, setManual] = useState({});
  const [checking, setChecking] = useState(null);
  const [payment, setPayment] = useState({ amount: '', method: 'CHUYEN_KHOAN', note: '' });
  const [confirmPayment, setConfirmPayment] = useState(false);
  const [confirmPost, setConfirmPost] = useState(false);
  useEffect(() => { if (request) { setApproved(defaultApproval(request)); setManual({}); } }, [request]);
  async function run(action, message) {
    setBusy(true); setError(''); setNotice('');
    try { await action(); setNotice(message); query.refresh(); onChanged(); }
    catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }
  const approve = () => run(() => api.post(`/issue-requests/${id}/approve`, approvalPayload(request, approved, approvalNote)), 'Đã duyệt và tạm giữ số lượng cho đơn.');
  const reject = () => run(() => api.post(`/issue-requests/${id}/reject`, { expectedVersion: request.version, reason }), 'Đã từ chối yêu cầu.');
  const cancel = () => run(() => api.post(`/issue-requests/${id}/cancel`, { expectedVersion: request.version, reason }), 'Đã hủy yêu cầu; phần giữ hàng được trả lại.');
  const pay = () => run(async () => { await api.post(`/issue-requests/${id}/payment`, paymentPayload(request, payment)); setConfirmPayment(false); }, 'Đã xác nhận khách thanh toán.');
  const complete = () => run(() => api.post(`/issue-requests/${id}/complete`, { expectedVersion: request.version }), 'Đã xác nhận khách nhận hàng. Đơn hoàn tất.');
  const createIssue = () => run(() => api.post(`/issue-requests/${id}/issue`, {
    expectedVersion: request.version, allocationMode: mode, manualReason: mode === 'MANUAL' ? manualReason : null,
    ...(mode === 'MANUAL' && { lines: request.lines.filter(line => Number(line.approvedQuantity) > 0).map(line => ({ productId: line.productId, quantity: trimDecimal(line.approvedQuantity),
      allocations: (line.availability?.suggestions || []).filter(lot => Number(manual[lot.lotId + ':' + lot.locationId] || 0) > 0).map(lot => ({ lotId: lot.lotId, locationId: lot.locationId, quantity: manual[lot.lotId + ':' + lot.locationId], balanceVersion: lot.balanceVersion })) })) }),
  }), 'Đã lập phiếu xuất nháp. Kiểm tra chất lượng từng lô trong danh sách soạn hàng rồi ghi sổ.');
  const issueAction = action => run(async () => {
    const issueId = request.pickList.issueId;
    const { data } = await api.get(`/issues/${issueId}`);
    await api.post(`/issues/${issueId}/${action}`, { expectedVersion: data.version });
  }, action === 'post' ? 'Đã ghi sổ phiếu xuất và trừ tồn kho.' : 'Đã hủy phiếu xuất nháp; đơn quay về Đã duyệt, hàng vẫn được giữ.');
  const allChecked = request?.pickList && !request.pickList.shortages.length && request.pickList.lots.length && request.pickList.lots.every(lot => lot.exportCheckPassed && lot.stillEligible);
  return <Modal title={request ? 'Yêu cầu ' + request.code : 'Yêu cầu xuất'} description={request ? `${request.customerName} · nhận ngày ${request.desiredDate}` : ''} busy={busy} onClose={onClose} className="request-dialog">
    <QueryState query={query}>{request && <>
      <RequestStepper status={request.status} />
      <dl className="lot-history-summary">
        <div><dt>Trạng thái</dt><dd><StatusTag status={request.status} /></dd></div>
        <div><dt>Người lập</dt><dd>{request.createdByName}<small> {formatTime(request.createdAt)}</small></dd></div>
        {request.approvedByName && <div><dt>Người duyệt</dt><dd>{request.approvedByName}<small> {formatTime(request.approvedAt)}</small></dd></div>}
        {request.deliveryAddress && <div><dt>Địa chỉ giao</dt><dd>{request.deliveryAddress}</dd></div>}
      </dl>
      {request.note && <p className="muted">Ghi chú: {request.note}</p>}
      {request.approvalNote && <p className="form-hint">Ghi chú duyệt: {request.approvalNote}</p>}
      {request.rejectReason && <p className="error-message">Lý do từ chối: {request.rejectReason}</p>}
      {request.cancelReason && <p className="error-message">Lý do hủy: {request.cancelReason}</p>}

      <h3 tabIndex={-1} data-autofocus>Nông sản yêu cầu</h3>
      <div className="readable-table-wrap" role="region" aria-label="Dòng yêu cầu"><table className="data-table readable-table"><thead><tr><th scope="col">Nông sản</th><th scope="col">Yêu cầu chất lượng</th><th scope="col">Yêu cầu / duyệt / thực xuất</th>{request.lines.some(line => line.availability) && <th scope="col">Tồn khả dụng</th>}</tr></thead><tbody>
        {request.lines.map(line => <tr key={line.id}>
          <td><ProductLabel product={line.product} /></td>
          <td data-label="Yêu cầu chất lượng">{requirementText(line)}</td>
          <td data-label="Yêu cầu / duyệt / thực xuất" className="table-number"><strong>{formatDecimal(line.requestedQuantity)}</strong><small>Duyệt: {line.approvedQuantity == null ? '—' : formatDecimal(line.approvedQuantity)} · Xuất: {line.issuedQuantity == null ? '—' : formatDecimal(line.issuedQuantity)}</small></td>
          {line.availability && <td data-label="Tồn khả dụng" className="table-number"><strong>{formatDecimal(line.availability.freeQuantity)}</strong>
            <small>Đúng yêu cầu: {formatDecimal(line.availability.matchingQuantity)} · Giữ cho đơn khác: {formatDecimal(line.availability.heldByOthers)}</small>
            {Number(line.availability.excludedByRequirements) > 0 && <small>Loại do không đúng hạng/hạn dùng: {formatDecimal(line.availability.excludedByRequirements)}</small>}
            {Number(line.availability.ungradedQuantity) > 0 && <small className="request-shortage">Trong đó {formatDecimal(line.availability.ungradedQuantity)} chưa phân hạng – làm “Kiểm tra nhập” ở mục Kiểm tra chất lượng để tính vào.</small>}
            {request.canApprove && <input aria-label={'Số lượng duyệt ' + line.product.name} className="request-approve-input" inputMode="decimal" maxLength={20} value={approved[line.id] ?? ''} onChange={event => setApproved(current => ({ ...current, [line.id]: event.target.value }))} />}
          </td>}
        </tr>)}
      </tbody></table></div>

      {request.lines.some(line => line.availability?.suggestions?.length) && <details className="request-suggestions" open={request.status === 'DA_DUYET'}><summary>Lô gợi ý theo FEFO (chỉ lô Đạt và đúng yêu cầu khách)</summary>
        {request.lines.map(line => !!line.availability?.suggestions?.length && <div key={line.id}><h4>{line.product.name}</h4><ul className="request-lot-list">{line.availability.suggestions.map(lot => <li key={lot.lotId + ':' + lot.locationId}>
          <RecordCode value={lot.batchCode} /><span>{lot.locationCode} · HSD {lot.expiryDate} · {grades[lot.grade] || 'Chưa phân hạng'} · còn {formatDecimal(lot.quantity)}</span>
          <small>{lot.lastCheck ? `KT gần nhất: ${checkTypes[lot.lastCheck.type]} – ${checkResults[lot.lastCheck.result]} (${formatTime(lot.lastCheck.checkedAt)})` : 'Chưa có phiếu kiểm tra'}</small>
          {request.canCreateIssue && mode === 'MANUAL' && <input aria-label={'Lấy từ lô ' + lot.batchCode} className="request-approve-input" inputMode="decimal" maxLength={20} value={manual[lot.lotId + ':' + lot.locationId] ?? ''} onChange={event => setManual(current => ({ ...current, [lot.lotId + ':' + lot.locationId]: event.target.value }))} />}
        </li>)}</ul></div>)}
      </details>}

      {request.canApprove && <section className="request-action"><h3>Duyệt yêu cầu</h3>
        {isPartialApproval(request, approved) && <div className="field"><label htmlFor="approval-note">Ghi chú xuất một phần (khách đồng ý) *</label><input id="approval-note" maxLength={500} value={approvalNote} onChange={event => setApprovalNote(event.target.value)} /></div>}
        <p className="form-hint">Không đủ hàng: duyệt một phần (ghi chú khách đồng ý), để Chờ duyệt đến khi nhập thêm, hoặc từ chối có lý do.</p>
        <div className="form-actions"><button type="button" className="button button-primary" disabled={busy} onClick={approve}>Duyệt và giữ hàng</button></div></section>}

      {request.canCreateIssue && <section className="request-action"><h3>Soạn hàng – lập phiếu xuất từ yêu cầu</h3>
        <div className="field"><label htmlFor="issue-mode">Chọn lô</label><select id="issue-mode" value={mode} onChange={event => setMode(event.target.value)}><option value="AUTO">Tự động theo FEFO và yêu cầu khách</option>{manager && <option value="MANUAL">Đổi lô thủ công (nhập số lượng ở danh sách lô gợi ý)</option>}</select></div>
        {mode === 'MANUAL' && <div className="field"><label htmlFor="issue-manual-reason">Lý do đổi lô *</label><input id="issue-manual-reason" maxLength={500} value={manualReason} onChange={event => setManualReason(event.target.value)} /></div>}
        <div className="form-actions"><button type="button" className="button button-primary" disabled={busy} onClick={createIssue}>Lập phiếu xuất nháp</button></div></section>}

      {request.pickList && <section className="request-action"><h3>Danh sách soạn hàng · <RecordCode value={request.pickList.issueCode} /></h3>
        {request.pickList.shortages.map(item => <p key={item.productId} role="alert" className="error-message">{item.product.name}: thiếu hàng đạt yêu cầu (cần {formatDecimal(item.requested)}, còn {formatDecimal(item.available)}). Báo khách để xuất một phần hoặc giao trễ: hủy phiếu nháp này, hủy/lập lại đơn với số lượng phù hợp.</p>)}
        <ul className="request-lot-list">{request.pickList.lots.map(lot => <li key={lot.lotId + ':' + lot.locationId}>
          <RecordCode value={lot.batchCode} /><span>{lot.product.name} · {lot.locationCode} · HSD {lot.expiryDate} · {grades[lot.grade] || 'Chưa phân hạng'} · lấy {formatDecimal(lot.quantity)}</span>
          {!lot.stillEligible ? <small className="error-message">Lô không còn đủ điều kiện – hủy phiếu và lập lại.</small> : lot.exportCheckPassed ? <QualityBadge status="AVAILABLE" /> : <small className="request-shortage">Cần kiểm tra trước khi xuất</small>}
          {request.canCheckQuality && lot.stillEligible && !lot.exportCheckPassed && <button type="button" className="button button-secondary" disabled={busy} onClick={() => setChecking({ ...newCheck({ lotId: lot.lotId, lotVersion: '', batchCode: lot.batchCode, product: lot.product }, 'XUAT', request.id), requestCode: request.code })}>Kiểm tra xuất</button>}
        </li>)}</ul>
        <p className="form-hint">Kiểm tra trên mẫu: cảm quan, hạn dùng so với yêu cầu, đúng hạng/quy cách, cân lại khối lượng, bao bì/nhãn. Lô không đạt sẽ bị hạ cấp/cách ly/hủy và hệ thống tự chọn lô thay thế.</p>
        <div className="form-actions">{manager && <button type="button" className="button button-primary" disabled={busy || !allChecked} onClick={() => setConfirmPost(true)}>Xác nhận xuất (ghi sổ, trừ tồn)</button>}<button type="button" className="button button-quiet" disabled={busy} onClick={() => issueAction('cancel')}>Hủy phiếu nháp</button></div>
        {manager && !allChecked && <p className="form-hint">Nút xác nhận xuất chỉ bật khi mọi lô đã có phiếu kiểm tra lúc xuất đạt.</p>}
      </section>}

      {request.trace && <section className="request-action"><h3>Truy xuất nguồn gốc</h3>
        <div className="readable-table-wrap" role="region" aria-label="Truy xuất nguồn gốc"><table className="data-table readable-table"><thead><tr><th scope="col">Lô đã giao</th><th scope="col">Phiếu xuất / nhập</th><th scope="col">Nhà cung cấp</th><th scope="col">Các lần kiểm tra</th></tr></thead><tbody>
          {request.trace.map((item, index) => <tr key={index}>
            <td><RecordCode value={item.batchCode} /><small>{item.product.name} · {formatDecimal(item.quantity)} {item.product.unitCode} · {grades[item.grade] || 'Chưa phân hạng'}</small></td>
            <td data-label="Phiếu xuất / nhập"><RecordCode value={item.issueCode} /><small>Nhập: {item.receiptCode} ({formatTime(item.receivedAt)})</small></td>
            <td data-label="Nhà cung cấp">{item.supplierName}<small>{item.supplierCode}{item.supplierLotCode && ` · lô NCC ${item.supplierLotCode}`}</small></td>
            <td data-label="Các lần kiểm tra"><ul className="request-check-list">{item.checks.map(check => <li key={check.id}>{checkTypes[check.type]}: <strong>{checkResults[check.result]}</strong> · {check.checkedByName} · {formatTime(check.checkedAt)}</li>)}</ul></td>
          </tr>)}
        </tbody></table></div></section>}

      {request.issues.length > 0 && <p className="muted">Phiếu xuất liên quan: {request.issues.map(issue => `${issue.code} (${issue.isCancelled ? 'nháp đã hủy' : issue.status === 'POSTED' ? 'đã ghi sổ bởi ' + issue.postedByName : 'nháp'})`).join(', ')}</p>}

      {(request.canApprove || request.canCancel) && <section className="request-action"><h3>{request.canApprove ? 'Từ chối hoặc hủy' : 'Hủy yêu cầu'}</h3>
        <div className="field"><label htmlFor="request-reason">Lý do *</label><input id="request-reason" maxLength={500} value={reason} onChange={event => setReason(event.target.value)} /></div>
        <div className="form-actions">{request.canApprove && <button type="button" className="button button-secondary" disabled={busy || !reason.trim()} onClick={reject}>Từ chối</button>}{request.canCancel && <button type="button" className="button button-quiet" disabled={busy || !reason.trim()} onClick={cancel}>Hủy yêu cầu</button>}</div></section>}
      {!['CHO_DUYET', 'TU_CHOI', 'DA_HUY'].includes(request.status) && <section className="request-action" aria-labelledby="payment-heading"><h3 id="payment-heading">Thanh toán <PaymentTag request={request} /></h3>
        {request.paymentStatus === 'DA_TT' ? <dl className="lot-history-summary">
          <div><dt>Số tiền</dt><dd>{formatMoney(request.paymentAmount)}</dd></div>
          <div><dt>Hình thức</dt><dd>{paymentMethods[request.paymentMethod]}</dd></div>
          <div><dt>Người xác nhận</dt><dd>{request.paymentConfirmedByName}<small> {formatTime(request.paidAt)}</small></dd></div>
          {request.paymentNote && <div><dt>Mã giao dịch / ghi chú</dt><dd>{request.paymentNote}</dd></div>}
        </dl> : request.canConfirmPayment ? <>
          <div className="quality-form-grid">
            <div className="field"><label htmlFor="payment-amount">Số tiền khách đã trả (₫) *</label><input id="payment-amount" inputMode="decimal" maxLength={24} placeholder="VD: 1.250.000" value={payment.amount} onChange={event => setPayment(current => ({ ...current, amount: event.target.value }))} />
              {payment.amount && (normalizeMoney(payment.amount) ? <small>= {formatMoney(normalizeMoney(payment.amount))}</small> : <small className="error-message">Số tiền không hợp lệ.</small>)}</div>
            <div className="field"><label htmlFor="payment-method">Hình thức *</label><select id="payment-method" value={payment.method} onChange={event => setPayment(current => ({ ...current, method: event.target.value }))}>{Object.entries(paymentMethods).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
            <div className="field quality-note"><label htmlFor="payment-note">Mã giao dịch / ghi chú</label><input id="payment-note" maxLength={300} placeholder="VD: số UNC, người nộp tiền" value={payment.note} onChange={event => setPayment(current => ({ ...current, note: event.target.value }))} /></div>
          </div>
          <p className="form-hint">Web không quản lý giá bán; nhập số tiền thực nhận theo hóa đơn/thỏa thuận. Mỗi đơn xác nhận một lần và không hoàn tác; đơn đã thanh toán không hủy được.</p>
          <div className="form-actions"><button type="button" className="button button-primary" disabled={busy || !normalizeMoney(payment.amount) || Number(normalizeMoney(payment.amount)) <= 0} onClick={() => setConfirmPayment(true)}>Xác nhận đã thanh toán</button></div>
        </> : <p className="muted">Chưa thanh toán. Quản lý kho hoặc quản trị viên xác nhận khi nhận được tiền.</p>}
      </section>}
      {confirmPost && request.pickList && <Modal title="Xác nhận ghi sổ phiếu xuất" busy={busy} onClose={() => setConfirmPost(false)} className="confirm-dialog">
        <p><strong>{request.pickList.issueCode}</strong> · đơn {request.code} · {request.customerName}</p>
        <ul className="request-check-list">{request.pickList.lots.map(lot => <li key={lot.lotId + ':' + lot.locationId}>{lot.product.name}: lấy <strong>{formatDecimal(lot.quantity)} {lot.product.unitCode}</strong> từ lô {lot.batchCode.slice(0, 14)}… ({lot.locationCode}, HSD {lot.expiryDate})</li>)}</ul>
        <p className="muted">Ghi sổ sẽ trừ tồn kho ngay và không thể sửa hoặc hủy.</p>
        <div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} data-autofocus onClick={() => setConfirmPost(false)}>Quay lại</button><button type="button" className="button button-primary" disabled={busy} onClick={() => { setConfirmPost(false); issueAction('post'); }}>{busy ? 'Đang xử lý…' : 'Xác nhận ghi sổ'}</button></div>
      </Modal>}
      {confirmPayment && <Modal title="Xác nhận thanh toán" busy={busy} onClose={() => setConfirmPayment(false)} className="confirm-dialog">
        <p><strong>{request.code}</strong> · {request.customerName}</p>
        <p>Khách đã trả <strong>{formatMoney(normalizeMoney(payment.amount))}</strong> bằng {paymentMethods[payment.method].toLowerCase()}{payment.note.trim() && ` (${payment.note.trim()})`}.</p>
        <p className="muted">Sau khi xác nhận không sửa được và đơn không thể hủy.</p>
        <div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} data-autofocus onClick={() => setConfirmPayment(false)}>Quay lại</button><button type="button" className="button button-primary" disabled={busy} onClick={pay}>{busy ? 'Đang lưu…' : 'Xác nhận'}</button></div>
      </Modal>}
      {request.canComplete && request.paymentStatus !== 'DA_TT' && <p className="form-hint">Lưu ý: đơn chưa được xác nhận thanh toán.</p>}
      {request.canComplete && <div className="form-actions"><button type="button" className="button button-primary" disabled={busy} onClick={complete}>Khách đã nhận hàng – hoàn tất</button></div>}
      {notice && <p role="status" className="notice">{notice}</p>}
      {error && <p role="alert" className="error-message">{error}</p>}
    </>}</QueryState>
    <div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} onClick={onClose}>Đóng</button></div>
    {checking && <LotVersionedCheck draft={checking} onClose={() => setChecking(null)} onSaved={data => { setChecking(null); setNotice(`Đã lưu phiếu ${data.code}: ${checkResults[data.result]}.`); query.refresh(); onChanged(); }} />}
  </Modal>;
}

/** Lấy phiên bản lô mới nhất trước khi mở phiếu kiểm tra (tránh ghi đè thay đổi đồng thời). */
function LotVersionedCheck({ draft, onClose, onSaved }) {
  const lot = useApiQuery(`/lots/${draft.lotId}`);
  if (!lot.data) return <QueryState query={lot}><p role="status">Đang tải lô…</p></QueryState>;
  return <QualityCheckDialog initial={{ ...draft, lotVersion: lot.data.version }} lockType onClose={onClose} onSaved={onSaved} />;
}
