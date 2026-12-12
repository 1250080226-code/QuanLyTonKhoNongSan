import { countReasons } from '../operations/operations.js';
import { formatDecimal as number } from './reports.js';
export { ReportTable } from './ReadableReportTable.jsx';

export function ReportSummary({ mode, data }) {
  const rows = mode === 'losses' ? data.summaryByReason : data.summaryByUnit;
  if (!rows?.length) return null;
  return <section className="report-summary" aria-label="Tổng hợp theo đơn vị"><h2>Tổng hợp {mode === 'losses' ? 'theo lý do và đơn vị' : 'theo đơn vị'}</h2><div className="summary-grid">{rows.map((row, index) => <div className="summary-item" key={`${row.unitCode}:${row.reasonCode || index}`}><strong>{row.unitCode}{row.reasonCode && ` · ${countReasons[row.reasonCode]}`}</strong>{mode === 'period' ? <><p>Đầu {number(row.openingQuantity)} + nhập {number(row.receivedQuantity)} − xuất {number(row.issuedQuantity)} + điều chỉnh {number(row.adjustmentQuantity)} = cuối {number(row.closingQuantity)}</p><p>Hao hụt: {number(row.lossQuantity)} · {row.lossRate === null ? 'Tỷ lệ không áp dụng' : `${number(row.lossRate)}%`}</p><small>Giá trị cuối kỳ: {number(row.closingValue)} VND</small></> : mode === 'losses' ? <><p>Giảm {number(row.decreaseQuantity)} · Tăng {number(row.increaseQuantity)}</p><p>Hao hụt: {number(row.lossQuantity)}</p><small>Giá trị điều chỉnh: {number(row.adjustmentValue)} VND</small></> : <><p>Vật lý: {number(row.physicalQuantity)} · Có thể xuất: {number(row.eligibleQuantity)}</p>{row.inventoryValue !== undefined && <small>Giá trị: {number(row.inventoryValue)} VND</small>}</>}</div>)}</div></section>;
}
