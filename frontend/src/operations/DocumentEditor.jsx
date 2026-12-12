import { useState } from 'react';
import { Save } from 'lucide-react';
import { Modal } from '../components/ui/Modal.jsx';
import { draftFingerprint } from './workflow.js';
import { FormError } from '../components/FormError.jsx';

export function DocumentEditor({ title, draft, setDraft, busy, error, notice, onSave, onClose, children }) {
  const [original] = useState(() => draftFingerprint(draft));
  const [discard, setDiscard] = useState(false);
  const requestClose = () => { if (draftFingerprint(draft) !== original) setDiscard(true); else onClose(); };
  return <>
    <Modal title={title} description="Kiểm tra thông tin và lưu nháp trước khi ghi sổ." busy={busy} onClose={requestClose} className="document-editor">
      {notice && <p className="notice" role="status">{notice}</p>}
      <form onSubmit={onSave} aria-busy={busy}>
        <FormError message={error} />
        <fieldset disabled={busy} className="operation-fieldset">{children}<div className="field operation-note"><label htmlFor="document-note">Ghi chú</label><textarea id="document-note" maxLength={1000} value={draft.note || ''} onChange={event => setDraft(current => ({ ...current, note: event.target.value }))} /></div></fieldset>
        <div className="editor-footer"><p>Lưu nháp chưa làm thay đổi tồn kho.</p><div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} onClick={requestClose}>Đóng form</button><button className="button button-primary" disabled={busy}><Save size={15} aria-hidden="true" />{busy ? 'Đang lưu…' : 'Lưu nháp'}</button></div></div>
      </form>
    </Modal>
    {discard && <Modal title="Bỏ thay đổi chưa lưu?" description="Thông tin bạn vừa nhập chưa được lưu vào phiếu nháp." onClose={() => setDiscard(false)} className="confirm-dialog"><div className="form-actions"><button type="button" className="button button-secondary" data-autofocus onClick={() => setDiscard(false)}>Tiếp tục chỉnh sửa</button><button type="button" className="button button-primary" onClick={onClose}>Bỏ thay đổi</button></div></Modal>}
  </>;
}
