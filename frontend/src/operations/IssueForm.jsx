import { useCallback, useEffect, useRef, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { CatalogSelect, ProductSelect, NumberField } from './StockFields.jsx';
import { issuePayload, newIssueLine } from './operations.js';
import { FefoSuggestion } from './FefoSuggestion.jsx';

export function IssueForm({ draft, setDraft, options }) {
  const { api, session } = useSession();
  const manager = session.profile.roleCodes.some(role => ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER'].includes(role));
  const [preview, setPreview] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const request = useRef(0);
  const controller = useRef(null);
  const payload = useRef(null);
  payload.current = issuePayload(draft);
  const key = JSON.stringify({ warehouseId: draft.warehouseId, customerId: draft.customerId, mode: draft.allocationMode, lines: draft.lines.map(line => [line.productId, line.quantity]) });
  const valid = Boolean(draft.customerId && draft.lines.length && draft.lines.every(line => line.productId && /^[0-9]+([.][0-9]{1,3})?$/.test(line.quantity) && Number(line.quantity) > 0));
  const suggest = useCallback(async () => {
    const ticket = ++request.current;
    controller.current?.abort();
    controller.current = new AbortController();
    setBusy(true); setError('');
    try {
      const { data } = await api.post('/issues/fefo-preview', payload.current, { signal: controller.current.signal });
      if (ticket !== request.current) return;
      setPreview(data);
      setDraft(current => current ? { ...current, _preview: data.lines } : current);
    } catch (failure) { if (ticket === request.current) setError(apiMessage(failure)); }
    finally { if (ticket === request.current) setBusy(false); }
  }, [api, setDraft]);
  useEffect(() => {
    request.current++; controller.current?.abort(); setPreview(null); setError(''); setBusy(false);
    if (!valid) return;
    const timer = setTimeout(suggest, 450);
    return () => clearTimeout(timer);
  }, [key, valid, suggest]);
  useEffect(() => () => { request.current++; controller.current?.abort(); }, []);
  const change = (index, field, value) => {
    request.current++; setPreview(null);
    setDraft(current => ({ ...current, _preview: null, lines: current.lines.map((line, at) => at === index ? { ...line, [field]: value, allocations: [] } : line) }));
  };
  function allocate(index, candidate, quantity) {
    setDraft(current => ({ ...current, lines: current.lines.map((line, at) => at === index ? { ...line, allocations: [
      ...(line.allocations || []).filter(row => row.lotId !== candidate.lotId || row.locationId !== candidate.locationId),
      ...(quantity ? [{ ...candidate, quantity }] : []),
    ] } : line) }));
  }
  return <>
    <CatalogSelect id="issue-customer" label="Khách hàng" rows={options.customers} value={draft.customerId} onChange={customerId => setDraft(current => ({ ...current, customerId }))} />
    <div className="field"><label htmlFor="issue-mode">Cách chọn lô</label><select id="issue-mode" value={draft.allocationMode} onChange={event => setDraft(current => ({ ...current, allocationMode: event.target.value }))}><option value="AUTO">Tự động theo FEFO/FIFO của sản phẩm</option>{manager && <option value="MANUAL">Chọn lô thủ công</option>}</select></div>
    {draft.allocationMode === 'MANUAL' && <div className="field"><label htmlFor="issue-manual-reason">Lý do chọn lô thủ công *</label><textarea id="issue-manual-reason" maxLength={500} required value={draft.manualReason || ''} onChange={event => setDraft(current => ({ ...current, manualReason: event.target.value }))} /></div>}
    {draft.lines.map((line, index) => {
      const result = preview?.lines.find(row => row.productId === line.productId);
      const product = options.products.find(row => row.id === line.productId);
      const candidates = result?.candidates || line.allocations || [];
      return <fieldset key={index} className="operation-line">
        <legend>Dòng xuất {index + 1}</legend>
        <div className="operation-grid"><ProductSelect id={'issue-product-' + index} value={line.productId} products={options.products} onChange={value => change(index, 'productId', value)} /><NumberField id={'issue-quantity-' + index} label="Số lượng xuất" value={line.quantity} onChange={value => change(index, 'quantity', value)} /></div>
        {draft.allocationMode === 'AUTO' && result && <FefoSuggestion result={result} businessDate={preview.businessDate} strategy={product?.issueStrategy} unit={product?.unitCode || ''} />}
        {draft.allocationMode === 'MANUAL' && <><p className="form-hint">Chọn lượng từ các lô có thể xuất. Tổng phân bổ phải bằng số lượng yêu cầu.</p>{result && <p className={result.sufficient ? 'form-hint' : 'error-message'} role="status">Tồn đủ điều kiện: {result.availableQuantity}.</p>}{candidates.map((candidate, at) => {
          const selected = line.allocations?.find(row => row.lotId === candidate.lotId && row.locationId === candidate.locationId);
          const stale = selected && selected.balanceVersion !== candidate.balanceVersion;
          return <div className="field manual-allocation" key={candidate.lotId + ':' + candidate.locationId}>
            <label htmlFor={'allocation-' + index + '-' + at}>{candidate.batchCode} · {candidate.locationCode} · HSD {candidate.expiryDate}{result && ' · Có ' + candidate.quantity}</label>
            <input id={'allocation-' + index + '-' + at} inputMode="decimal" maxLength={20} pattern="[0-9]+([.][0-9]{1,3})?" value={selected?.quantity || ''} aria-invalid={stale || undefined} onChange={event => allocate(index, candidate, event.target.value)} />
            {stale && <small className="text-warning">Phân bổ đã cũ. Nhập lại số lượng để xác nhận theo số dư mới.</small>}
          </div>;
        })}</>}
        {draft.lines.length > 1 && <button type="button" className="button button-quiet" disabled={busy} onClick={() => setDraft(current => ({ ...current, _preview: null, lines: current.lines.filter((_, at) => at !== index) }))}>Bỏ dòng {index + 1}</button>}
      </fieldset>;
    })}
    <div className="form-actions"><button type="button" className="button button-secondary" disabled={draft.lines.length >= 100 || busy} onClick={() => setDraft(current => ({ ...current, _preview: null, lines: [...current.lines, newIssueLine()] }))}>+ Thêm dòng xuất</button><button type="button" className="button button-secondary" disabled={busy || !valid} onClick={suggest}>{busy ? 'Đang tính phân bổ…' : 'Xem lô có thể xuất'}</button></div>
    <p className="form-hint" role="status">{busy ? 'Đang đề xuất các lô phù hợp…' : 'Chọn khách hàng, nông sản và số lượng để tự động nhận đề xuất. Xem trước không giữ hàng.'}</p>
    {error && <p className="error-message" role="alert">{error}</p>}
  </>;
}
