import { useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { Modal } from '../components/ui/Modal.jsx';
import { RecordCode } from '../components/RecordCode.jsx';
import { ProductLabel } from '../operations/StockFields.jsx';
import { checkPassed, checkPayload, checkTypes, criteria, failureActions, grades } from '../requests/requests.js';

/** Phiếu kiểm tra chất lượng một lô: nhập kết quả theo tiêu chí, hệ thống kết luận Đạt / Không đạt. */
export function QualityCheckDialog({ initial, lockType = false, onClose, onSaved }) {
  const { api } = useSession();
  const [draft, setDraft] = useState(initial);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const passed = checkPassed(draft);
  const set = (field, value) => setDraft(current => ({ ...current, [field]: value }));
  const setCriterion = (index, field, value) => setDraft(current => ({ ...current, criteria: current.criteria.map((row, position) => position === index ? { ...row, [field]: value } : row) }));
  async function submit(event) {
    event.preventDefault(); setBusy(true); setError('');
    try { const { data } = await api.post('/quality-checks', checkPayload(draft)); onSaved(data); }
    catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }
  return <Modal title="Phiếu kiểm tra chất lượng" description={'Lô ' + draft.batchCode} busy={busy} onClose={onClose} className="quality-check-dialog">
    <form onSubmit={submit}><fieldset className="operation-fieldset" disabled={busy}>
      {draft.product && <ProductLabel product={draft.product} />}
      <div className="quality-form-grid">
        <div className="field"><label htmlFor="qc-type">Thời điểm kiểm tra *</label>
          <select id="qc-type" value={draft.checkType} disabled={lockType} onChange={event => set('checkType', event.target.value)}>
            {Object.entries(checkTypes).filter(([code]) => code !== 'XUAT' || draft.requestId).map(([code, label]) => <option key={code} value={code}>{label}</option>)}
          </select></div>
        {draft.checkType === 'XUAT' && <div className="field"><span className="field-label">Yêu cầu xuất</span><RecordCode value={draft.requestCode || draft.requestId} /></div>}
        <div className="field"><label htmlFor="qc-sample">Tỷ lệ lấy mẫu (% số thùng)</label><input id="qc-sample" inputMode="decimal" maxLength={6} value={draft.sampleRate} onChange={event => set('sampleRate', event.target.value)} /><small>Lấy ngẫu nhiên 5–10%; hàng giá trị cao/khách khó tính thì tăng.</small></div>
        <div className="field"><label htmlFor="qc-weight">Khối lượng cân lại</label><input id="qc-weight" inputMode="decimal" maxLength={20} value={draft.weighedQuantity} onChange={event => set('weighedQuantity', event.target.value)} /><small>Nông sản hao hụt do mất nước.</small></div>
        <div className="field"><label htmlFor="qc-temperature">Nhiệt độ (°C)</label><input id="qc-temperature" inputMode="decimal" maxLength={6} value={draft.temperature} onChange={event => set('temperature', event.target.value)} /></div>
        <div className="field"><label htmlFor="qc-humidity">Độ ẩm (%)</label><input id="qc-humidity" inputMode="decimal" maxLength={6} value={draft.humidity} onChange={event => set('humidity', event.target.value)} /></div>
      </div>
      <div className="quality-quick-actions"><button type="button" className="button button-secondary" onClick={() => setDraft(current => ({ ...current, criteria: current.criteria.map(row => ({ ...row, passed: true })) }))}>✓ Tất cả đạt</button><small>Chọn “Không đạt” ở tiêu chí có vấn đề và ghi nhận xét.</small></div>
      <div className="readable-table-wrap" role="region" aria-label="Kết quả theo tiêu chí"><table className="data-table readable-table quality-criteria-table"><thead><tr><th scope="col">Tiêu chí</th><th scope="col">Giá trị đo / nhận xét</th><th scope="col">Kết quả</th></tr></thead><tbody>
        {draft.criteria.map((row, index) => { const meta = criteria[index]; return <tr key={row.code} className={row.passed ? '' : 'quality-row-failed'}>
          <td><strong>{meta.label}</strong><small>{meta.group}</small></td>
          <td data-label="Giá trị đo / nhận xét"><input aria-label={'Giá trị ' + meta.label} maxLength={200} value={row.value} onChange={event => setCriterion(index, 'value', event.target.value)} /></td>
          <td data-label="Kết quả"><select aria-label={'Kết quả ' + meta.label} value={row.passed ? 'DAT' : 'KHONG_DAT'} onChange={event => setCriterion(index, 'passed', event.target.value === 'DAT')}><option value="DAT">Đạt</option><option value="KHONG_DAT">Không đạt</option></select></td>
        </tr>; })}
      </tbody></table></div>
      <p role="status" className={passed ? 'notice' : 'error-message'}>Kết luận: <strong>{passed ? 'ĐẠT' : 'KHÔNG ĐẠT'}</strong>{passed ? ' (mọi tiêu chí đạt).' : ' (có tiêu chí không đạt) — chọn cách xử lý lô.'}</p>
      <div className="quality-form-grid">
        {passed ? <div className="field"><label htmlFor="qc-grade">Kết luận hạng{draft.checkType === 'NHAP' && ' *'}</label><select id="qc-grade" required={draft.checkType === 'NHAP'} value={draft.grade} onChange={event => set('grade', event.target.value)}><option value="">{draft.checkType === 'NHAP' ? 'Chọn hạng' : 'Giữ hạng hiện tại'}</option>{Object.entries(grades).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
          : <div className="field"><label htmlFor="qc-action">Xử lý lô không đạt *</label><select id="qc-action" required value={draft.failureAction} onChange={event => set('failureAction', event.target.value)}><option value="">Chọn cách xử lý</option>{Object.entries(failureActions).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select>
            <small>Hủy chỉ đổi trạng thái lô sang Hư hỏng; lập phiếu kiểm kê lý do “Hư hỏng” để trừ tồn (phiếu xuất hủy).</small></div>}
        <div className="field quality-note"><label htmlFor="qc-note">Ghi chú</label><textarea id="qc-note" maxLength={1000} rows={2} value={draft.note} onChange={event => set('note', event.target.value)} /></div>
      </div>
      {error && <p role="alert" className="error-message">{error}</p>}
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={onClose}>Đóng</button><button className="button button-primary">{busy ? 'Đang lưu…' : 'Lưu phiếu kiểm tra'}</button></div>
    </fieldset></form>
  </Modal>;
}
