import { qualityStatuses } from '../operations/operations.js';

const qualityClasses = { AVAILABLE: 'is-good', QUARANTINED: 'is-quarantined', DAMAGED: 'is-damaged' };
export const vietnamToday = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());
/** Lô đã qua hạn sử dụng (so với ngày nghiệp vụ của server nếu có, nếu không thì ngày hôm nay giờ Việt Nam). */
export const isExpired = (expiryDate, businessDate) => Boolean(expiryDate) && expiryDate < (businessDate || vietnamToday());

/**
 * Trạng thái chất lượng; nếu truyền expiryDate và lô đã hết hạn thì hiện "Hết hạn – không xuất được"
 * để không bị hiểu nhầm là lô còn xuất được (trạng thái chất lượng và hạn dùng là hai thuộc tính riêng).
 */
export function QualityBadge({ status, className = '', expiryDate, businessDate }) {
  if (status !== 'DAMAGED' && isExpired(expiryDate, businessDate)) return <span className={`quality-badge is-damaged ${className}`} title={'Trạng thái chất lượng: ' + (qualityStatuses[status] || status)}>Hết hạn – không xuất được</span>;
  return <span className={`quality-badge ${qualityClasses[status] || 'is-unknown'} ${className}`}>{qualityStatuses[status] || status || 'Chưa xác định'}</span>;
}

/** Lý do "Xuất được = 0" khi vẫn còn tồn vật lý. */
export function blockedReason(row, businessDate) {
  if (isExpired(row.expiryDate, businessDate)) return 'hết hạn';
  if (row.qualityStatus === 'QUARANTINED') return 'đang cách ly';
  if (row.qualityStatus === 'DAMAGED') return 'hư hỏng';
  return '';
}
