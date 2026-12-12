const formatter = new Intl.DateTimeFormat('en-GB', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: 'numeric' });

export function vietnamMonth(date = new Date()) {
  const parts = Object.fromEntries(formatter.formatToParts(date).map(part => [part.type, part.value]));
  return { year: Number(parts.year), month: Number(parts.month) };
}

export function nextVietnamMonthDelay(date = new Date()) {
  const { year, month } = vietnamMonth(date);
  return Math.max(1, Date.UTC(year, month, 1) - 7 * 60 * 60 * 1000 - date.getTime());
}

export function seasonSummary(product, month) {
  const months = Array.isArray(product.seasonMonths)
    ? [...new Set(product.seasonMonths.filter(value => Number.isInteger(value) && value >= 1 && value <= 12))].sort((a, b) => a - b) : [];
  if (product.seasonMode === 'YEAR_ROUND') return { status: 'YEAR_ROUND', label: 'Quanh năm', schedule: 'Tháng 1 – 12', months: Array.from({ length: 12 }, (_, i) => i + 1) };
  if (product.seasonMode !== 'MONTHLY' || !months.length) return { status: 'UNSPECIFIED', label: 'Chưa có lịch mùa vụ', schedule: 'Đơn vị chưa thiết lập lịch mùa vụ.', months: [] };
  const inSeason = months.includes(month);
  return { status: inSeason ? 'IN_SEASON' : 'OFF_SEASON', label: inSeason ? 'Đang vào mùa' : 'Ngoài mùa', schedule: 'Tháng ' + months.join(', '), months };
}
