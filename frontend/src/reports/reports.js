export const reportKinds = {
  inventory: 'Tồn kho hiện tại', expiry: 'Hàng cận hạn / hết hạn', 'low-stock': 'Dưới tồn tối thiểu', period: 'Nhập – xuất – tồn theo kỳ', losses: 'Hao hụt và điều chỉnh',
};
export const expiryLabels = { EXPIRED: 'Đã hết hạn', DAYS_0_6: 'Còn 0–6 ngày', DAYS_7_14: 'Còn 7–14 ngày', DAYS_15_29: 'Còn 15–29 ngày', DAYS_30_PLUS: 'Còn từ 30 ngày' };
export const emptyReportFilters = { productId: '', locationId: '', fromDate: '', toDate: '', qualityStatus: '', withinDays: '30', includeExpired: false, reasonCode: '' };
export function reportParams(mode, warehouseId, filters, page = 0, size = 20) {
  const result = { warehouseId, page, size };
  const copy = key => { if (filters[key] !== '' && filters[key] != null) result[key] = filters[key]; };
  copy('productId'); if (mode !== 'low-stock') copy('locationId');
  if (['period', 'losses', 'dashboard'].includes(mode)) { copy('fromDate'); copy('toDate'); }
  if (['inventory', 'expiry'].includes(mode)) copy('qualityStatus');
  if (mode === 'expiry') { copy('withinDays'); result.includeExpired = Boolean(filters.includeExpired); }
  if (mode === 'losses') copy('reasonCode');
  return result;
}
export function formatDecimal(value) {
  if (value === null || value === undefined) return '—';
  const raw = String(value);
  if (!/^-?[0-9]+([.][0-9]+)?$/.test(raw)) return raw;
  const sign = raw.startsWith('-') ? '-' : '';
  const [whole, fraction] = (sign ? raw.slice(1) : raw).split('.');
  const grouped = new Intl.NumberFormat('vi-VN').format(BigInt(whole));
  // Bỏ số 0 thừa ở phần thập phân: "40.000" (40 kg) → "40", "12.500" → "12,5". Tránh đọc nhầm "40,000" thành bốn mươi nghìn.
  const trimmed = fraction?.replace(/0+$/, '');
  return trimmed ? `${sign}${grouped},${trimmed}` : `${sign}${grouped}`;
}
export function formatTime(value) { return value ? new Date(value).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' }) : '—'; }
