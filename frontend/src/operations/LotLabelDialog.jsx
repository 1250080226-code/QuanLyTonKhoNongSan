import { useEffect, useRef, useState } from 'react';
import { Printer, QrCode } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';
import JsBarcode from 'jsbarcode';
import { Modal } from '../components/ui/Modal.jsx';
import { lotLabelData } from './workflow.js';

function Label({ lot }) {
  const barcode = useRef(null);
  const data = lotLabelData(lot);
  useEffect(() => {
    JsBarcode(barcode.current, data.barcode, { format: 'CODE128', height: 36, width: 2, fontSize: 12, margin: 10, displayValue: true });
  }, [data.barcode]);
  return <article className="lot-label"><header><strong>NÔNG SẢN · QUẢN LÝ KHO</strong><span>{lot.warehouseName || lot.warehouseId}</span></header><h3>{lot.product.name}</h3><p>{lot.product.code} · {lot.product.unitCode || ''}</p><div className="lot-label-body"><QRCodeSVG value={data.qr} size={132} marginSize={4} level="M" title={'QR lô ' + lot.batchCode} role="img" /><dl><div><dt>Mã lô</dt><dd>{lot.batchCode}</dd></div><div><dt>Ngày SX</dt><dd>{lot.manufacturedDate || '—'}</dd></div><div><dt>Hạn SD</dt><dd>{lot.expiryDate}</dd></div>{lot.locationCode && <div><dt>Vị trí nhập</dt><dd>{lot.locationCode}</dd></div>}</dl></div><svg ref={barcode} className="lot-barcode" role="img" aria-label={'Code128 ' + data.barcode} /><small>QR chứa định danh lô nội bộ; Code128: {data.barcode}.</small></article>;
}

export function LotLabelDialog({ lots, onClose }) {
  const [copies, setCopies] = useState(1);
  const total = lots.length * copies;
  return <Modal title="Tem lô hàng" description="QR và Code128 được tạo ngay trên máy, không chứa giá hoặc thông tin tài khoản." onClose={onClose} className="label-dialog">
    <div className="label-tools"><div className="field"><label htmlFor="label-copies">Số bản mỗi lô</label><input id="label-copies" type="number" min="1" max="20" value={copies} onChange={event => setCopies(Math.max(1, Math.min(20, Number(event.target.value) || 1)))} /></div><p>{lots.length} lô · {total} tem</p><button type="button" className="button button-primary" disabled={total > 100} onClick={() => window.print()}><Printer size={16} aria-hidden="true" />In tem / lưu PDF</button></div>
    {total > 100 ? <p className="error-message" role="alert">Mỗi lượt tối đa 100 tem. Giảm số bản để tiếp tục.</p> : <div className="print-surface">{lots.flatMap(lot => Array.from({ length: copies }, (_, index) => <Label key={`${lot.id}:${index}`} lot={lot} />))}</div>}
    <p className="form-hint label-tools"><QrCode size={15} aria-hidden="true" />Chọn đúng khổ giấy trong cửa sổ in. Tem dùng để nhận diện lô; việc quét mã chưa thuộc luồng nhập liệu hiện tại.</p>
  </Modal>;
}
