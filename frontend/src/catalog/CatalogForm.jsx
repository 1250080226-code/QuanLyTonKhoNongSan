import { useEffect, useRef } from 'react';
import { catalogs } from './catalogs.js';
import { ProductImageField } from './ProductImage.jsx';
import { FormError } from '../components/FormError.jsx';
import { SeasonFields } from './SeasonFields.jsx';

export function CatalogForm({ resource, draft, setDraft, options, busy, error, onSave, onCancel }) {
  const firstField = useRef(null);
  useEffect(() => { firstField.current?.focus(); }, [draft.id]);
  function change(event) {
    const { name, type, checked, value } = event.target;
    setDraft((current) => ({ ...current, [name]: type === 'checkbox' ? checked : value }));
  }
  function input(name, label, maxLength, required = false, extra = {}) {
    return <div className="field"><label htmlFor={`catalog-${name}`}>{label}{required && ' *'}</label>
      <input id={`catalog-${name}`} name={name} value={draft[name] ?? ''} onChange={change} maxLength={maxLength} required={required} {...extra} /></div>;
  }
  function select(name, label, items, extra = {}) {
    return <div className="field"><label htmlFor={`catalog-${name}`}>{label} *</label>
      <select id={`catalog-${name}`} name={name} value={draft[name]} onChange={change} required {...extra}>
        <option value="">Chọn {label.toLowerCase()}</option>
        {items.map((row) => <option key={row.id} value={row.id}>{row.code} · {row.name}{row.isActive === false ? ' (ngừng hoạt động)' : ''}</option>)}
      </select></div>;
  }
  const product = resource === 'products';
  const location = resource === 'locations';
  const partner = ['suppliers', 'customers'].includes(resource);
  const locked = busy || Boolean(draft.imageReading);
  return <section className="panel catalog-form" aria-labelledby="catalog-form-title">
    <div className="panel-heading"><h2 id="catalog-form-title">{draft.id ? 'Chỉnh sửa' : 'Thêm'} {catalogs[resource].singular}</h2>
      <button type="button" className="button button-quiet" onClick={onCancel} disabled={locked}>Đóng form</button></div>
    <form className="panel-body" onSubmit={onSave} aria-busy={busy}>
      <FormError message={error} />
      <p className="muted">Các trường có dấu * là bắt buộc.</p>
      <fieldset disabled={locked} className="catalog-fields"><legend className="sr-only">Thông tin {catalogs[resource].singular}</legend>
        {input('code', 'Mã', resource === 'units' ? 20 : 40, true, { ref: firstField })}
        {!location && input('name', 'Tên', resource === 'units' ? 100 : resource === 'categories' ? 150 : 200, true)}
        {resource === 'units' && <div className="field"><label htmlFor="catalog-decimalPlaces">Số chữ số thập phân *</label><select id="catalog-decimalPlaces" name="decimalPlaces" value={draft.decimalPlaces} onChange={change}>{[0, 1, 2, 3].map((value) => <option key={value} value={value}>{value}</option>)}</select><small>Đơn vị đã được dùng trong nông sản sẽ giữ nguyên độ chính xác.</small></div>}
        {product && <>
          {select('categoryId', 'Nhóm hàng', options.categories || [])}
          {select('unitId', 'Đơn vị tính', options.units || [])}
          <div className="field"><label htmlFor="catalog-issueStrategy">Nguyên tắc xuất *</label><select id="catalog-issueStrategy" name="issueStrategy" value={draft.issueStrategy} onChange={change}><option value="FEFO">FEFO · Hết hạn trước, xuất trước</option><option value="FIFO">FIFO · Nhập trước, xuất trước</option></select></div>
          {input('safetyStock', 'Tồn kho tối thiểu', 20, true, { inputMode: 'decimal', pattern: '[0-9]+([.][0-9]{1,3})?', title: 'Nhập số không âm, tối đa 3 chữ số thập phân; dùng dấu chấm.' })}
          {input('storageNote', 'Ghi chú bảo quản', 500)}
          {input('storageTemperatureMin', 'Nhiệt độ thấp nhất (°C)', 6, false, { type: 'number', min: -80, max: 80, step: '0.1' })}
          {input('storageTemperatureMax', 'Nhiệt độ cao nhất (°C)', 6, false, { type: 'number', min: -80, max: 80, step: '0.1' })}
          <ProductImageField draft={draft} setDraft={setDraft} />
          <details className="catalog-extra-fields" open={error ? true : undefined}>
            <summary>Thông tin công khai và mùa vụ <span className="muted">(tùy chọn)</span></summary>
            <SeasonFields draft={draft} setDraft={setDraft} />
          <div className="public-product-fields">
            <h3>Thông tin dành cho Khách / Đối tác</h3>
            <p className="form-hint">Chỉ bật công khai khi nội dung và ảnh đã được đơn vị xác nhận. Ghi đúng tiêu chuẩn thực tế, không tự ghi chứng nhận chưa có.</p>
            <label className="checkbox-field"><input type="checkbox" name="isPublished" checked={Boolean(draft.isPublished)} onChange={change} /> Hiển thị trên danh mục công khai</label>
            <div className="field"><label htmlFor="catalog-publicDescription">Mô tả công khai</label><textarea id="catalog-publicDescription" name="publicDescription" rows={3} maxLength={1000} value={draft.publicDescription ?? ''} onChange={change} /></div>
            {input('packagingSpecification', 'Quy cách đóng gói', 500)}
            <div className="field"><label htmlFor="catalog-qualityStandard">Tiêu chuẩn chất lượng</label><textarea id="catalog-qualityStandard" name="qualityStandard" rows={3} maxLength={1000} value={draft.qualityStandard ?? ''} onChange={change} /></div>
            <a href="/san-pham" target="_blank" rel="noreferrer">Xem danh mục công khai ↗</a>
          </div>
          </details>
          <p className="form-hint">Cần tạo nhóm hàng và đơn vị tính đang hoạt động trước khi thêm nông sản.</p>
        </>}
        {partner && <>{input('phone', 'Điện thoại', 30, false, { type: 'tel' })}{input('address', 'Địa chỉ', 300)}</>}
        {resource === 'suppliers' && <ProductImageField draft={draft} setDraft={setDraft} resource="suppliers" />}
        {location && <>
          {select('warehouseId', 'Kho', options.warehouses || [], { disabled: Boolean(draft.id) })}
          {input('areaName', 'Khu vực', 100, true)}{input('rackName', 'Kệ', 100, true)}{input('tierName', 'Tầng', 100, true)}
        </>}
        <label className="checkbox-field"><input type="checkbox" name="isActive" checked={draft.isActive} onChange={change} /> Đang hoạt động</label>
      </fieldset>
      <div className="form-actions"><button className="button button-primary" disabled={locked}>{busy ? 'Đang lưu…' : draft.imageReading ? 'Đang đọc ảnh…' : 'Lưu thông tin'}</button><button type="button" className="button button-secondary" disabled={locked} onClick={onCancel}>Hủy</button></div>
    </form>
  </section>;
}
