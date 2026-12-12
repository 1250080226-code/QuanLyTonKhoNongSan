import { ProductLabel } from './StockFields.jsx';
import { countReasons, documentStatus } from './operations.js';
import { lazy, Suspense, useEffect, useState } from 'react';
import { Eye, FileSpreadsheet, QrCode } from 'lucide-react';
import { useSession } from '../auth/SessionContext.jsx';
import { downloadApiFile } from '../api/download.js';
import { RecordCode } from '../components/RecordCode.jsx';
import { formatDecimal } from '../reports/reports.js';
const FilePreviewDialog = lazy(() => import('../reports/FilePreviewDialog.jsx').then(module => ({ default: module.FilePreviewDialog })));
const LotLabelDialog = lazy(() => import('./LotLabelDialog.jsx').then(module => ({ default: module.LotLabelDialog })));

function Lot({ line }) {
  return <><RecordCode value={line.batchCode} /><small>{line.locationCode}</small>{line.manufacturedDate && <small>NSX: {line.manufacturedDate}</small>}{line.expiryDate && <small>HSD: {line.expiryDate}</small>}</>;
}

export function DocumentDetails({ document, resource, busy, onEdit, onAction, onClose }) {
  const { api } = useSession();
  const [downloading, setDownloading] = useState(false);
  const [downloadError, setDownloadError] = useState('');
  const [preview, setPreview] = useState(null);
  const [labels, setLabels] = useState(false);
  useEffect(() => { setDownloadError(''); }, [document.id]);
  useEffect(() => { globalThis.document.getElementById('document-detail-title')?.focus(); }, [document.id, document.status]);
  async function pdf() {
    setDownloading(true); setDownloadError('');
    try { await downloadApiFile(api, `/${resource}/${document.id}/pdf`, {}, `nongsan-${resource}-${document.id}.pdf`); }
    catch (failure) { setDownloadError(failure.message); }
    finally { setDownloading(false); }
  }
  const count = resource === 'stock-counts';
  const issue = resource === 'issues';
  const prices = document.lines.some(line => line.unitCost !== undefined || line.allocations?.some(row => row.unitCost !== undefined));
  return <section className="panel operation-detail" aria-labelledby="document-detail-title">
    <div className="panel-heading"><h2 id="document-detail-title" tabIndex={-1}>Chi tiết {document.code}</h2><button className="button button-quiet" onClick={onClose} disabled={busy}>Đóng chi tiết</button></div>
    <div className="panel-body"><div className="document-meta"><span className={`document-status ${document.isCancelled ? 'is-cancelled' : document.status}`}>{documentStatus(document)}</span><span>{document.warehouseName}</span><span>Người lập: {document.createdByName}</span></div>
      {document.isCancelled && <p className="notice">Phiếu nháp đã hủy, chỉ giữ để đối chiếu và không thể sửa hoặc ghi sổ.{document.cancelledAt && ` Hủy lúc ${new Date(document.cancelledAt).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}.`}</p>}
      <p className="muted">{document.supplierName || document.customerName || ''}{document.note && ` · ${document.note}`}</p>
      {count && <p className="form-hint">Tiến độ đã lưu: {document.countedLines} / {document.totalLines} dòng đã đếm.{document.countedLines < document.totalLines && ' Chọn Chỉnh sửa nháp để tiếp tục; cần đếm đủ trước khi ghi sổ.'}</p>}
      {issue && <p className="form-hint">{document.allocationMode === 'AUTO' ? 'Chọn lô tự động theo FEFO/FIFO. Lô thực tế được xác định khi ghi sổ.' : `Chọn lô thủ công: ${document.manualReason}`}</p>}
      <div className="readable-table-wrap" role="region" aria-label="Chi tiết các dòng chứng từ"><table className="data-table readable-table"><thead><tr><th scope="col">Nông sản</th><th scope="col">Lô / vị trí</th>{count ? <><th scope="col">Sổ sách / thực tế</th><th scope="col">Chênh lệch / lý do</th></> : <th scope="col">Số lượng</th>}{prices && <th scope="col">{count ? 'Giá trị chênh lệch / đơn giá' : 'Thành tiền / đơn giá'}</th>}</tr></thead><tbody>
        {document.lines.flatMap(line => {
          const rows = issue && line.allocations.length ? line.allocations : [line];
          return rows.map((row, index) => <tr key={`${line.id}:${index}`}><td><ProductLabel product={line.product} />{issue && <small>Yêu cầu: {formatDecimal(line.quantity)}</small>}</td><td data-label="Lô / vị trí">{issue && !row.batchCode ? 'Phân bổ khi ghi sổ' : <Lot line={row} />}</td>{count ? <><td data-label="Sổ sách / thực tế" className="table-number"><strong>Sổ: {formatDecimal(line.bookQuantity)}</strong><small>Đếm: {line.countedQuantity == null ? 'Chưa đếm' : formatDecimal(line.countedQuantity)}</small></td><td data-label="Chênh lệch / lý do" className="table-number">{formatDecimal(line.variance)}<small>{countReasons[line.reasonCode]}{line.reason && ` · ${line.reason}`}</small></td></> : <td data-label="Số lượng" className="table-number">{formatDecimal(row.quantity)}</td>}{prices && <td data-label={count ? 'Giá trị chênh lệch / đơn giá' : 'Thành tiền / đơn giá'} className="table-number"><strong>{formatDecimal(count ? line.varianceValue : row.lineTotal)} ₫</strong><small>Giá: {formatDecimal(row.unitCost)} ₫/{line.product.unitCode}</small></td>}</tr>);
        })}
      </tbody></table></div>
      {document.status === 'POSTED' && <div className="form-actions"><button type="button" className="button button-secondary" disabled={busy} onClick={() => setPreview('pdf')}><Eye size={15} aria-hidden="true" />Xem trước PDF</button><button type="button" className="button button-secondary" disabled={busy || downloading} onClick={pdf}>{downloading ? 'Đang tạo PDF…' : 'Tải PDF / in phiếu'}</button>{count && <button type="button" className="button button-secondary" disabled={busy} onClick={() => setPreview('xlsx')}><FileSpreadsheet size={15} aria-hidden="true" />Xem trước Excel</button>}{resource === 'receipts' && <button type="button" className="button button-secondary" onClick={() => setLabels(true)}><QrCode size={15} aria-hidden="true" />In tem các lô</button>}</div>}
      {preview && <Suspense fallback={<p role="status">Đang mở trình xem file…</p>}><FilePreviewDialog file={{ kind: preview, path: `/${resource}/${document.id}/${preview}`, name: `nongsan-${resource}-${document.id}.${preview}`, title: `${document.code} · ${document.warehouseName}` }} onClose={() => setPreview(null)} /></Suspense>}
      {labels && <Suspense fallback={<p role="status">Đang mở tem lô…</p>}><LotLabelDialog lots={document.lines.map(line => ({ id: line.lotId, batchCode: line.batchCode, product: line.product, manufacturedDate: line.manufacturedDate, expiryDate: line.expiryDate, locationCode: line.locationCode, warehouseId: document.warehouseId, warehouseName: document.warehouseName }))} onClose={() => setLabels(false)} /></Suspense>}
      {downloadError && <p className="error-message" role="alert">{downloadError}</p>}
      <div className="form-actions">{document.canEdit && <button className="button button-secondary" disabled={busy} onClick={onEdit}>Chỉnh sửa nháp</button>}{document.canPost && <button className="button button-primary" disabled={busy} onClick={() => onAction('post')}>Ghi sổ</button>}{(document.canEdit || document.canCancel) && <button className="button button-quiet" disabled={busy} onClick={() => onAction('cancel')}>Hủy phiếu</button>}</div>
      {document.requestId && <p className="form-hint">Phiếu lập từ yêu cầu xuất của khách hàng: không sửa trực tiếp. Mỗi lô sẽ xuất phải có phiếu kiểm tra chất lượng lúc xuất đạt thì mới ghi sổ được (xem mục Yêu cầu xuất của khách).</p>}
    </div>
  </section>;
}
