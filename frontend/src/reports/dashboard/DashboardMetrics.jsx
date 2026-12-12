import { Banknote, Boxes, CalendarClock, CircleHelp, Scale, TrendingDown } from 'lucide-react';
import { formatDecimal } from '../reports.js';
import { Badge } from './DashboardUI.jsx';

function Sparkline({ rows }) {
  if (!rows?.length) return null;
  const values = rows.map(row => Number(row.balance));
  const min = Math.min(...values), range = Math.max(...values) - min || 1;
  const points = values.map((value, index) => `${index * 90 / Math.max(1, values.length - 1)},${26 - (value - min) * 22 / range}`).join(' ');
  return <svg viewBox="0 0 92 30" className="h-8 w-24 shrink-0 text-primary" role="img" aria-label="Tồn cuối ngày trong kỳ"><polyline points={points} fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" /></svg>;
}

function MetricCard({ title, value, unit, icon, hint, badge, tone = 'neutral', trend }) {
  const Icon = icon;
  return <article className="dashboard-metric min-w-0 rounded-xl border border-border bg-card p-5 shadow-sm transition-shadow hover:shadow-md">
    <div className="flex items-center justify-between gap-3"><h2 className="dashboard-metric-label text-xs font-medium text-muted-foreground">{title}</h2><span className="dashboard-metric-icon"><Icon size={17} strokeWidth={1.7} aria-hidden="true" /></span></div>
    <div className="mt-4 flex min-h-10 flex-wrap items-baseline gap-1.5"><strong className="min-w-0 max-w-full break-words text-2xl font-semibold leading-tight tracking-tight tabular-nums 2xl:text-[1.7rem]">{value}</strong><span className="text-xs font-medium text-muted-foreground">{unit}</span></div>
    <div className="mt-3 flex min-h-8 flex-wrap items-center justify-between gap-2"><Badge tone={tone} nowrap={false}>{badge}</Badge>{trend && <Sparkline rows={trend} />}</div>
    <p className="mt-2 text-xs leading-5 text-muted-foreground">{hint}</p>
  </article>;
}

export function DashboardMetrics({ data, unit, series }) {
  const stock = data.stockByUnit.find(row => row.unitCode === unit);
  const period = data.periodByUnit.find(row => row.unitCode === unit);
  const near = data.expiryBuckets.find(row => row.bucket === 'DAYS_0_6')?.lotCount ?? 0;
  const expired = data.expiryBuckets.find(row => row.bucket === 'EXPIRED')?.lotCount ?? 0;
  return <div className="dashboard-metrics grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4" aria-label="Chỉ số quản trị kho">
    <MetricCard title="Tổng giá trị tồn kho" value={formatDecimal(data.inventoryValue)} unit="₫" icon={Banknote} badge="Giá vốn thực tế" tone="green" hint="Tồn vật lý, gồm cả hàng bị chặn xuất." />
    <MetricCard title="Tổng lượng tồn kho" value={stock ? formatDecimal(stock.physicalQuantity) : '—'} unit={unit} icon={Scale} badge={<><Boxes size={12} aria-hidden="true" />{stock ? `Có thể xuất ${formatDecimal(stock.eligibleQuantity)}` : 'Chưa có tồn'}</>} hint={series?.length ? 'Đường biểu diễn: tồn cuối ngày trong kỳ.' : 'Số lượng theo đơn vị đang chọn.'} trend={series} />
    <MetricCard title="Tỷ lệ hao hụt trong kỳ" value={period?.lossRate != null ? formatDecimal(period.lossRate) : '—'} unit="%" icon={TrendingDown} badge={period?.lossRate != null ? `${formatDecimal(period.lossQuantity)} ${unit} hao hụt` : <><CircleHelp size={12} aria-hidden="true" />Không áp dụng</>} tone={Number(period?.lossRate) > 0 ? 'amber' : 'neutral'} hint="Hao hụt / (đầu kỳ + nhập + điều chỉnh tăng)." />
    <MetricCard title="Lô cận hạn sử dụng" value={formatDecimal(near)} unit="lô" icon={CalendarClock} badge={near ? 'Còn dưới 7 ngày' : 'Không có lô cận hạn'} tone={near ? 'amber' : 'green'} hint={expired ? `Ngoài ra có ${expired} lô đã hết hạn còn tồn.` : 'Lô hết hạn được theo dõi riêng trong bảng.'} />
  </div>;
}
