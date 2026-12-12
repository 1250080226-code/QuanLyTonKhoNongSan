import { ProductImage } from '../catalog/ProductImage.jsx';

export function ProductLabel({ product }) {
  return <span className="product-summary"><ProductImage product={product} /><span><strong>{product.name}</strong><small>{product.code}{product.unitCode && ` · ${product.unitCode}`}</small></span></span>;
}
export function CatalogSelect({ id, label, value, rows, onChange, optional = false, disabled = false, allowInactive = false }) {
  return <div className="field"><label htmlFor={id}>{label}{!optional && ' *'}</label><select id={id} value={value || ''} onChange={event => onChange(event.target.value)} required={!optional} disabled={disabled}>
    <option value="">{optional ? 'Tất cả' : `Chọn ${label.toLowerCase()}`}</option>
    {rows.map(row => <option key={row.id} value={row.id} disabled={!allowInactive && row.isActive === false}>{row.code} · {row.name}{row.isActive === false ? ' (ngừng hoạt động)' : ''}</option>)}
  </select></div>;
}
export function ProductSelect({ id, value, products, onChange }) {
  const selected = products.find(row => row.id === value);
  return <div><CatalogSelect id={id} label="Nông sản" value={value} rows={products} onChange={onChange} />{selected && <ProductLabel product={selected} />}</div>;
}
export function NumberField({ id, label, value, onChange, money = false, required = true }) {
  return <div className="field"><label htmlFor={id}>{label}{required && ' *'}</label><input id={id} value={value ?? ''} onChange={event => onChange(event.target.value)} required={required} maxLength={20} inputMode="decimal" pattern={money ? '[0-9]+([.][0-9]{1,2})?' : '[0-9]+([.][0-9]{1,3})?'} aria-describedby={`${id}-hint`} /><small id={`${id}-hint`}>Số không âm, tối đa {money ? 2 : 3} chữ số thập phân. Ví dụ: {money ? '15000.50' : '12.125'}.</small></div>;
}
export function WarehouseFilter({ stock, disabled = false }) {
  return <div className="operation-toolbar"><CatalogSelect id="operation-warehouse" label="Kho" value={stock.warehouseId} rows={stock.options.warehouses} onChange={stock.setWarehouseId} disabled={disabled || stock.loading} />
    {!stock.loading && !stock.options.warehouses.length && <p className="muted" role="status">Chưa có kho được cấp. Liên hệ quản trị viên để được cấp quyền.</p>}
    {stock.error && <div role="alert" className="error-message">{stock.error} <button className="button button-secondary" type="button" onClick={stock.retry}>Thử lại</button></div>}
  </div>;
}
