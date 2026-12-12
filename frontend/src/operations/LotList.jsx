import { useLayoutEffect, useRef, useState } from 'react';
import { QrCode } from 'lucide-react';
import { formatDecimal } from '../reports/reports.js';
import { ProductLabel } from './StockFields.jsx';
import { QualityBadge } from '../components/QualityBadge.jsx';
import { expiryState } from './workflow.js';
import { RecordCode } from '../components/RecordCode.jsx';

function LotCode({ lot }) {
  return <span className="lot-data"><RecordCode value={lot.batchCode} /><small>{lot.supplierLotCode || 'Không có mã lô NCC'}</small></span>;
}

function LotDates({ lot }) {
  const expiry = expiryState(lot.expiryDate, lot.businessDate);
  return <span className="lot-data lot-dates">
    <span>NSX <time dateTime={lot.manufacturedDate}>{lot.manufacturedDate}</time></span>
    <span>HSD <time dateTime={lot.expiryDate}>{lot.expiryDate}</time></span>
    <span className={'expiry-tag is-' + expiry.kind}>{expiry.label}</span>
  </span>;
}

function LotLocation({ lot }) {
  return <span className="lot-data"><strong>{lot.locationCode || '—'}</strong><small>{[lot.areaName, lot.rackName, lot.tierName].filter(Boolean).join(' / ')}</small></span>;
}

function LotQuantity({ lot }) {
  return <span className="lot-data lot-quantity"><span>{formatDecimal(lot.receivedQuantity)} {lot.product.unitCode}</span><small>Còn {formatDecimal(lot.quantityOnHand)} {lot.product.unitCode}</small></span>;
}

function LotQuality({ lot }) {
  return <span className="lot-data"><QualityBadge status={lot.qualityStatus} expiryDate={lot.expiryDate} businessDate={lot.businessDate} className="lot-quality" /><small>{lot.grade === 'LOAI_1' ? 'Loại 1' : lot.grade === 'LOAI_2' ? 'Loại 2' : 'Chưa phân hạng'}{lot.lastCheckedAt ? ' · KT ' + new Date(lot.lastCheckedAt).toLocaleDateString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' }) : ' · chưa kiểm tra'}</small></span>;
}

function LotActions({ lot, busy, onInspect, onPrint }) {
  return <div className="lot-actions">
    <button type="button" className="button button-quiet" disabled={busy} onClick={() => onInspect(lot)} aria-label={'Xem / lịch sử ' + lot.batchCode}>Xem / lịch sử</button>
    <button type="button" className="button button-secondary" onClick={() => onPrint(lot)} aria-label={'In tem ' + lot.batchCode}><QrCode size={14} aria-hidden="true" />In tem</button>
  </div>;
}

export function LotList({ lots, busy, onInspect, onPrint }) {
  const list = useRef(null);
  const [wide, setWide] = useState(null);
  useLayoutEffect(() => {
    const element = list.current;
    setWide(element.getBoundingClientRect().width >= 1080);
    const observer = new ResizeObserver(([entry]) => setWide(entry.contentRect.width >= 1080));
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  return <div className="lot-list" ref={list}>
    {wide === true && <table className="data-table lots-table" aria-label="Bảng chất lượng lô">
      <colgroup><col className="lot-col-product" /><col className="lot-col-code" /><col className="lot-col-dates" /><col className="lot-col-location" /><col className="lot-col-quantity" /><col className="lot-col-quality" /><col className="lot-col-actions" /></colgroup>
      <thead><tr><th scope="col">Nông sản</th><th scope="col">Mã lô / nhà cung cấp</th><th scope="col">Ngày SX / Hạn SD</th><th scope="col">Vị trí nhập</th><th scope="col">Lượng nhập / tồn</th><th scope="col">Chất lượng</th><th scope="col">Thao tác</th></tr></thead>
      <tbody>{lots.map(lot => <tr key={lot.id}>
        <td><ProductLabel product={lot.product} /></td>
        <td><LotCode lot={lot} /></td>
        <td><LotDates lot={lot} /></td>
        <td><LotLocation lot={lot} /></td>
        <td><LotQuantity lot={lot} /></td>
        <td><LotQuality lot={lot} /></td>
        <td><LotActions lot={lot} busy={busy} onInspect={onInspect} onPrint={onPrint} /></td>
      </tr>)}</tbody>
    </table>}
    {wide === false && <ul className="lot-cards" aria-label="Các lô đã nhập">{lots.map(lot => <li className="lot-card" key={lot.id}>
      <div className="lot-card-header">
        <ProductLabel product={lot.product} />
        <div className="lot-card-quality"><small>Chất lượng</small><LotQuality lot={lot} /></div>
      </div>
      <div className="lot-card-batch"><small>Mã lô / nhà cung cấp</small><LotCode lot={lot} /></div>
      <dl className="lot-card-details">
        <div><dt>Ngày SX / Hạn SD</dt><dd><LotDates lot={lot} /></dd></div>
        <div><dt>Vị trí nhập</dt><dd><LotLocation lot={lot} /></dd></div>
        <div><dt>Lượng nhập / tồn</dt><dd><LotQuantity lot={lot} /></dd></div>
      </dl>
      <LotActions lot={lot} busy={busy} onInspect={onInspect} onPrint={onPrint} />
    </li>)}</ul>}
  </div>;
}
