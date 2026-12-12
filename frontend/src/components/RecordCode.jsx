import { useId, useRef, useState } from 'react';
import { Check, Copy, Maximize2 } from 'lucide-react';
import { Modal } from './ui/Modal.jsx';
import { compactRecordCode } from './recordCode.js';

export function RecordCode({ value, label = 'Mã lô' }) {
  const [open, setOpen] = useState(false);
  const [copied, setCopied] = useState(false);
  const [message, setMessage] = useState('');
  const field = useRef(null);
  const fieldId = useId();
  if (value === null || value === undefined || value === '') return <span className="muted">—</span>;
  const full = String(value);
  const compact = compactRecordCode(full);
  const characters = [...compact];
  async function copy() {
    try {
      if (!navigator.clipboard?.writeText) throw new Error('Clipboard unavailable');
      await navigator.clipboard.writeText(full);
      setCopied(true); setMessage('Đã sao chép mã đầy đủ.');
    } catch {
      field.current?.focus(); field.current?.select();
      setMessage('Mã đã được chọn. Nhấn Ctrl+C hoặc dùng Sao chép trên thiết bị.');
    }
  }
  return <>
    <button type="button" className="record-code" title={full} aria-label={`Xem ${label.toLowerCase()} đầy đủ: ${full}`} onClick={() => { setOpen(true); setCopied(false); setMessage(''); }}>
      <code>{compact === full ? compact : <><span className="record-code-prefix">{characters.slice(0, -9).join('')}</span><span className="record-code-suffix">{characters.slice(-9).join('')}</span></>}</code><Maximize2 size={12} aria-hidden="true" />
    </button>
    {open && <Modal title={`${label} đầy đủ`} onClose={() => setOpen(false)} className="record-code-dialog">
      <label className="record-code-label" htmlFor={fieldId}>{label}</label>
      <textarea ref={field} id={fieldId} className="record-code-full" value={full} readOnly rows={3} spellCheck={false} onFocus={event => event.currentTarget.select()} />
      <div className="form-actions"><button type="button" className="button button-primary" onClick={copy}>{copied ? <Check size={16} aria-hidden="true" /> : <Copy size={16} aria-hidden="true" />}{copied ? 'Đã sao chép' : 'Sao chép mã'}</button><button type="button" className="button button-secondary" onClick={() => setOpen(false)}>Đóng</button></div>
      <p className="form-hint" role="status">{message || 'Đây là mã gốc, được giữ nguyên khi tra cứu, in tem và xuất file.'}</p>
    </Modal>}
  </>;
}
