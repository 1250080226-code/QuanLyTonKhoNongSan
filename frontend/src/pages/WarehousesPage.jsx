import { useEffect, useRef, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { WarehouseForm } from '../catalog/WarehouseForm.jsx';

export function WarehousesPage() {
  const { api, session } = useSession();
  const [page, setPage] = useState(0);
  const [reload, setReload] = useState(0);
  const [state, setState] = useState({ loading: true, data: null, error: '' });
  const admin = session.profile.roleCodes.includes('ROLE_ADMIN');
  const [includeInactive, setIncludeInactive] = useState(false);
  const [draft, setDraft] = useState(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [notice, setNotice] = useState('');
  const addButton = useRef(null);
  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    setState((current) => ({ ...current, loading: true, error: '' }));
    api.get('/warehouses', { params: { page, size: 20, includeInactive }, signal: controller.signal })
      .then(({ data }) => { if (live) setState({ loading: false, data, error: '' }); })
      .catch((failure) => { if (live) setState({ loading: false, data: null, error: apiMessage(failure) }); });
    // Ignore a response from an earlier page/session and abort its request.
    return () => { live = false; controller.abort(); };
  }, [api, page, reload, includeInactive]);

  function closeForm() { setDraft(null); setFormError(''); requestAnimationFrame(() => addButton.current?.focus()); }
  async function save(event) {
    event.preventDefault(); setSaving(true); setFormError('');
    const body = { code: draft.code, name: draft.name, isActive: draft.isActive, ...(draft.id && { expectedVersion: draft.version }) };
    try {
      if (draft.id) await api.patch(`/warehouses/${draft.id}`, body);
      else await api.post('/warehouses', body);
      closeForm(); setNotice('Đã lưu thông tin kho.'); setReload((value) => value + 1);
    } catch (failure) { setFormError(apiMessage(failure)); }
    finally { setSaving(false); }
  }

  const rows = state.data?.content || [];
  return <>
    <div className="page-heading">
      <div><span className="eyebrow">KHÔNG GIAN LÀM VIỆC</span><h1 tabIndex={-1}>Kho được cấp</h1>
        <p className="muted">Xin chào {session.profile.displayName}. Đây là các kho bạn có quyền truy cập.</p></div>
      <div className="form-actions heading-actions">{admin && <button ref={addButton} className="button button-primary" disabled={saving} onClick={() => { setDraft({ code: '', name: '', isActive: true }); setFormError(''); }}>+ Thêm kho</button>}<button className="button button-secondary" disabled={state.loading} onClick={() => setReload(reload + 1)}>Làm mới</button></div>
    </div>
    {notice && <p className="notice" role="status">{notice}</p>}
    {draft && <WarehouseForm draft={draft} setDraft={setDraft} busy={saving} error={formError} onSave={save} onCancel={closeForm} />}
    {admin && <label className="checkbox-field"><input type="checkbox" checked={includeInactive} onChange={(event) => { setIncludeInactive(event.target.checked); setPage(0); }} />Hiển thị cả kho ngừng hoạt động</label>}
    <section className="panel" aria-labelledby="warehouse-list-title" aria-busy={state.loading}>
      <div className="panel-heading"><h2 id="warehouse-list-title">Danh sách kho</h2>
        {!state.loading && state.data && <span className="count-badge">{state.data.totalElements} kho</span>}</div>
      {state.loading ? <div className="loading-state" role="status">Đang tải danh sách kho…<div className="skeleton-line" /><div className="skeleton-line" /></div>
        : state.error ? <div className="empty-state"><p className="error-message" role="alert">{state.error}</p><button className="button button-secondary" onClick={() => setReload(reload + 1)}>Thử lại</button></div>
          : rows.length === 0 ? <div className="empty-state" role="status"><div className="empty-symbol" aria-hidden="true">▦</div><h3>Chưa có kho để hiển thị</h3><p>Liên hệ quản trị viên để thiết lập kho hoặc kiểm tra quyền truy cập của bạn.</p></div>
            : <div className="warehouse-list">{rows.map((warehouse) => <article className="warehouse-row" key={warehouse.id}>
              <span className="warehouse-icon" aria-hidden="true">▦</span><div><span className="warehouse-code">{warehouse.code}</span><h3>{warehouse.name}</h3></div>
              <span className={`status-pill${warehouse.isActive ? '' : ' status-inactive'}`}>{warehouse.isActive ? 'Đang hoạt động' : 'Ngừng hoạt động'}</span>
              {admin && <button className="button button-quiet" disabled={saving} aria-label={`Sửa kho ${warehouse.code}`} onClick={() => { setDraft({ ...warehouse }); setFormError(''); }}>Chỉnh sửa</button>}
            </article>)}</div>}
      {!state.loading && state.data?.totalPages > 1 && <div className="pagination"><button className="button button-secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Trang trước</button><span>Trang {page + 1} / {state.data.totalPages}</span><button className="button button-secondary" disabled={page + 1 >= state.data.totalPages} onClick={() => setPage(page + 1)}>Trang sau</button></div>}
    </section>
    <p className="page-footnote">Danh sách được hiển thị theo quyền truy cập hiện tại của tài khoản.</p>
  </>;
}
