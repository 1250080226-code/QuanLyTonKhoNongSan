import { useEffect, useRef, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { createDocumentIntent } from '../api/idempotency.js';
import { useStockOptions } from './useStockOptions.js';
import { WarehouseFilter } from './StockFields.jsx';
import { allocationSignature, documentTypes, newReceipt, newIssue, receiptPayload, issuePayload, countPayload } from './operations.js';
import { ReceiptForm } from './ReceiptForm.jsx';
import { IssueForm } from './IssueForm.jsx';
import { CountForm } from './CountForm.jsx';
import { DocumentDetails } from './DocumentDetails.jsx';
import { DocumentList } from './DocumentList.jsx';
import { DocumentEditor } from './DocumentEditor.jsx';
import { Modal } from '../components/ui/Modal.jsx';
import { DocumentFilters, CountScope, emptyDocumentFilters } from './DocumentFilters.jsx';
import { FilterPanel } from '../components/FilterPanel.jsx';

export function DocumentsPage({ resource = 'receipts' }) {
  const { api } = useSession();
  const stock = useStockOptions(resource === 'issues' ? 'customers' : 'suppliers');
  const config = documentTypes[resource];
  const [page, setPage] = useState(0);
  const [reload, setReload] = useState(0);
  const [state, setState] = useState({ loading: false, data: null, error: '' });
  const [document, setDocument] = useState(null);
  const [draft, setDraft] = useState(null);
  const [confirm, setConfirm] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [filters, setFilters] = useState(emptyDocumentFilters);
  const [scope, setScope] = useState({ productId: '', locationId: '' });
  const detailTicket = useRef(0);
  const inFlight = useRef(false);
  const createIntent = useRef(createDocumentIntent());
  const snapshotIntent = useRef(createDocumentIntent());
  const editorTrigger = useRef(null);
  const closeEditor = () => { setDraft(null); requestAnimationFrame(() => editorTrigger.current?.focus()); };
  useEffect(() => { detailTicket.current++; setDocument(null); setDraft(null); setConfirm(null); setPage(0); setError(''); setFilters(emptyDocumentFilters); setScope({ productId: '', locationId: '' }); }, [stock.warehouseId]);
  useEffect(() => {
    if (!stock.warehouseId) return;
    let live = true;
    const controller = new AbortController();
    setState(current => ({ ...current, loading: true, error: '' }));
    api.get(`/${resource}`, { params: { warehouseId: stock.warehouseId, page, size: 20, ...Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== '')) }, signal: controller.signal })
      .then(({ data }) => { if (live) setState({ data, loading: false, error: '' }); })
      .catch(failure => { if (live) setState({ data: null, loading: false, error: apiMessage(failure) }); });
    return () => { live = false; controller.abort(); };
  }, [api, resource, stock.warehouseId, page, reload, filters]);
  const refresh = () => setReload(value => value + 1);
  async function open(id) {
    const ticket = ++detailTicket.current;
    setBusy(true); setError(''); setDraft(null); setConfirm(null);
    try { const { data } = await api.get(`/${resource}/${id}`); if (detailTicket.current === ticket) setDocument(data); }
    catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }
  async function save(event) {
    event.preventDefault(); if (inFlight.current || busy) return;
    inFlight.current = true;
    setBusy(true); setError(''); setNotice('');
    try {
      const body = resource === 'receipts' ? receiptPayload(draft) : resource === 'issues' ? issuePayload(draft) : countPayload(draft);
      const { data } = draft.id ? await api.patch(`/${resource}/${draft.id}`, body) : await api.post(`/${resource}`, body, createIntent.current.forPayload(body));
      setDocument({ ...data, _preview: draft._preview }); setDraft(null);
      setNotice(data.status === 'DRAFT' && !data.isCancelled ? 'Đã lưu nháp. Tồn kho chưa thay đổi.' : 'Đã tải lại phiếu được tạo trước đó. Xem tình trạng hiện tại trong chi tiết.'); refresh();
    } catch (failure) { setError(apiMessage(failure)); }
    finally { inFlight.current = false; setBusy(false); }
  }
  async function action() {
    if (inFlight.current || busy || !confirm) return;
    inFlight.current = true;
    setBusy(true); setError('');
    try {
      const { data } = await api.post(`/${resource}/${document.id}/${confirm}`, { expectedVersion: document.version });
      const changed = resource === 'issues' && document.allocationMode === 'AUTO' && document._preview && allocationSignature(document._preview) !== allocationSignature(data.lines);
      setDocument(data); setConfirm(null); setNotice(confirm === 'post' ? `Đã ghi sổ và cập nhật tồn kho.${changed ? ' Phân bổ lô đã thay đổi so với xem trước; xem các lô thực tế ở chi tiết bên dưới.' : ''}` : 'Đã hủy phiếu nháp.'); refresh();
    } catch (failure) { setError(apiMessage(failure)); setConfirm(null); }
    finally { inFlight.current = false; setBusy(false); }
  }
  async function start(event) {
    if (inFlight.current || busy || draft) return;
    editorTrigger.current = event.currentTarget;
    setError(''); setNotice(''); setDocument(null); setConfirm(null);
    if (resource !== 'stock-counts') { createIntent.current = createDocumentIntent(); setDraft(resource === 'receipts' ? newReceipt(stock.warehouseId) : newIssue(stock.warehouseId)); return; }
    inFlight.current = true;
    setBusy(true);
    try {
      const body = { warehouseId: stock.warehouseId, ...(scope.productId && { productId: scope.productId }), ...(scope.locationId && { locationId: scope.locationId }) };
      const { data } = await api.post('/stock-counts', body, snapshotIntent.current.forPayload(body));
      snapshotIntent.current = createDocumentIntent();
      setDraft(data); setNotice('Đã chụp số dư và tạo phiếu nháp. Nhập số đếm thực tế bên dưới.'); refresh();
    } catch (failure) { setError(apiMessage(failure)); }
    finally { inFlight.current = false; setBusy(false); }
  }
  const Form = resource === 'receipts' ? ReceiptForm : resource === 'issues' ? IssueForm : CountForm;
  return <>
    <div className="page-heading"><div><span className="eyebrow">NGHIỆP VỤ KHO</span><h1 tabIndex={-1}>{config.title}</h1><p className="muted">Lưu nháp để kiểm tra; quản lý ghi sổ để cập nhật tồn kho.</p></div><button className="button button-primary" disabled={stock.loading || busy || !stock.warehouseId || Boolean(draft)} onClick={start}>+ {resource === 'stock-counts' ? 'Bắt đầu kiểm kê' : `Tạo ${config.singular}`}</button></div>
    <WarehouseFilter stock={stock} disabled={busy || Boolean(draft)} />
    {resource === 'stock-counts' && !draft && <CountScope scope={scope} setScope={setScope} options={stock.options} disabled={busy || stock.loading} />}
    <FilterPanel title="Bộ lọc chứng từ" description="Tìm theo mã phiếu, đối tác, trạng thái hoặc thời gian" activeCount={Object.values(filters).filter(value => value !== '').length}><DocumentFilters key={`filters:${stock.warehouseId}`} resource={resource} value={filters} options={stock.options} disabled={busy || stock.loading} onApply={value => { setFilters(value); setPage(0); }} /></FilterPanel>
    {notice && !draft && <p className="notice" role="status">{notice}</p>}{error && !draft && <p className="error-message" role="alert">{error}</p>}
    {draft && <DocumentEditor key={`editor:${draft.id || 'new'}`} title={(draft.id ? 'Sửa ' : 'Tạo ') + config.singular} draft={draft} setDraft={setDraft} busy={busy} error={error} notice={notice} onSave={save} onClose={closeEditor}><Form key={draft.id || 'new'} draft={draft} setDraft={setDraft} options={stock.options} /></DocumentEditor>}
    {confirm && <Modal title={confirm === 'post' ? 'Xác nhận ghi sổ' : 'Xác nhận hủy phiếu'} busy={busy} onClose={() => setConfirm(null)} className="confirm-dialog">
      <p><strong>{document.code}</strong> · {document.warehouseName}</p>
      <p className="muted">{confirm === 'post' ? 'Ghi sổ sẽ cập nhật tồn kho. Phiếu đã ghi sổ được giữ để đối chiếu và không thể chỉnh sửa.' : 'Phiếu nháp sẽ được đánh dấu đã hủy, khóa chỉnh sửa/ghi sổ và giữ trong lịch sử. Tồn kho không thay đổi.'}</p>
      <div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} data-autofocus onClick={() => setConfirm(null)}>Quay lại</button><button type="button" className="button button-primary" disabled={busy} onClick={action}>{busy ? 'Đang xử lý…' : confirm === 'post' ? 'Xác nhận ghi sổ' : 'Xác nhận hủy'}</button></div>
    </Modal>}
    {document && <DocumentDetails resource={resource} document={document} busy={busy} onEdit={event => { editorTrigger.current = event.currentTarget; setDraft({ ...document }); setError(''); }} onAction={setConfirm} onClose={() => { setDocument(null); setConfirm(null); }} />}
    <section className="panel" aria-label={`Danh sách ${config.singular}`} aria-busy={state.loading}><div className="panel-heading"><h2>Danh sách {config.singular}</h2><button className="button button-quiet" onClick={refresh} disabled={busy || state.loading}>Làm mới</button></div>
      {state.loading ? <div className="loading-state" role="status">Đang tải chứng từ…</div> : state.error ? <div className="empty-state"><p className="error-message" role="alert">{state.error}</p><button className="button button-secondary" onClick={refresh}>Thử lại</button></div> : !state.data?.content.length ? <div className="empty-state"><h3>Chưa có {config.singular}</h3><p>Chọn kho và tạo chứng từ đầu tiên.</p></div> : <DocumentList rows={state.data.content} busy={busy} onOpen={open} />}
      {state.data && <div className="pagination"><span>{state.data.totalElements} phiếu</span><div className="pagination-buttons"><button className="button button-secondary" disabled={page === 0 || state.loading} onClick={() => setPage(value => value - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, state.data.totalPages)}</span><button className="button button-secondary" disabled={page + 1 >= state.data.totalPages || state.loading} onClick={() => setPage(value => value + 1)}>Trang sau</button></div></div>}
    </section>
  </>;
}
