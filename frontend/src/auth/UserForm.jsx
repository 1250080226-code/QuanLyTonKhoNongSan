import { useEffect, useRef } from 'react';
import { roleNames } from '../components/Brand.jsx';

export function UserForm({ draft, setDraft, warehouses, currentId, busy, error, onSave, onCancel }) {
  const first = useRef(null);
  useEffect(() => { first.current?.focus(); }, [draft.id]);
  function change(event) {
    const { name, value, type, checked } = event.target;
    setDraft((current) => ({ ...current, [name]: type === 'checkbox' ? checked : value }));
  }
  function toggle(name, value, checked) {
    setDraft((current) => ({ ...current, [name]: checked ? [...current[name], value] : current[name].filter((item) => item !== value) }));
  }
  return <section className="panel catalog-form" aria-labelledby="user-form-title"><div className="panel-heading"><h2 id="user-form-title">{draft.id ? 'Chỉnh sửa người dùng' : 'Thêm người dùng'}</h2><button className="button button-quiet" onClick={onCancel} disabled={busy}>Đóng form</button></div>
    <form className="panel-body" onSubmit={onSave} aria-busy={busy}>
      {error && <p className="error-message" role="alert">{error}</p>}
      <fieldset className="catalog-fields" disabled={busy}><legend className="sr-only">Thông tin tài khoản</legend>
        <div className="field"><label htmlFor="user-username">Tên đăng nhập *</label><input ref={draft.id ? undefined : first} id="user-username" name="username" required pattern="[a-zA-Z0-9._-]{3,100}" maxLength={100} autoComplete="off" disabled={Boolean(draft.id)} value={draft.username} onChange={change} /><small>Từ 3 ký tự; gồm chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang.</small></div>
        <div className="field"><label htmlFor="user-displayName">Tên hiển thị *</label><input ref={draft.id ? first : undefined} id="user-displayName" name="displayName" required maxLength={150} value={draft.displayName} onChange={change} /></div>
        {!draft.id && <div className="field"><label htmlFor="user-password">Mật khẩu ban đầu *</label><input id="user-password" name="password" type="password" autoComplete="new-password" required minLength={12} maxLength={72} value={draft.password} onChange={change} /><small>Tối thiểu 12 ký tự, tối đa 72 byte UTF-8. Người dùng có thể đổi sau khi đăng nhập.</small></div>}
        {draft.id && <label className="checkbox-field"><input type="checkbox" name="isActive" checked={draft.isActive} onChange={change} /> Đang hoạt động</label>}
      </fieldset>
      <fieldset className="choice-group" disabled={busy}><legend>Vai trò *</legend>{Object.entries(roleNames).map(([role, label]) => <label className="checkbox-field" key={role}><input type="checkbox" checked={draft.roleCodes.includes(role)} onChange={(event) => toggle('roleCodes', role, event.target.checked)} />{label}</label>)}</fieldset>
      <fieldset className="choice-group" disabled={busy}><legend>Kho được phép truy cập</legend>
        {warehouses.length === 0 && <p className="muted">Chưa có kho. Hãy tạo kho trước khi cấp quyền.</p>}
        {warehouses.map((warehouse) => <label className="checkbox-field" key={warehouse.id}><input type="checkbox" checked={draft.warehouseIds.includes(warehouse.id)} onChange={(event) => toggle('warehouseIds', warehouse.id, event.target.checked)} />{warehouse.code} · {warehouse.name}{!warehouse.isActive && ' (ngừng hoạt động)'}</label>)}
        <p className="form-hint">Quản trị viên truy cập tất cả kho. Các vai trò khác chỉ truy cập kho được chọn; bỏ chọn kho đã ngừng hoạt động trước khi lưu.</p>
      </fieldset>
      {draft.id === currentId && <p className="notice">Lưu tài khoản đang sử dụng sẽ yêu cầu bạn đăng nhập lại.</p>}
      <div className="form-actions"><button className="button button-primary" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu người dùng'}</button><button type="button" className="button button-secondary" disabled={busy} onClick={onCancel}>Hủy</button></div>
    </form></section>;
}
