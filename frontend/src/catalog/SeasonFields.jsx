import { CalendarDays } from 'lucide-react';
import { ProductSeason } from './ProductSeason.jsx';
import { useVietnamMonth } from './useVietnamMonth.js';

export function SeasonFields({ draft, setDraft }) {
  const calendar = useVietnamMonth();
  const mode = draft.seasonMode || 'UNSPECIFIED';
  const months = draft.seasonMonths || [];
  function toggle(month) {
    setDraft(current => ({ ...current, seasonMonths: (current.seasonMonths || []).includes(month) ? current.seasonMonths.filter(value => value !== month) : [...(current.seasonMonths || []), month].sort((a, b) => a - b) }));
  }
  return <div className="season-fields">
    <h3><CalendarDays size={18} aria-hidden="true" />Lịch mùa vụ</h3>
    <p className="form-hint">Web tự cập nhật trạng thái theo tháng hiện tại ở Việt Nam. Chọn lịch phù hợp vùng trồng và nguồn cung. Lịch và ghi chú sẽ hiển thị công khai nếu sản phẩm được công khai.</p>
    <div className="field"><label htmlFor="catalog-seasonMode">Loại lịch mùa vụ</label><select id="catalog-seasonMode" value={mode} onChange={event => setDraft(current => ({ ...current, seasonMode: event.target.value, seasonMonths: [] }))}><option value="UNSPECIFIED">Chưa thiết lập</option><option value="YEAR_ROUND">Quanh năm</option><option value="MONTHLY">Theo các tháng cụ thể</option></select></div>
    {mode === 'MONTHLY' && <fieldset className="season-month-options"><legend>Các tháng vào mùa *</legend><div>{Array.from({ length: 12 }, (_, index) => index + 1).map(month => <label className="season-month-choice" key={month}><input type="checkbox" checked={months.includes(month)} onChange={() => toggle(month)} aria-label={`Tháng ${month}`} /><span>T{month}</span></label>)}</div><p className="form-hint" id="season-month-hint">Chọn ít nhất một tháng. Có thể chọn nhiều đợt hoặc chọn các tháng qua năm, ví dụ 11, 12, 1, 2.</p></fieldset>}
    <div className="field"><label htmlFor="catalog-seasonNote">Thông tin mùa vụ / vùng trồng</label><textarea id="catalog-seasonNote" maxLength={500} rows={3} value={draft.seasonNote || ''} onChange={event => setDraft(current => ({ ...current, seasonNote: event.target.value }))} placeholder="Ví dụ: Vụ chính tại vùng trồng của nhà cung cấp; thời gian có thể thay đổi theo thời tiết." /></div>
    <div className="season-preview"><span>Xem trước · tháng hiện tại</span><ProductSeason product={draft} calendar={calendar} detail /></div>
  </div>;
}
