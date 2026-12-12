import { useEffect, useState } from 'react';
import { ChevronRight, Layers, MapPinned, Warehouse } from 'lucide-react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { Modal } from '../components/ui/Modal.jsx';
import { loadOptions } from './catalogs.js';
import { buildLocationHierarchy } from './locationHierarchy.js';
import './warehouse-map.css';

export function WarehouseLocationMap({ warehouse, filters, revision, onEdit, disabled }) {
  const { api } = useSession();
  const key = JSON.stringify(filters);
  const [state, setState] = useState({ key: '', loading: true, rows: [], error: '' });
  const [retry, setRetry] = useState(0);
  const [selectedId, setSelectedId] = useState(null);
  useEffect(() => {
    const controller = new AbortController();
    let live = true;
    setState({ key, loading: true, rows: [], error: '' });
    setSelectedId(null);
    loadOptions(api, 'locations', JSON.parse(key), controller.signal)
      .then(rows => { if (live) setState({ key, loading: false, rows, error: '' }); })
      .catch(error => { if (live) setState({ key, loading: false, rows: [], error: apiMessage(error) }); });
    return () => { live = false; controller.abort(); };
  }, [api, key, revision, retry]);
  const loading = state.loading || state.key !== key;
  const { areas, totals } = buildLocationHierarchy(state.rows, filters.warehouseId);
  const selected = !loading && state.rows.find(row => row.id === selectedId);
  return <div className="warehouse-location-map" aria-label="Sơ đồ vị trí kho" aria-busy={loading}>
    {loading ? <div role="status" className="loading-state">Đang tải sơ đồ kho…<div className="skeleton-line" /><div className="skeleton-line" /></div>
      : state.error ? <div className="empty-state"><p role="alert" className="error-message">{state.error}</p><button type="button" className="button button-secondary" onClick={() => setRetry(value => value + 1)}>Thử lại</button></div>
        : !totals.locations ? <div className="empty-state"><h2>Chưa có vị trí phù hợp</h2><p>{filters.search || filters.active ? 'Thử đổi từ khóa hoặc trạng thái để xem các vị trí khác.' : 'Thêm vị trí để xây dựng sơ đồ khu vực, kệ và tầng.'}</p></div>
          : <>
            <div className="location-map-heading"><span className="location-map-icon"><Warehouse size={23} aria-hidden="true" /></span><div><h2>{warehouse?.name || 'Kho đang chọn'}</h2><p>{warehouse?.code} · Kho <ChevronRight size={12} aria-hidden="true" /> Khu <ChevronRight size={12} aria-hidden="true" /> Kệ <ChevronRight size={12} aria-hidden="true" /> Tầng</p></div></div>
            <div className="location-map-summary" aria-label="Tổng hợp vị trí"><span><strong>{totals.areas}</strong> khu vực</span><span><strong>{totals.racks}</strong> kệ</span><span><strong>{totals.locations}</strong> vị trí</span><span className="location-map-legend"><i className="is-active" aria-hidden="true" />{totals.active} hoạt động</span><span className="location-map-legend"><i aria-hidden="true" />{totals.inactive} ngừng hoạt động</span></div>
            <p className="location-map-hint">Sơ đồ phân cấp theo danh mục vị trí{filters.search || filters.active ? ' trong kết quả lọc' : ''}. Chọn một vị trí để xem chi tiết.</p>
            <div className="location-map-areas">{areas.map(area => <section className="location-map-area" key={area.name} aria-label={area.name}>
              <header><h3><MapPinned size={17} aria-hidden="true" />{area.name}</h3><span>{area.racks.length} kệ</span></header>
              <div className="location-map-racks">{area.racks.map(rack => <section className="location-map-rack" key={rack.name} aria-label={rack.name}>
                <h4><Layers size={15} aria-hidden="true" />{rack.name}</h4>
                <ul>{rack.tiers.map(tier => <li key={tier.name}><span className="location-map-tier">{tier.name}</span><div className="location-map-slots">{tier.locations.map(row => <button type="button" key={row.id} className={'location-map-slot ' + (row.isActive ? 'is-active' : 'is-inactive')} onClick={() => setSelectedId(row.id)} aria-label={`Xem vị trí ${row.code}, ${area.name}, ${rack.name}, ${tier.name}, ${row.isActive ? 'đang hoạt động' : 'ngừng hoạt động'}`}><strong>{row.code}</strong><span>{row.isActive ? 'Hoạt động' : 'Ngừng hoạt động'}</span></button>)}</div></li>)}</ul>
              </section>)}</div>
            </section>)}</div>
          </>}
    {selected && <Modal title={'Vị trí ' + selected.code} description="Thông tin vị trí bảo quản trong kho." onClose={() => setSelectedId(null)} className="location-detail-dialog">
      <div className="location-detail-path" aria-label="Đường dẫn vị trí"><Warehouse size={17} aria-hidden="true" /><span>{warehouse?.name || 'Kho đang chọn'}</span>{[selected.areaName, selected.rackName, selected.tierName].map((name, index) => <span key={index}><ChevronRight size={13} aria-hidden="true" />{name}</span>)}</div>
      <dl className="location-detail-fields">{[['Mã vị trí', selected.code], ['Khu vực', selected.areaName], ['Kệ', selected.rackName], ['Tầng', selected.tierName]].map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}<div><dt>Trạng thái</dt><dd><span className={`status-pill${selected.isActive ? '' : ' status-inactive'}`}>{selected.isActive ? 'Đang hoạt động' : 'Ngừng hoạt động'}</span></dd></div></dl>
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={() => setSelectedId(null)}>Đóng chi tiết</button>{onEdit && <button type="button" className="button button-primary" disabled={disabled} onClick={() => { setSelectedId(null); onEdit(selected); }}>Chỉnh sửa vị trí</button>}</div>
    </Modal>}
  </div>;
}
