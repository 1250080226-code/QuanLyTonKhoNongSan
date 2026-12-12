import { AlertCircle, ArrowRight, Inbox, LoaderCircle, RefreshCw } from 'lucide-react';
import { Link } from 'react-router-dom';

export const buttonClass = 'inline-flex min-h-11 min-w-11 items-center justify-center gap-2 rounded-lg border border-border bg-card px-3.5 py-2 text-sm font-medium text-foreground shadow-sm transition-colors hover:bg-muted disabled:cursor-not-allowed disabled:opacity-50 sm:min-h-10';
export const primaryButtonClass = `${buttonClass} border-transparent bg-primary text-primary-foreground hover:bg-emerald-800`;
export const selectClass = 'h-11 min-w-0 rounded-lg border border-border bg-card px-3 text-sm text-foreground shadow-sm focus-visible:ring-2 focus-visible:ring-emerald-600 sm:h-10';

export function Card({ children, className = '', ...props }) {
  return <section className={`min-w-0 rounded-xl border border-border bg-card text-foreground shadow-sm ${className}`} {...props}>{children}</section>;
}

export function Badge({ children, tone = 'neutral', className = '', nowrap = true }) {
  const tones = {
    neutral: 'border-zinc-200 bg-zinc-100 text-zinc-700',
    green: 'border-emerald-200 bg-emerald-50 text-emerald-800',
    amber: 'border-amber-200 bg-amber-50 text-amber-800',
    red: 'border-rose-200 bg-rose-50 text-rose-800',
  };
  return <span className={`inline-flex max-w-full items-center gap-1.5 rounded-md border px-2 py-0.5 text-xs font-medium ${nowrap ? 'whitespace-nowrap' : ''} ${tones[tone]} ${className}`}>{children}</span>;
}

export function DashboardMessage({ title, children, error = false, onRetry }) {
  const Icon = error ? AlertCircle : Inbox;
  return <div className="flex min-h-52 flex-col items-center justify-center gap-3 p-6 text-center" role={error ? 'alert' : 'status'}>
    <span className={`flex h-11 w-11 items-center justify-center rounded-full ${error ? 'bg-rose-50 text-rose-700' : 'bg-muted text-muted-foreground'}`}><Icon size={20} aria-hidden="true" /></span>
    <div><h3 className="text-sm font-semibold">{title}</h3><p className="mt-1 max-w-sm text-sm text-muted-foreground">{children}</p></div>
    {onRetry && <button type="button" className={buttonClass} onClick={onRetry}><RefreshCw size={15} aria-hidden="true" />Thử lại</button>}
  </div>;
}

export function DashboardSkeleton({ charts = false }) {
  return <div role="status" aria-label="Đang tải dữ liệu tổng quan" aria-busy="true" className={charts ? 'p-6' : 'grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4'}>
    {Array.from({ length: charts ? 1 : 4 }, (_, index) => <div key={index} className="rounded-xl border border-border bg-card p-5 motion-safe:animate-pulse"><div className="h-3 w-28 rounded bg-zinc-100" /><div className={`mt-5 rounded bg-zinc-100 ${charts ? 'h-52 w-full' : 'h-8 w-3/4'}`} /><div className="mt-4 h-3 w-1/2 rounded bg-zinc-100" /></div>)}
    <span className="sr-only">Đang tải…</span>
  </div>;
}

export function SectionHeading({ title, description, children }) {
  return <div className="flex flex-wrap items-start justify-between gap-3 p-5 pb-0"><div className="min-w-0"><h2 className="text-base font-semibold tracking-tight">{title}</h2><p className="mt-1 text-xs leading-5 text-muted-foreground">{description}</p></div>{children}</div>;
}

export function ReportLink() {
  return <Link to="/bao-cao" className="inline-flex min-h-11 items-center gap-1.5 text-xs font-medium text-primary hover:underline sm:min-h-9">Xem báo cáo<ArrowRight size={14} aria-hidden="true" /></Link>;
}

export function RefreshButton({ loading, onClick }) {
  return <button type="button" onClick={onClick} disabled={loading} className={buttonClass}><span className="sr-only">Làm mới dữ liệu</span>{loading ? <LoaderCircle size={16} className="motion-safe:animate-spin" aria-hidden="true" /> : <RefreshCw size={16} aria-hidden="true" />}<span aria-hidden="true" className="hidden sm:inline">Làm mới</span></button>;
}
