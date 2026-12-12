import { ProductLabel } from '../operations/StockFields.jsx';
import { countReasons } from '../operations/operations.js';
import { QualityBadge } from '../components/QualityBadge.jsx';
import { RecordCode } from '../components/RecordCode.jsx';
import { formatDecimal as number, formatTime } from './reports.js';

function InventoryCells({ row, prices }) {
  return <>
    <td data-label="Lô / vị trí"><RecordCode value={row.batchCode} /><small>{row.locationCode}</small></td>
    <td data-label="Tồn / có thể xuất" className="table-number"><strong>{number(row.quantityOnHand)}</strong><small>Xuất được: {number(row.eligibleQuantity)}</small></td>
    <td data-label="Hạn / chất lượng"><div className="table-cell-stack"><time dateTime={row.expiryDate}>{row.expiryDate}</time><span className="table-sub-label">{row.daysToExpiry < 0 ? `Quá hạn ${-row.daysToExpiry} ngày` : `Còn ${row.daysToExpiry} ngày`}</span><QualityBadge status={row.qualityStatus} /></div></td>
    {prices && <td data-label="Giá trị / đơn giá" className="table-number"><strong>{number(row.value)} ₫</strong><small>Giá: {number(row.unitCost)} ₫/{row.product.unitCode}</small></td>}
  </>;
}
function PeriodCells({ row }) {
  return <>
    <td data-label="Đầu kỳ" className="table-number">{number(row.openingQuantity)}</td>
    <td data-label="Nhập / xuất" className="table-number"><strong>Nhập: {number(row.receivedQuantity)}</strong><small>Xuất: {number(row.issuedQuantity)}</small></td>
    <td data-label="Cuối kỳ / điều chỉnh" className="table-number"><strong>{number(row.closingQuantity)}</strong><small>Điều chỉnh: {number(row.adjustmentQuantity)}</small></td>
    <td data-label="Hao hụt / tỷ lệ" className="table-number"><strong>{number(row.lossQuantity)}</strong><small>{row.lossRate === null ? 'Tỷ lệ không áp dụng' : `${number(row.lossRate)}%`}</small></td>
    <td data-label="Giá trị cuối kỳ" className="table-number">{number(row.closingValue)} ₫</td>
  </>;
}
function LossCells({ row }) {
  return <>
    <td data-label="Lô / chứng từ"><RecordCode value={row.batchCode} /><small>{row.locationCode}</small><RecordCode value={row.sourceCode} label="Mã phiếu" /></td>
    <td data-label="Điều chỉnh / hao hụt" className="table-number"><strong>{number(row.quantityDelta)}</strong><small>Hao hụt: {number(row.lossQuantity)}</small></td>
    <td data-label="Lý do / người ghi"><strong>{countReasons[row.reasonCode]}</strong><small>{formatTime(row.occurredAt)}</small><small>{row.createdByName}</small>{row.reason && <details className="report-subdetails"><summary>Ghi chú đầy đủ</summary><p>{row.reason}</p></details>}</td>
    <td data-label="Giá trị điều chỉnh" className="table-number">{number(row.adjustmentValue)} ₫</td>
  </>;
}
function LowStockCells({ row }) {
  return <><td data-label="Tồn vật lý" className="table-number">{number(row.quantityOnHand)}</td><td data-label="Có thể xuất" className="table-number">{number(row.eligibleQuantity)}</td><td data-label="Ngưỡng tối thiểu" className="table-number">{number(row.safetyStock)}</td><td data-label="Thiếu so với ngưỡng" className="table-number">{number(row.shortage)}</td></>;
}
export function ReportTable({ mode, rows }) {
  const prices = rows.some(row => row.unitCost !== undefined || row.closingValue !== undefined);
  const headers = mode === 'period' ? ['Đầu kỳ', 'Nhập / xuất', 'Cuối kỳ / điều chỉnh', 'Hao hụt / tỷ lệ', 'Giá trị cuối kỳ']
    : mode === 'losses' ? ['Lô / chứng từ', 'Điều chỉnh / hao hụt', 'Lý do / người ghi', 'Giá trị điều chỉnh']
      : mode === 'low-stock' ? ['Tồn vật lý', 'Có thể xuất', 'Ngưỡng tối thiểu', 'Thiếu so với ngưỡng']
        : ['Lô / vị trí', 'Tồn / có thể xuất', 'Hạn / chất lượng', ...(prices ? ['Giá trị / đơn giá'] : [])];
  return <div className="readable-table-wrap" role="region" aria-label="Bảng báo cáo"><table className="data-table readable-table report-table" aria-label="Chi tiết báo cáo">
    <colgroup><col style={{ width: '24%' }} />{headers.map(header => <col key={header} style={{ width: `${76 / headers.length}%` }} />)}</colgroup>
    <thead><tr><th scope="col">Nông sản / đơn vị</th>{headers.map(header => <th scope="col" key={header}>{header}</th>)}</tr></thead>
    <tbody>{rows.map((row, index) => <tr key={row.id || `${row.product.id}:${row.lotId || index}:${row.locationId || ''}`}>
      <td><ProductLabel product={row.product} /></td>
      {mode === 'period' ? <PeriodCells row={row} /> : mode === 'losses' ? <LossCells row={row} /> : mode === 'low-stock' ? <LowStockCells row={row} /> : <InventoryCells row={row} prices={prices} />}
    </tr>)}</tbody>
  </table></div>;
}
