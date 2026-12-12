import { useEffect, useRef, useState } from 'react';
import { Navigate } from 'react-router-dom';
import { useSession } from '../auth/SessionContext.jsx';
import { UserForm } from '../auth/UserForm.jsx';
import { apiMessage } from '../api/client.js';
import { loadOptions } from '../catalog/catalogs.js';
import { roleNames } from '../components/Brand.jsx';

export function UsersPage() {
  const { session } = useSession();
  return session.profile.roleCodes.includes('ROLE_ADMIN') ? <UsersContent /> : <Navigate to="/" replace />;
}

function UsersContent() {
  const { api, session, clearSession } = useSession();
  const [page, setPage] = useState(0);
  const [reload, setReload] = useState(0);
  const [state, setState] = useState({ loading: true, data: null, error: '' });
  const [warehouses, setWarehouses] = useState(null);
  const [draft, setDraft] = useState(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [notice, setNotice] = useState('');
  const addButton = useRef(null);
  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    setState((current) => ({ ...current, loading: true, error: '' }));
    Promise.all([api.get('/users', { params: { page, size: 20 }, signal: controller.signal }), loadOptions(api, 'warehouses', { includeInactive: true }, controller.signal)])
      .then(([{ data }, found]) => { if (live) { setState({ loading: false, data, error: '' }); setWarehouses(found); } })
      .catch((failure) => { if (live) setState({ loading: false, data: null, error: apiMessage(failure) }); });
    return () => { live = false; controller.abort(); };
  }, [api, page, reload]);
  function openForm(row) {
    setFormError(''); setNotice('');
    setDraft(row ? { ...row } : { username: '', displayName: '', password: '', roleCodes: ['ROLE_STAFF'], warehouseIds: [] });
  }
  function closeForm() { setDraft(null); setFormError(''); requestAnimationFrame(() => addButton.current?.focus()); }
  async function save(event) {
    event.preventDefault(); setFormError('');
    if (draft.roleCodes.length === 0) { setFormError('Chọn ít nhất một vai trò.'); return; }
    setSaving(true);
    try {
      const common = { displayName: draft.displayName, roleCodes: draft.roleCodes, warehouseIds: draft.warehouseIds };
      if (draft.id) await api.patch(`/users/${draft.id}`, { ...common, expectedVersion: draft.version, isActive: draft.isActive });
      else await api.post('/users', { ...common, username: draft.username, password: draft.password });
      if (draft.id === session.profile.id) { clearSession('Tài khoản đã cập nhật. Vui lòng đăng nhập lại.'); return; }
      closeForm(); setNotice('Đã lưu người dùng. Thay đổi quyền sẽ yêu cầu tài khoản đó đăng nhập lại.'); setReload((value) => value + 1);
    } catch (failure) { setFormError(apiMessage(failure)); }
    finally { setSaving(false); }
  }
  const warehouseName = (id) => warehouses?.find((warehouse) => warehouse.id === id)?.code || `#${id}`;
  return <>
    <div className="page-heading"><div><span className="eyebrow">QUẢN TRỊ HỆ THỐNG</span><h1 tabIndex={-1}>Quản lý người dùng</h1><p className="muted">Thiết lập tài khoản, vai trò và phạm vi truy cập kho.</p></div><button ref={addButton} className="button button-primary" disabled={!warehouses || saving} onClick={() => openForm(null)}>+ Thêm người dùng</button></div>
    {notice && <p className="notice" role="status">{notice}</p>}
    {draft && <UserForm draft={draft} setDraft={setDraft} warehouses={warehouses || []} currentId={session.profile.id} busy={saving} error={formError} onSave={save} onCancel={closeForm} />}
    <section className="panel" aria-label="Danh sách người dùng" aria-busy={state.loading}><div className="panel-heading"><h2>Người dùng hệ thống</h2><button className="button button-quiet" disabled={state.loading} onClick={() => setReload((value) => value + 1)}>Làm mới</button></div>
      {state.loading ? <div className="loading-state" role="status">Đang tải người dùng…<div className="skeleton-line" /></div>
        : state.error ? <div className="empty-state"><p className="error-message" role="alert">{state.error}</p><button className="button button-secondary" onClick={() => setReload((value) => value + 1)}>Thử lại</button></div>
          : !state.data?.content.length ? <div className="empty-state" role="status"><h2>Chưa có người dùng</h2><p>Thêm tài khoản để cấp quyền làm việc.</p></div>
            : <div className="table-scroll" tabIndex={0} role="region" aria-label="Bảng người dùng, có thể cuộn ngang"><table className="data-table"><thead><tr><th scope="col">Tài khoản</th><th scope="col">Họ tên</th><th scope="col">Vai trò</th><th scope="col">Kho</th><th scope="col">Trạng thái</th><th scope="col">Thao tác</th></tr></thead><tbody>{state.data.content.map((row) => <tr key={row.id}><td className="code-cell">{row.username}</td><td>{row.displayName}</td><td>{row.roleCodes.map((role) => roleNames[role] || role).join(', ')}</td><td>{row.roleCodes.includes('ROLE_ADMIN') ? 'Tất cả kho' : row.warehouseIds.map(warehouseName).join(', ') || 'Chưa được cấp kho'}</td><td><span className={`status-pill${row.isActive ? '' : ' status-inactive'}`}>{row.isActive ? 'Đang hoạt động' : 'Đã khóa'}</span></td><td><button className="button button-quiet" disabled={saving} aria-label={`Sửa người dùng ${row.username}`} onClick={() => openForm(row)}>Chỉnh sửa</button></td></tr>)}</tbody></table></div>}
      {state.data && !state.loading && <div className="pagination"><span>{state.data.totalElements} người dùng</span><div className="pagination-buttons"><button className="button button-secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, state.data.totalPages)}</span><button className="button button-secondary" disabled={page + 1 >= state.data.totalPages} onClick={() => setPage((value) => value + 1)}>Trang sau</button></div></div>}
    </section>
  </>;
}
