import { useId } from 'react';
import { Area, AreaChart, Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { formatDecimal } from '../reports.js';
import { shortDate } from './dashboard.js';
import { Badge, Card, DashboardMessage, DashboardSkeleton, SectionHeading } from './DashboardUI.jsx';

const axis = { fontSize: 12, fill: 'var(--muted)' };

function QuantityTooltip({ active, payload, label, unit }) {
  if (!active || !payload?.length) return null;
  return <div className="rounded-lg border border-border bg-card p-3 text-xs shadow-md"><p className="mb-2 font-medium">Ngày {shortDate(label)}</p>{payload.map(row => <p key={row.dataKey} className="flex items-center justify-between gap-5 py-0.5"><span>{row.name}</span><strong className="tabular-nums">{formatDecimal(row.payload[row.dataKey === 'receivedPlot' ? 'received' : 'issued'])} {unit}</strong></p>)}</div>;
}

function FlowChart({ rows, unit }) {
  const gradient = useId().replace(/:/g, '');
  const values = rows.map(row => ({ ...row, receivedPlot: Number(row.received), issuedPlot: Number(row.issued) }));
  const hasMovements = values.some(row => row.receivedPlot || row.issuedPlot);
  if (!hasMovements) return <DashboardMessage title="Chưa có nhập/xuất trong kỳ">Ghi sổ chứng từ hoặc chọn một kỳ khác để xem diễn biến.</DashboardMessage>;
  return <>
    <div className="mt-5 h-64 min-w-0 overflow-hidden px-2 sm:px-4" role="group" aria-label={`Biểu đồ nhập và xuất kho theo ngày, đơn vị ${unit}`}>
      <ResponsiveContainer width="100%" height="100%" minWidth={0} initialDimension={{ width: 320, height: 256 }}>
        <AreaChart data={values} margin={{ top: 12, right: 10, left: 0, bottom: 0 }} accessibilityLayer>
          <defs><linearGradient id={`${gradient}-in`} x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="var(--dashboard-chart-in)" stopOpacity={0.2} /><stop offset="100%" stopColor="var(--dashboard-chart-in)" stopOpacity={0.01} /></linearGradient><linearGradient id={`${gradient}-out`} x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="var(--dashboard-chart-out)" stopOpacity={0.14} /><stop offset="100%" stopColor="var(--dashboard-chart-out)" stopOpacity={0.01} /></linearGradient></defs>
          <CartesianGrid vertical={false} stroke="var(--border)" strokeDasharray="3 4" />
          <XAxis dataKey="date" tickFormatter={shortDate} tickLine={false} axisLine={false} minTickGap={28} tick={axis} dy={8} />
          <YAxis tickLine={false} axisLine={false} tick={axis} width={48} tickFormatter={value => new Intl.NumberFormat('vi-VN', { notation: 'compact', maximumFractionDigits: 1 }).format(value)} />
          <Tooltip content={<QuantityTooltip unit={unit} />} />
          <Area type="linear" dataKey="receivedPlot" name="Nhập kho" stroke="var(--dashboard-chart-in)" strokeWidth={2} fill={`url(#${gradient}-in)`} isAnimationActive={false} />
          <Area type="linear" dataKey="issuedPlot" name="Xuất kho" stroke="var(--dashboard-chart-out)" strokeDasharray="4 3" strokeWidth={2} fill={`url(#${gradient}-out)`} isAnimationActive={false} />
        </AreaChart>
      </ResponsiveContainer>
    </div>
    <details className="mx-5 mb-4 text-xs text-muted-foreground"><summary className="cursor-pointer py-2 hover:text-primary">Xem số liệu theo ngày</summary><div className="max-h-52 overflow-auto rounded-lg border border-border"><table className="w-full border-collapse text-left"><caption className="sr-only">Nhập xuất từng ngày ({unit})</caption><thead><tr className="bg-muted"><th scope="col" className="p-2">Ngày</th><th scope="col" className="p-2">Nhập</th><th scope="col" className="p-2">Xuất</th></tr></thead><tbody>{rows.map(row => <tr key={row.date} className="border-t border-border"><th scope="row" className="p-2 font-normal">{shortDate(row.date)}</th><td className="p-2 tabular-nums">{formatDecimal(row.received)}</td><td className="p-2 tabular-nums">{formatDecimal(row.issued)}</td></tr>)}</tbody></table></div></details>
  </>;
}

function LossChart({ rows, unit }) {
  const applicable = rows.filter(row => row.rate !== null);
  if (!applicable.length) return <DashboardMessage title="Chưa đủ dữ liệu tính tỷ lệ">Mẫu số bằng 0 được hiển thị là không áp dụng.</DashboardMessage>;
  return <>
    <div className="mt-5 h-64 min-w-0 overflow-hidden px-2 sm:px-4" role="group" aria-label={`Tỷ lệ hao hụt theo nhóm nông sản, đơn vị ${unit}`}>
      <ResponsiveContainer width="100%" height="100%" minWidth={0} initialDimension={{ width: 320, height: 256 }}>
        <BarChart data={applicable} layout="vertical" margin={{ top: 8, right: 28, left: 0, bottom: 0 }} accessibilityLayer>
          <CartesianGrid horizontal={false} stroke="var(--border)" strokeDasharray="3 4" />
          <XAxis type="number" tickFormatter={value => `${value}%`} tick={axis} axisLine={false} tickLine={false} />
          <YAxis type="category" dataKey="name" width={100} tick={axis} tickLine={false} axisLine={false} tickFormatter={value => value.length > 16 ? `${value.slice(0, 15)}…` : value} />
          <Tooltip cursor={{ fill: 'var(--soft)' }} formatter={value => [`${formatDecimal(value)}%`, 'Tỷ lệ hao hụt']} contentStyle={{ borderRadius: 8, borderColor: 'var(--border)', fontSize: 12 }} />
          <Bar dataKey="rate" name="Tỷ lệ hao hụt" fill="var(--dashboard-chart-in)" radius={[0, 4, 4, 0]} maxBarSize={24} isAnimationActive={false} />
        </BarChart>
      </ResponsiveContainer>
    </div>
    <details className="mx-5 mb-4 text-xs text-muted-foreground"><summary className="cursor-pointer py-2 hover:text-primary">Xem tỷ lệ và lượng hao hụt</summary><ul className="m-0 list-none space-y-2 p-0 pt-2">{rows.map(row => <li key={row.categoryId} className="flex flex-wrap justify-between gap-2"><span>{row.name}</span><span>{row.rate === null ? 'Không áp dụng' : `${formatDecimal(row.rate)}%`} · {formatDecimal(row.lossQuantity)} {unit}</span></li>)}</ul></details>
  </>;
}

export function DashboardCharts({ analytics, unit, onRetry }) {
  const state = analytics.loading ? <DashboardSkeleton charts /> : analytics.error ? <DashboardMessage error title="Chưa tải được biểu đồ" onRetry={onRetry}>{analytics.error}</DashboardMessage> : null;
  return <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-5">
    <Card className="lg:col-span-3"><SectionHeading title="Nhập – xuất kho" description={`Biến động đã ghi sổ theo ngày · ${unit || 'Chưa có đơn vị'}`}><div className="flex items-center gap-3 pt-1 text-xs text-muted-foreground"><span className="flex items-center gap-1.5"><span className="dashboard-in-marker h-2 w-2 rounded-full" />Nhập</span><span className="flex items-center gap-1.5"><span className="dashboard-out-marker h-0.5 w-3 border-t-2 border-dashed" />Xuất</span></div></SectionHeading>{state || <FlowChart rows={analytics.data?.seriesByUnit[unit] || []} unit={unit} />}</Card>
    <Card className="lg:col-span-2"><SectionHeading title="Hao hụt theo nhóm" description="Tỷ lệ trên lượng sẵn có trong kỳ"><Badge>{unit || '—'}</Badge></SectionHeading>{state || <LossChart rows={analytics.data?.lossByCategory.filter(row => row.unitCode === unit) || []} unit={unit} />}</Card>
  </div>;
}
