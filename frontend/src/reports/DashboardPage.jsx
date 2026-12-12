import { useState } from 'react';
import { Bell, ChevronRight, Clock3, FileDown, Leaf, PackagePlus, Warehouse } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useSession } from '../auth/SessionContext.jsx';
import { useApiQuery } from '../api/useApiQuery.js';
import { useWarehouseScope } from '../components/WarehouseScope.jsx';
import { canManageStock } from '../operations/operations.js';
import { RoleBadge } from '../components/RoleBadge.jsx';
import { formatTime } from './reports.js';
import { dashboardRange, shortDate } from './dashboard/dashboard.js';
import { useDashboardAnalytics } from './dashboard/useDashboardAnalytics.js';
import { buttonClass, Card, DashboardMessage, DashboardSkeleton, primaryButtonClass, RefreshButton, selectClass } from './dashboard/DashboardUI.jsx';
import { DashboardMetrics } from './dashboard/DashboardMetrics.jsx';
import { DashboardCharts } from './dashboard/DashboardCharts.jsx';
import { CriticalAlertTable } from './dashboard/CriticalAlertTable.jsx';
import { formatDecimal } from './reports.js';

function ExecutiveDashboard() {
  const { session } = useSession();
  const stock = useWarehouseScope();
  const [filters, setFilters] = useState({});
  const [preset, setPreset] = useState('month');
  const [selectedUnit, setSelectedUnit] = useState('');
  const query = useApiQuery(stock.warehouseId ? '/reports/dashboard' : null, { warehouseId: stock.warehouseId, ...filters });
  const data = query.data;
  const ready = Boolean(data && data.warehouseId === stock.warehouseId && !stock.loading && !query.loading && !query.error && !stock.error);
  const analytics = useDashboardAnalytics({ warehouseId: stock.warehouseId, fromDate: data?.fromDate, toDate: data?.toDate }, data?.generatedAt, ready);
  const units = [...new Set([...(data?.stockByUnit || []).map(row => row.unitCode), ...(data?.periodByUnit || []).map(row => row.unitCode)])];
  const unit = units.includes(selectedUnit) ? selectedUnit : units.includes('KG') ? 'KG' : units[0] || '';
  const alerts = data?.expiryBuckets.filter(row => ['EXPIRED', 'DAYS_0_6'].includes(row.bucket)).reduce((sum, row) => sum + row.lotCount, 0) || 0;

  function changePeriod(value) {
    setPreset(value);
    setFilters(dashboardRange(data.businessDate, value));
  }

  return <div className="executive-dashboard space-y-6">
    <div className="dashboard-kicker flex items-center gap-2 text-xs text-muted-foreground">
      <Leaf size={13} aria-hidden="true" /><span>Không gian quản trị</span>
      <ChevronRight size={12} aria-hidden="true" /><span className="font-medium text-foreground">Tổng quan</span>
    </div>
    <header className="dashboard-heading flex flex-wrap items-start justify-between gap-4">
      <div>
        <div className="mb-2 flex flex-wrap items-center gap-3">
          <h1 tabIndex={-1} className="text-2xl font-semibold tracking-tight sm:text-[28px]">Tổng quan điều hành</h1>
          <RoleBadge roleCodes={session.profile.roleCodes} className="dashboard-role" />
        </div>
        <p className="text-sm leading-6 text-muted-foreground">Theo dõi tồn kho và ưu tiên xử lý nông sản đúng thời điểm.</p>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <RefreshButton loading={query.loading || stock.loading} onClick={query.refresh} />
        <a href="#critical-alerts" className={buttonClass + ' relative px-3'} aria-label={'Xem cảnh báo: ' + alerts + ' lô'}>
          <Bell size={17} aria-hidden="true" />
          {ready && alerts > 0 && <span className="absolute -right-1 -top-1 min-w-4 rounded-full bg-amber-600 px-1 text-center text-[10px] font-semibold leading-4 text-white">{alerts}</span>}
        </a>
        <Link to="/nhap-kho" className={primaryButtonClass + ' dashboard-primary-action'}><PackagePlus size={16} aria-hidden="true" />Nhập kho</Link>
      </div>
    </header>
    <div className="flex flex-wrap items-end justify-between gap-4 rounded-xl border border-border bg-card p-4 shadow-sm">
      <div className="flex min-w-0 flex-wrap items-end gap-3">
        <div className="min-w-0">
          <label htmlFor="dashboard-warehouse" className="mb-1.5 flex items-center gap-1.5 text-xs font-medium text-muted-foreground"><Warehouse size={13} aria-hidden="true" />Kho đang theo dõi</label>
          <select id="dashboard-warehouse" className={selectClass + ' max-w-full sm:min-w-52'} disabled={stock.loading} value={stock.warehouseId} onChange={event => stock.setWarehouseId(event.target.value)}>
            {!stock.warehouses.length && <option value="">{stock.loading ? 'Đang tải kho…' : 'Chưa được cấp kho'}</option>}
            {stock.warehouses.map(row => <option key={row.id} value={row.id}>{row.code} · {row.name}</option>)}
          </select>
        </div>
        <div>
          <label htmlFor="dashboard-unit" className="mb-1.5 block text-xs font-medium text-muted-foreground">Đơn vị thống kê</label>
          <select id="dashboard-unit" className={selectClass} value={unit} disabled={!ready || !units.length} onChange={event => setSelectedUnit(event.target.value)}>
            {!units.length && <option value="">—</option>}
            {units.map(value => <option key={value}>{value}</option>)}
          </select>
        </div>
      </div>
      <div>
        <label htmlFor="dashboard-period" className="mb-1.5 block text-xs font-medium text-muted-foreground">Kỳ báo cáo</label>
        <select id="dashboard-period" value={preset} className={selectClass} disabled={!ready} onChange={event => changePeriod(event.target.value)}>
          <option value="month">Tháng này</option><option value="7">7 ngày gần nhất</option><option value="30">30 ngày gần nhất</option>
        </select>
      </div>
    </div>
    {stock.error
      ? <Card><DashboardMessage error title="Chưa tải được danh mục kho" onRetry={stock.retry}>{stock.error}</DashboardMessage></Card>
      : stock.loading || query.loading ? <DashboardSkeleton />
      : !stock.warehouseId ? <Card><DashboardMessage title="Chưa có kho được cấp">Liên hệ quản trị viên để được cấp quyền theo dõi kho.</DashboardMessage></Card>
      : query.error ? <Card><DashboardMessage error title="Chưa tải được tổng quan" onRetry={query.refresh}>{query.error}</DashboardMessage></Card>
      : ready && <>
        <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
          <span className="inline-flex items-center gap-1.5"><span className="h-1.5 w-1.5 rounded-full bg-emerald-600" />Tồn hiện tại · {shortDate(data.businessDate)}/{data.businessDate.slice(0, 4)}</span>
          <span className="inline-flex items-center gap-1.5"><Clock3 size={12} aria-hidden="true" />Kỳ {shortDate(data.fromDate)} – {shortDate(data.toDate)} · {data.toDate.slice(0, 4)}</span>
        </div>
        <DashboardMetrics data={data} unit={unit} series={analytics.data?.seriesByUnit[unit]} />
        <div><Card><div className="p-5"><h2 className="mb-3 text-sm font-medium text-muted-foreground">Top 5 nông sản tồn nhiều · {unit || 'Chưa có đơn vị'}</h2><ol className="space-y-2">{(data.topStock || []).filter(row => row.unitCode === unit).map((row, index) => <li key={row.productId} className="flex items-center justify-between gap-4 border-b border-zinc-100 pb-2 text-sm"><span className="min-w-0 break-words"><span className="mr-2 text-zinc-400">{index + 1}.</span>{row.name}<small className="block text-zinc-500">{row.code}</small></span><strong className="shrink-0 tabular-nums">{formatDecimal(row.quantityOnHand)} {row.unitCode}</strong></li>)}</ol>{!(data.topStock || []).some(row => row.unitCode === unit) && <p className="text-sm text-muted-foreground">Chưa có tồn cho đơn vị này.</p>}</div></Card></div>
        <DashboardCharts analytics={analytics} unit={unit} onRetry={query.refresh} />
        <CriticalAlertTable key={stock.warehouseId} warehouseId={stock.warehouseId} revision={data.generatedAt} />
        <div className="grid grid-cols-2 gap-3 rounded-xl border border-border bg-card p-4 text-xs sm:grid-cols-4">
          <div><span className="block text-muted-foreground">Phiếu nhập trong kỳ</span><strong className="mt-1 block text-lg font-semibold tabular-nums">{data.postedDocuments.receipts}</strong></div>
          <div><span className="block text-muted-foreground">Phiếu xuất trong kỳ</span><strong className="mt-1 block text-lg font-semibold tabular-nums">{data.postedDocuments.issues}</strong></div>
          <div><span className="block text-muted-foreground">Kiểm kê đã ghi sổ</span><strong className="mt-1 block text-lg font-semibold tabular-nums">{data.postedDocuments.stockCounts}</strong></div>
          <div><span className="block text-muted-foreground">Nông sản dưới ngưỡng</span><strong className="mt-1 block text-lg font-semibold tabular-nums">{data.lowStockProductCount}</strong></div>
        </div>
        <footer className="flex flex-wrap items-center justify-between gap-3 border-t border-border pt-4 text-[11px] text-muted-foreground">
          <span>Cập nhật {formatTime(data.generatedAt)} · Giờ Việt Nam</span>
          <Link to="/bao-cao" className="inline-flex min-h-9 items-center gap-1.5 text-primary hover:underline"><FileDown size={13} aria-hidden="true" />Báo cáo & xuất PDF/Excel</Link>
        </footer>
      </>}
  </div>;
}

export function DashboardPage() {
  const { session } = useSession();
  return canManageStock(session.profile)
    ? <ExecutiveDashboard />
    : <div className="executive-dashboard"><Card><h1 tabIndex={-1} className="sr-only">Tổng quan điều hành</h1><DashboardMessage title="Trang dành cho Quản lý và Quản trị viên">Bạn có thể xem số lượng trong <Link to="/bao-cao" className="text-primary underline">Báo cáo và cảnh báo</Link>.</DashboardMessage></Card></div>;
}
