import { useEffect, useRef } from 'react';

export function WarehouseForm({ draft, setDraft, busy, error, onSave, onCancel }) {
  const code = useRef(null);
  useEffect(() => { code.current?.focus(); }, [draft.id]);
  function change(event) {
    const { name, type, value, checked } = event.target;
    setDraft((current) => ({ ...current, [name]: type === 'checkbox' ? checked : value }));
  }
  return <section className="panel catalog-form" aria-labelledby="warehouse-form-title">
    <div className="panel-heading"><h2 id="warehouse-form-title">{draft.id ? 'Chỉnh sửa kho' : 'Thêm kho'}</h2><button className="button button-quiet" disabled={busy} onClick={onCancel}>Đóng form</button></div>
    <form className="panel-body" onSubmit={onSave} aria-busy={busy}>
      {error && <p role="alert" className="error-message">{error}</p>}
      <fieldset className="catalog-fields" disabled={busy}><legend className="sr-only">Thông tin kho</legend>
        <div className="field"><label htmlFor="warehouse-code">Mã kho *</label><input ref={code} id="warehouse-code" name="code" required maxLength={40} value={draft.code} onChange={change} /></div>
        <div className="field"><label htmlFor="warehouse-name">Tên kho *</label><input id="warehouse-name" name="name" required maxLength={150} value={draft.name} onChange={change} /></div>
        <label className="checkbox-field"><input type="checkbox" name="isActive" checked={draft.isActive} onChange={change} /> Đang hoạt động</label>
      </fieldset>
      <p className="form-hint">Kho còn tồn hàng chưa thể ngừng hoạt động. Cấp quyền cho nhân viên trong mục Quản lý người dùng.</p>
      <div className="form-actions"><button className="button button-primary" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu thông tin'}</button><button type="button" className="button button-secondary" disabled={busy} onClick={onCancel}>Hủy</button></div>
    </form>
  </section>;
}
