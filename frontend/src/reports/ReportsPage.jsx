import { lazy, Suspense, useEffect, useState } from 'react';
import { Eye } from 'lucide-react';
import { useSession } from '../auth/SessionContext.jsx';
import { useApiQuery } from '../api/useApiQuery.js';
import { downloadApiFile } from '../api/download.js';
import { QueryState, Pagination } from '../components/QueryState.jsx';
import { useStockOptions } from '../operations/useStockOptions.js';
import { WarehouseFilter } from '../operations/StockFields.jsx';
import { canManageStock } from '../operations/operations.js';
import { ReportFilters } from './ReportFilters.jsx';
import { ReportTable, ReportSummary } from './ReportTable.jsx';
import { reportKinds, reportParams, emptyReportFilters, formatTime } from './reports.js';
import { FilterPanel } from '../components/FilterPanel.jsx';
const FilePreviewDialog = lazy(() => import('./FilePreviewDialog.jsx').then(module => ({ default: module.FilePreviewDialog })));

export function ReportsPage() {
  const { session, api } = useSession();
  const manager = canManageStock(session.profile);
  const stock = useStockOptions();
  const [mode, setMode] = useState('inventory');
  const [filters, setFilters] = useState(emptyReportFilters);
  const [page, setPage] = useState(0);
  const [exporting, setExporting] = useState(false);
  const [error, setError] = useState('');
  const [preview, setPreview] = useState(null);
  const params = reportParams(mode, stock.warehouseId, filters, page);
  const query = useApiQuery(stock.warehouseId ? `/reports/${mode}` : null, params);
  useEffect(() => { setPage(0); setFilters(emptyReportFilters); setError(''); }, [stock.warehouseId, mode]);
  async function download() {
    setExporting(true); setError('');
    try { await downloadApiFile(api, `/reports/${mode}.xlsx`, reportParams(mode, stock.warehouseId, filters), `nongsan-${mode}.xlsx`); }
    catch (failure) { setError(failure.message); }
    finally { setExporting(false); }
  }
  return <>
    {preview && <Suspense fallback={<p role="status">Đang mở trình xem file…</p>}><FilePreviewDialog file={preview} onClose={() => setPreview(null)} /></Suspense>}
    <div className="page-heading"><div><span className="eyebrow">ĐỐI CHIẾU KHO</span><h1 tabIndex={-1}>Báo cáo và cảnh báo</h1><p className="muted">Số liệu theo kho, sản phẩm và đơn vị; giá trị dựa trên giá nhập của từng lô.</p></div>{manager && <div className="form-actions"><button type="button" className="button button-secondary" disabled={exporting || query.loading || !stock.warehouseId || !query.data} onClick={() => setPreview({ kind: 'xlsx', path: `/reports/${mode}.xlsx`, params: reportParams(mode, stock.warehouseId, filters), name: `nongsan-${mode}.xlsx`, title: `${reportKinds[mode]} · ${query.data.warehouseName}` })}><Eye size={15} aria-hidden="true" />Xem trước Excel</button><button className="button button-primary" disabled={exporting || query.loading || !stock.warehouseId || !query.data} onClick={download}>{exporting ? 'Đang tạo Excel…' : 'Tải Excel'}</button></div>}</div>
    <WarehouseFilter stock={stock} disabled={exporting} />
    <div className="operation-tabs" role="group" aria-label="Loại báo cáo">{Object.entries(reportKinds).filter(([key]) => manager || !['period', 'losses'].includes(key)).map(([key, label]) => <button type="button" key={key} className={`button ${key === mode ? 'button-primary' : 'button-secondary'}`} aria-pressed={key === mode} disabled={exporting} onClick={() => setMode(key)}>{label}</button>)}</div>
    <FilterPanel title="Bộ lọc báo cáo" description="Chọn nông sản, vị trí và điều kiện tra cứu" activeCount={Object.entries(filters).filter(([key, value]) => value !== emptyReportFilters[key]).length}><ReportFilters key={`${stock.warehouseId}:${mode}`} mode={mode} options={stock.options} disabled={stock.loading || exporting} onApply={value => { setFilters(value); setPage(0); }} /></FilterPanel>
    {error && <p className="error-message" role="alert">{error}</p>}
    {query.data && <p className="page-footnote">{query.data.warehouseName} · Ngày nghiệp vụ {query.data.businessDate}{query.data.fromDate && ` · Kỳ ${query.data.fromDate} đến ${query.data.toDate}`} · Cập nhật {formatTime(query.data.generatedAt)} (giờ Việt Nam).</p>}
    {mode === 'losses' && <p className="form-hint">Hao hụt gồm giảm do tự nhiên, hư hỏng và hết hạn. Sai số kiểm đếm/lý do khác được trình bày riêng.</p>}
    {mode === 'period' && <p className="form-hint">Tỷ lệ hao hụt = hao hụt / (tồn đầu + nhập + điều chỉnh tăng) × 100. Mẫu số bằng 0 hiển thị Không áp dụng.</p>}
    <section className="panel report-results" aria-label="Kết quả báo cáo" aria-busy={query.loading}><div className="panel-heading"><h2>{reportKinds[mode]}</h2><button type="button" className="button button-quiet" onClick={query.refresh}>Làm mới</button></div><QueryState query={query}>{!query.data?.content.length ? <div className="empty-state"><h3>Chưa có dữ liệu phù hợp</h3><p>Thay đổi bộ lọc hoặc ghi sổ chứng từ để phát sinh số liệu.</p></div> : <ReportTable mode={mode} rows={query.data.content} />}</QueryState><Pagination data={query.data} page={page} onChange={setPage} loading={query.loading} /></section>
    {!query.loading && query.data && <ReportSummary mode={mode} data={query.data} />}
  </>;
}
