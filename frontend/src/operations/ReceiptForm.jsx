import { CatalogSelect, ProductSelect, NumberField } from './StockFields.jsx';
import { newReceiptLine } from './operations.js';

export function ReceiptForm({ draft, setDraft, options }) {
  const change = (index, field, value) => setDraft(current => ({ ...current, lines: current.lines.map((line, at) => at === index ? { ...line, [field]: value } : line) }));
  return <>
    <div className="workflow-guide" aria-label="Các bước nhập kho"><span><strong>1</strong>Chọn nhà cung cấp</span><span><strong>2</strong>Nông sản & hạn dùng</span><span><strong>3</strong>Lưu nháp → ghi sổ</span></div>
    <CatalogSelect id="receipt-supplier" label="Nhà cung cấp" rows={options.suppliers} value={draft.supplierId} onChange={supplierId => setDraft(current => ({ ...current, supplierId }))} />
    {!options.suppliers.some(row => row.isActive) && <p className="form-hint">Cần tạo nhà cung cấp đang hoạt động tại mục Nhà cung cấp.</p>}
    {!options.locations.some(row => row.isActive) && <p className="form-hint">Kho chưa có vị trí đang hoạt động. Tạo khu/kệ/tầng tại mục Vị trí kho trước khi nhập hàng.</p>}
    {draft.lines.map((line, index) => <fieldset key={index} className="operation-line"><legend>Dòng nhập {index + 1}</legend><div className="operation-grid">
      <ProductSelect id={`receipt-product-${index}`} value={line.productId} products={options.products} onChange={value => change(index, 'productId', value)} />
      <CatalogSelect id={`receipt-location-${index}`} label="Vị trí" value={line.locationId} rows={options.locations} onChange={value => change(index, 'locationId', value)} />
      <NumberField id={`receipt-quantity-${index}`} label="Số lượng nhập" value={line.quantity} onChange={value => change(index, 'quantity', value)} />
      <NumberField id={`receipt-cost-${index}`} label="Đơn giá nhập (VND)" value={line.unitCost} onChange={value => change(index, 'unitCost', value)} money />
      <div className="field"><label htmlFor={`receipt-mfg-${index}`}>Ngày sản xuất *</label><input id={`receipt-mfg-${index}`} type="date" value={line.manufacturedDate} required onChange={event => change(index, 'manufacturedDate', event.target.value)} /></div>
      <div className="field"><label htmlFor={`receipt-exp-${index}`}>Hạn sử dụng *</label><input id={`receipt-exp-${index}`} type="date" value={line.expiryDate} required onChange={event => change(index, 'expiryDate', event.target.value)} /></div>
    </div>{draft.lines.length > 1 && <button type="button" className="button button-quiet" onClick={() => setDraft(current => ({ ...current, lines: current.lines.filter((_, at) => at !== index) }))}>Bỏ dòng {index + 1}</button>}</fieldset>)}
    <button type="button" className="button button-secondary" disabled={draft.lines.length >= 100} onClick={() => setDraft(current => ({ ...current, lines: [...current.lines, newReceiptLine()] }))}>+ Thêm dòng nhập</button>
    <p className="form-hint">Mã lô được hệ thống tự động tạo cho từng dòng khi lưu nháp.</p>
  </>;
}
