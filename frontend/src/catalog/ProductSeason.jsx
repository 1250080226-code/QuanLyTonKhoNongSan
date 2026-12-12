import { CalendarDays, Leaf } from 'lucide-react';
import { seasonSummary } from './seasonality.js';
import './seasonality.css';

export function ProductSeason({ product, calendar, detail = false, compact = false }) {
  const season = seasonSummary(product, calendar.month);
  return <div className={`product-season${compact ? ' product-season--compact' : ''}`} role="group" aria-label={`Mùa vụ của ${product.name || 'sản phẩm'}`}>
    <div className="product-season-heading"><span className={`season-badge season-badge--${season.status.toLowerCase()}`}><Leaf size={14} aria-hidden="true" />{season.label}</span><span className="season-current"><CalendarDays size={14} aria-hidden="true" />Tháng {calendar.month}/{calendar.year}</span></div>
    {!compact && <>
      <p className="season-schedule">{season.status === 'UNSPECIFIED' ? season.schedule : <>Mùa vụ: <strong>{season.schedule}</strong></>}</p>
      {product.seasonNote && <p className="season-note">{product.seasonNote}</p>}
      {detail && <>
        {season.status !== 'UNSPECIFIED' && <><ol className="season-calendar" aria-label="Lịch mùa vụ 12 tháng">{Array.from({ length: 12 }, (_, index) => index + 1).map(month => <li key={month} className={`${season.months.includes(month) ? 'season-month--active' : ''}${calendar.month === month ? ' season-month--current' : ''}`} aria-current={calendar.month === month ? 'date' : undefined} aria-label={`Tháng ${month}: ${season.months.includes(month) ? 'vào mùa' : 'ngoài mùa'}${calendar.month === month ? ', tháng hiện tại' : ''}`}>T{month}</li>)}</ol><p className="season-legend">Ô xanh: vào mùa · Viền đậm: tháng hiện tại</p></>}
        <p className="season-disclaimer">Lịch do đơn vị cung cấp, có thể khác theo vùng trồng và thời tiết. Thông tin mùa vụ không thể hiện số lượng hàng còn trong kho.</p>
      </>}
    </>}
  </div>;
}
