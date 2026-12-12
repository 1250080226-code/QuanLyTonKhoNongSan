import { useState } from 'react';
import { CalendarClock, ChevronLeft, ChevronRight, CircleAlert, SlidersHorizontal } from 'lucide-react';
import { useApiQuery } from '../../api/useApiQuery.js';
import { ProductLabel } from '../../operations/StockFields.jsx';
import { QualityBadge } from '../../components/QualityBadge.jsx';
import { RecordCode } from '../../components/RecordCode.jsx';
import { formatDecimal } from '../reports.js';
import { Badge, buttonClass, Card, DashboardMessage, DashboardSkeleton, ReportLink, SectionHeading, selectClass } from './DashboardUI.jsx';

function ExpiryBadge({ days }) {
  return <Badge tone={days < 0 ? 'neutral' : days <= 2 ? 'red' : 'amber'}>{days < 0 ? <CircleAlert size={12} aria-hidden="true" /> : <CalendarClock size={12} aria-hidden="true" />}{days < 0 ? `Quá hạn ${-days} ngày` : days === 0 ? 'Đến hạn hôm nay' : `Còn ${days} ngày`}</Badge>;
}

export function CriticalAlertTable({ warehouseId, revision }) {
  const [days, setDays] = useState('7');
  const [includeExpired, setIncludeExpired] = useState(true);
  const [page, setPage] = useState(0);
  const query = useApiQuery('/reports/expiry', { warehouseId, withinDays: Number(days), includeExpired, page, size: 5, revision });
  const data = query.data;
  return <Card id="critical-alerts" tabIndex={-1} className="scroll-mt-24 overflow-hidden">
    <SectionHeading title="Lô hàng cần chú ý" description="Ưu tiên hạn gần nhất · chỉ hiển thị lô còn tồn vật lý"><ReportLink /></SectionHeading>
    <div className="mt-4 flex flex-wrap items-center gap-x-4 gap-y-3 border-b border-border px-5 pb-4">
      <div className="flex items-center gap-2"><SlidersHorizontal size={15} aria-hidden="true" className="text-muted-foreground" /><label htmlFor="dashboard-expiry-days" className="text-xs text-muted-foreground">Hạn còn dưới</label><select id="dashboard-expiry-days" className={`${selectClass} sm:h-9`} value={days} onChange={event => { setDays(event.target.value); setPage(0); }}>{[7, 15, 30].map(value => <option value={value} key={value}>{value} ngày</option>)}</select></div>
      <label className="flex min-h-11 cursor-pointer items-center gap-2 text-xs text-muted-foreground"><input type="checkbox" className="h-4 w-4 accent-emerald-700" checked={includeExpired} onChange={event => { setIncludeExpired(event.target.checked); setPage(0); }} />Kèm lô đã hết hạn</label>
    </div>
    {query.loading ? <DashboardSkeleton charts /> : query.error ? <DashboardMessage error title="Chưa tải được danh sách lô" onRetry={query.refresh}>{query.error}</DashboardMessage> : !data?.content.length ? <DashboardMessage title="Không có lô rủi ro trong phạm vi lọc">Bạn có thể mở rộng số ngày để kiểm tra các lô khác.</DashboardMessage> : <div className="readable-table-wrap" role="region" aria-label="Bảng lô cận hạn và hết hạn">
      <table className="data-table readable-table"><caption className="sr-only">Lô rủi ro, sắp xếp theo hạn sử dụng tăng dần</caption>
        <colgroup><col className="table-product-column" /><col className="table-lot-column" /><col /><col /><col /></colgroup>
        <thead className="bg-zinc-50 text-muted-foreground"><tr><th scope="col">Nông sản</th><th scope="col">Mã lô / vị trí</th><th scope="col">Hạn / cảnh báo</th><th scope="col" className="table-number">Tồn kho</th><th scope="col">Chất lượng</th></tr></thead>
        <tbody>{data.content.map(row => <tr key={`${row.lotId}:${row.locationId}`} className="border-t border-border transition-colors hover:bg-zinc-50/80"><td><ProductLabel product={row.product} /></td><td data-label="Mã lô / vị trí"><RecordCode value={row.batchCode} /><small>{row.locationCode}</small></td><td data-label="Hạn / cảnh báo"><div className="table-cell-stack"><time dateTime={row.expiryDate}>{row.expiryDate}</time><ExpiryBadge days={row.daysToExpiry} /></div></td><td data-label="Tồn kho" className="table-number">{formatDecimal(row.quantityOnHand)} {row.product.unitCode}</td><td data-label="Chất lượng"><QualityBadge status={row.qualityStatus} /></td></tr>)}</tbody>
      </table>
    </div>}
    {data && !query.loading && !query.error && <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border px-5 py-3"><p className="text-xs text-muted-foreground" aria-live="polite">{data.totalElements ? `${page * 5 + 1}–${Math.min((page + 1) * 5, data.totalElements)} / ${data.totalElements} dòng` : '0 dòng'}<span className="ml-2 hidden sm:inline">Mỗi dòng là một lô tại một vị trí.</span></p><div className="flex items-center gap-2"><button type="button" className={`${buttonClass} min-h-11 px-2.5 py-1.5`} disabled={page === 0} onClick={() => setPage(value => value - 1)} aria-label="Trang lô trước"><ChevronLeft size={16} aria-hidden="true" /></button><span className="text-xs tabular-nums">{data.totalPages ? page + 1 : 0} / {data.totalPages}</span><button type="button" className={`${buttonClass} min-h-11 px-2.5 py-1.5`} disabled={page + 1 >= data.totalPages} onClick={() => setPage(value => value + 1)} aria-label="Trang lô sau"><ChevronRight size={16} aria-hidden="true" /></button></div></div>}
  </Card>;
}
