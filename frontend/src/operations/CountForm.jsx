import { useState } from 'react';
import { ClipboardCheck, TrendingDown, TrendingUp } from 'lucide-react';
import { NumberField, ProductLabel } from './StockFields.jsx';
import { countReasons, variance } from './operations.js';
import { countProgress } from './workflow.js';
import { formatDecimal } from '../reports/reports.js';
import { RecordCode } from '../components/RecordCode.jsx';

export function CountForm({ draft, setDraft }) {
  const [filter, setFilter] = useState('all');
  const progress = countProgress(draft.lines);
  const change = (index, field, value) => setDraft(current => ({ ...current, lines: current.lines.map((line, at) => {
    if (at !== index) return line;
    const next = { ...line, [field]: value };
    if (field === 'countedQuantity' && variance(value, line.bookQuantity).startsWith('+') && !['COUNT_ERROR', 'OTHER'].includes(line.reasonCode)) next.reasonCode = '';
    return next;
  }) }));
  const rows = draft.lines.map((line, index) => ({ line, index, delta: variance(line.countedQuantity ?? '', line.bookQuantity) })).filter(row => filter === 'all' || (filter === 'pending' ? row.delta === '—' : !['—', '0.000'].includes(row.delta)));
  return <>
    <div className="count-progress-cards">
      <div><ClipboardCheck size={18} aria-hidden="true" /><strong>{progress.filled} / {progress.total}</strong><span>Dòng đã đếm</span></div>
      <div><strong>{progress.pending}</strong><span>Dòng chưa hoàn tất</span></div>
      <div><TrendingDown size={18} aria-hidden="true" /><strong>{progress.negative}</strong><span>Dòng giảm so với sổ</span></div>
      <div><TrendingUp size={18} aria-hidden="true" /><strong>{progress.positive}</strong><span>Dòng tăng so với sổ</span></div>
    </div>
    <progress className="count-progress" max={progress.total || 1} value={progress.filled} aria-label="Tiến độ kiểm kê" />
    <p className="form-hint">Có thể lưu nháp để tiếp tục sau. Dòng chưa đếm được giữ trống. Chỉ ghi sổ khi đã đếm đủ và số sổ sách vẫn hợp lệ.</p>
    {progress.missingReasons > 0 && <p className="count-reason-warning" role="status">{progress.missingReasons} dòng chênh lệch chưa đủ lý do hoặc giải thích.</p>}
    <div className="operation-tabs" role="group" aria-label="Lọc dòng kiểm kê">{[['all', 'Tất cả'], ['pending', 'Chưa hoàn tất'], ['changed', 'Có chênh lệch']].map(([value, label]) => <button type="button" key={value} aria-pressed={filter === value} className={'button ' + (filter === value ? 'button-primary' : 'button-secondary')} onClick={() => setFilter(value)}>{label}</button>)}</div>
    {!rows.length && <p className="notice" role="status">Không có dòng phù hợp với bộ lọc.</p>}
    {rows.map(({ line, index, delta }) => <fieldset className="operation-line" key={line.id}>
      <legend>Dòng kiểm kê {index + 1}</legend><ProductLabel product={line.product} />
      <div className="form-hint"><RecordCode value={line.batchCode} /><span> · {line.locationCode} · HSD {line.expiryDate}</span></div>
      <div className="operation-grid">
        <div className="count-book"><span>Sổ sách</span><strong>{formatDecimal(line.bookQuantity)} {line.product.unitCode}</strong><span className={'count-variance ' + (delta.startsWith('-') ? 'is-negative' : delta.startsWith('+') ? 'is-positive' : '')}>Chênh lệch: {delta.startsWith('+') ? '+' + formatDecimal(delta.slice(1)) : formatDecimal(delta)}</span></div>
        <NumberField id={'count-actual-' + index} label="Số đếm thực tế" value={line.countedQuantity} required={false} onChange={value => change(index, 'countedQuantity', value)} />
        <div className="field"><label htmlFor={'count-reason-' + index}>Lý do chênh lệch{!['—', '0.000'].includes(delta) && ' *'}</label><select id={'count-reason-' + index} value={line.reasonCode || ''} required={!['—', '0.000'].includes(delta)} onChange={event => change(index, 'reasonCode', event.target.value)}><option value="">Chọn lý do khi có chênh lệch</option>{Object.entries(countReasons).filter(([code]) => !delta.startsWith('+') || ['COUNT_ERROR', 'OTHER'].includes(code)).map(([code, label]) => <option value={code} key={code}>{label}</option>)}</select></div>
        <div className="field"><label htmlFor={'count-explanation-' + index}>Giải thích{line.reasonCode === 'OTHER' && Boolean(line.countedQuantity) && ' *'}</label><textarea id={'count-explanation-' + index} maxLength={500} required={line.reasonCode === 'OTHER' && Boolean(line.countedQuantity)} value={line.reason || ''} onChange={event => change(index, 'reason', event.target.value)} /></div>
      </div>
    </fieldset>)}
  </>;
}
