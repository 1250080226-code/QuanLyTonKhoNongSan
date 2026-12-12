import { formatDecimal } from '../reports/reports.js';
import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { CatalogForm } from '../catalog/CatalogForm.jsx';
import { ProductImage } from '../catalog/ProductImage.jsx';
import { WarehouseLocationMap } from '../catalog/WarehouseLocationMap.jsx';
import { CategorySymbol } from '../catalog/CategorySymbol.jsx';
import { LayoutList, Map } from 'lucide-react';
import { ProductSeason } from '../catalog/ProductSeason.jsx';
import { useVietnamMonth } from '../catalog/useVietnamMonth.js';
import { catalogs, canEditCatalog, catalogPayload, loadOptions, newCatalogRow } from '../catalog/catalogs.js';

export function CatalogPage({ resource }) {
  const calendar = useVietnamMonth();
  const [urlParams] = useSearchParams();
  const urlSearch = (urlParams.get('search') || '').slice(0, 200);
  const { api, session } = useSession();
  const config = catalogs[resource];
  const editor = canEditCatalog(session.profile);
  const [page, setPage] = useState(0);
  const [searchText, setSearchText] = useState(urlSearch);
  const [search, setSearch] = useState(urlSearch);
  const [active, setActive] = useState('');
  const [warehouseId, setWarehouseId] = useState('');
  const [locationView, setLocationView] = useState('map');
  const [reload, setReload] = useState(0);
  const [options, setOptions] = useState({});
  const [optionsReady, setOptionsReady] = useState(false);
  const [optionsError, setOptionsError] = useState('');
  const [state, setState] = useState({ loading: true, data: null, error: '' });
  const [draft, setDraft] = useState(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [notice, setNotice] = useState('');
  const addButton = useRef(null);
  useEffect(() => { setSearchText(urlSearch); setSearch(urlSearch); setPage(0); }, [urlSearch]);

  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    const resources = resource === 'products' ? ['categories', 'units'] : resource === 'locations' ? ['warehouses'] : [];
    setOptionsReady(false); setOptionsError('');
    Promise.all(resources.map(async (key) => [key, await loadOptions(api, key, {}, controller.signal)]))
      .then((entries) => {
        if (!live) return;
        const found = Object.fromEntries(entries);
        setOptions(found);
        if (resource === 'locations') setWarehouseId((current) => current || found.warehouses[0]?.id || '');
        setOptionsReady(true);
      }).catch((failure) => { if (live) setOptionsError(apiMessage(failure)); });
    return () => { live = false; controller.abort(); };
  }, [api, resource, reload]);

  useEffect(() => {
    if (resource === 'locations' && (!warehouseId || locationView === 'map')) { setState({ loading: false, data: null, error: '' }); return; }
    let live = true;
    const controller = new AbortController();
    setState((current) => ({ ...current, loading: true, error: '' }));
    api.get(`/${resource}`, { params: { page, size: 20, search, ...(active && { active }), ...(resource === 'locations' && { warehouseId }) }, signal: controller.signal })
      .then(({ data }) => { if (live) setState({ loading: false, data, error: '' }); })
      .catch((failure) => { if (live) setState({ loading: false, data: null, error: apiMessage(failure) }); });
    return () => { live = false; controller.abort(); };
  }, [api, resource, page, search, active, warehouseId, reload, locationView]);

  function openForm(row) {
    setFormError(''); setNotice('');
    setDraft(row ? { ...row } : newCatalogRow(resource, warehouseId));
  }
  function closeForm() { setDraft(null); setFormError(''); requestAnimationFrame(() => addButton.current?.focus()); }
  async function save(event) {
    event.preventDefault(); setSaving(true); setFormError('');
    try {
      const body = catalogPayload(resource, draft);
      if (resource === 'products' && body.seasonMode === 'MONTHLY' && !body.seasonMonths?.length) {
        setFormError('Hãy chọn ít nhất một tháng vào mùa.');
        return;
      }
      if (draft.id) await api.patch(`/${resource}/${draft.id}`, body);
      else await api.post(`/${resource}`, body);
      setNotice(`Đã lưu ${config.singular} thành công.`); closeForm(); setReload((value) => value + 1);
    } catch (failure) { setFormError(apiMessage(failure)); }
    finally { setSaving(false); }
  }
  const rows = state.data?.content || [];
  const product = resource === 'products';
  const partner = ['suppliers', 'customers'].includes(resource);
  const location = resource === 'locations';
  const unitName = (id) => options.units?.find((unit) => unit.id === id)?.code || `#${id}`;
  return <>
    <div className="page-heading"><div><span className="eyebrow">DANH MỤC KHO</span><h1 tabIndex={-1}>{config.title}</h1><p className="muted">{config.description}</p></div>
      {editor && <button ref={addButton} className="button button-primary" disabled={!optionsReady || saving || (location && !warehouseId)} onClick={() => openForm(null)}>+ Thêm {config.singular}</button>}</div>
    {notice && <p className="notice" role="status">{notice}</p>}
    {optionsError && <div className="error-message" role="alert">{optionsError} <button className="button button-secondary" onClick={() => setReload((value) => value + 1)}>Thử lại</button></div>}
    {draft && <CatalogForm resource={resource} draft={draft} setDraft={setDraft} options={options} busy={saving} error={formError} onSave={save} onCancel={closeForm} />}
    <section className="panel" aria-label={`Danh sách ${config.title.toLowerCase()}`} aria-busy={state.loading}>
      <form className="catalog-toolbar" onSubmit={(event) => { event.preventDefault(); setSearch(searchText.trim()); setPage(0); }}>
        <div className="field search-field"><label htmlFor="catalog-search">Tìm theo mã hoặc tên</label><input id="catalog-search" type="search" maxLength={200} value={searchText} onChange={(event) => setSearchText(event.target.value)} placeholder={`Tìm ${config.singular}…`} /></div>
        {location && <div className="field"><label htmlFor="warehouse-filter">Kho</label><select id="warehouse-filter" value={warehouseId} onChange={(event) => { setWarehouseId(event.target.value); setPage(0); setDraft(null); }}><option value="">Chọn kho</option>{options.warehouses?.map((warehouse) => <option key={warehouse.id} value={warehouse.id}>{warehouse.code} · {warehouse.name}</option>)}</select></div>}
        <div className="field"><label htmlFor="active-filter">Trạng thái</label><select id="active-filter" value={active} onChange={(event) => { setActive(event.target.value); setPage(0); }}><option value="">Tất cả</option><option value="true">Đang hoạt động</option><option value="false">Ngừng hoạt động</option></select></div>
        <button className="button button-secondary">Tìm kiếm</button><button type="button" className="button button-quiet" onClick={() => setReload((value) => value + 1)}>Làm mới</button>
      </form>
      {location && <div className="location-view-switch" role="group" aria-label="Chế độ hiển thị vị trí"><button type="button" className={`button ${locationView === 'map' ? 'button-primary' : 'button-secondary'}`} aria-pressed={locationView === 'map'} onClick={() => setLocationView('map')}><Map size={16} aria-hidden="true" />Sơ đồ kho</button><button type="button" className={`button ${locationView === 'list' ? 'button-primary' : 'button-secondary'}`} aria-pressed={locationView === 'list'} onClick={() => setLocationView('list')}><LayoutList size={16} aria-hidden="true" />Danh sách</button></div>}
      {location && locationView === 'map' && warehouseId ? <WarehouseLocationMap warehouse={options.warehouses?.find(row => row.id === warehouseId)} filters={{ warehouseId, search, ...(active && { active }) }} revision={reload} onEdit={editor ? openForm : undefined} disabled={saving || !optionsReady} />
        : state.loading ? <div className="loading-state" role="status">Đang tải {config.singular}…<div className="skeleton-line" /><div className="skeleton-line" /></div>
        : state.error ? <div className="empty-state"><p className="error-message" role="alert">{state.error}</p><button className="button button-secondary" onClick={() => setReload((value) => value + 1)}>Thử lại</button></div>
          : rows.length === 0 ? <div className="empty-state" role="status"><h2>Chưa có {config.singular} phù hợp</h2><p>{search || active ? 'Thử đổi từ khóa hoặc bộ lọc.' : location && !warehouseId ? 'Bạn cần có kho được cấp trước khi quản lý vị trí.' : editor ? `Chọn “Thêm ${config.singular}” để tạo dữ liệu đầu tiên.` : 'Danh mục sẽ hiển thị sau khi người quản lý thêm dữ liệu.'}</p></div>
            : <div className="table-scroll" tabIndex={0} role="region" aria-label="Bảng dữ liệu, có thể cuộn ngang"><table className="data-table"><caption className="sr-only">{config.title}</caption><thead><tr><th scope="col">Mã</th><th scope="col">{location ? 'Khu vực / Kệ / Tầng' : 'Tên'}</th>
              {product && <><th scope="col">Đơn vị</th><th scope="col">Xuất kho</th><th scope="col">Tồn tối thiểu</th></>}
              {resource === 'units' && <th scope="col">Số lẻ</th>}{partner && <><th scope="col">Điện thoại</th><th scope="col">Địa chỉ</th></>}<th scope="col">Trạng thái</th>{editor && <th scope="col">Thao tác</th>}</tr></thead>
              <tbody>{rows.map((row) => <tr key={row.id}><td className="code-cell">{product || resource === 'suppliers' ? <span className="product-code"><ProductImage product={row} resource={resource} /><span>{row.code}</span></span> : resource === 'categories' ? <span className="product-code"><CategorySymbol name={row.name} /><span>{row.code}</span></span> : row.code}</td><td><strong>{row.name}</strong>{product && row.storageNote && <small>{row.storageNote}</small>}{product && row.storageTemperatureMin != null && <small>Bảo quản: {row.storageTemperatureMin} – {row.storageTemperatureMax} °C</small>}{product && <ProductSeason product={row} calendar={calendar} compact />}</td>
                {product && <><td>{unitName(row.unitId)}</td><td>{row.issueStrategy}</td><td className="number-cell">{formatDecimal(row.safetyStock)}</td></>}{resource === 'units' && <td>{row.decimalPlaces}</td>}
                {partner && <><td>{row.phone || '—'}</td><td>{row.address || '—'}</td></>}
                <td><span className={`status-pill${row.isActive ? '' : ' status-inactive'}`}>{row.isActive ? 'Đang hoạt động' : 'Ngừng hoạt động'}</span></td>
                {editor && <td><button className="button button-quiet" disabled={saving || !optionsReady} aria-label={`Sửa ${row.code}`} onClick={() => openForm(row)}>Chỉnh sửa</button></td>}</tr>)}</tbody></table></div>}
      {state.data && !state.loading && !(location && locationView === 'map') && <div className="pagination"><span>{state.data.totalElements} {config.singular}</span><div className="pagination-buttons"><button className="button button-secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, state.data.totalPages)}</span><button className="button button-secondary" disabled={page + 1 >= state.data.totalPages} onClick={() => setPage((value) => value + 1)}>Trang sau</button></div></div>}
    </section>
    <p className="page-footnote">{editor ? 'Có thể ngừng hoạt động dữ liệu cũ để giữ lịch sử nghiệp vụ. Các thay đổi đều được kiểm tra quyền trên máy chủ.' : 'Bạn có quyền tra cứu danh mục. Liên hệ người quản lý để chỉnh sửa.'}</p>
  </>;
}
