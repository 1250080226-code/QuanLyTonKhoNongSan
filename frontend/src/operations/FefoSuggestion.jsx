import { ArrowDownToLine, CalendarClock, CircleCheck, Layers } from 'lucide-react';
import { formatDecimal } from '../reports/reports.js';
import { expiryState } from './workflow.js';
import { RecordCode } from '../components/RecordCode.jsx';

export function FefoSuggestion({ result, businessDate, strategy, unit }) {
  const fifo = strategy === 'FIFO';
  return <section className="fefo-suggestion" aria-label="Đề xuất phân bổ lô">
    <div className="fefo-heading"><span><Layers size={17} aria-hidden="true" /><strong>Đề xuất {fifo ? 'FIFO' : 'FEFO'}</strong></span><span className={result.sufficient ? 'text-success' : 'text-warning'}>{result.sufficient ? <CircleCheck size={14} aria-hidden="true" /> : <CalendarClock size={14} aria-hidden="true" />}Có thể xuất {formatDecimal(result.availableQuantity)} {unit}</span></div>
    <p className="form-hint">{fifo ? 'Ưu tiên lô nhập trước; vẫn loại lô hết hạn và bị chặn chất lượng.' : 'Ưu tiên lô hết hạn trước; lô có cùng hạn được xếp theo thời điểm nhập.'}</p>
    {Number(result.heldQuantity) > 0 && <p className="form-hint">Đang giữ {formatDecimal(result.heldQuantity)} {unit} cho đơn khách đã duyệt (tồn đủ điều kiện {formatDecimal(result.eligibleQuantity)} {unit}); phiếu xuất trực tiếp không lấy phần này.</p>}
    {!result.sufficient && <p className="error-message" role="status">Tồn đủ điều kiện không đáp ứng số lượng yêu cầu.</p>}
    <ol className="fefo-lots">{result.allocations.map((row, index) => {
      const expiry = expiryState(row.expiryDate, businessDate);
      return <li key={`${row.lotId}:${row.locationId}`} className={index === 0 ? 'first-lot' : ''}><span className="fefo-rank">{index + 1}</span><div className="fefo-lot-body"><RecordCode value={row.batchCode} /><small>{row.locationCode} · HSD {row.expiryDate}</small><span className={`expiry-tag is-${expiry.kind}`}>{expiry.label}</span></div><div className="fefo-take"><ArrowDownToLine size={14} aria-hidden="true" /><strong>{formatDecimal(row.quantity)} {unit}</strong>{index === 0 && <small>Ưu tiên đầu tiên</small>}</div></li>;
    })}</ol>
    <p className="form-hint">Xem trước không giữ hàng. Phân bổ thực tế được xác định lại khi ghi sổ.</p>
  </section>;
}
