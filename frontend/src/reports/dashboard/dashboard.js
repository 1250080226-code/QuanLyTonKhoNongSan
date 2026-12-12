const scale = 1000n;
const scaled = value => {
  const raw = String(value ?? '0');
  if (!/^-?\d+(\.\d{1,3})?$/.test(raw)) throw new Error('Số lượng trong báo cáo không hợp lệ.');
  const [whole, fraction = ''] = raw.replace('-', '').split('.');
  return (raw.startsWith('-') ? -1n : 1n) * (BigInt(whole) * scale + BigInt(fraction.padEnd(3, '0')));
};
const decimal = value => {
  const magnitude = value < 0n ? -value : value;
  return `${value < 0n ? '-' : ''}${magnitude / scale}.${String(magnitude % scale).padStart(3, '0')}`;
};
const vietnamDay = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' });
const nextDay = day => new Date(Date.parse(`${day}T00:00:00Z`) + 86400000).toISOString().slice(0, 10);

export function dashboardRange(businessDate, preset) {
  const from = new Date(`${businessDate}T00:00:00Z`);
  if (preset === 'month') from.setUTCDate(1);
  else from.setUTCDate(from.getUTCDate() - Number(preset) + 1);
  return { fromDate: from.toISOString().slice(0, 10), toDate: businessDate };
}

export class DashboardDataError extends Error {}

export async function loadDashboardPages(api, path, params, signal) {
  const rows = [];
  for (let page = 0; page < 50; page++) {
    signal?.throwIfAborted();
    const { data } = await api.get(path, { params: { ...params, page, size: 100 }, signal });
    if (!Array.isArray(data.content) || !Number.isInteger(data.totalPages) || !Number.isFinite(data.totalElements)) {
      throw new DashboardDataError('Không đọc được dữ liệu biểu đồ. Vui lòng thử lại.');
    }
    if (data.totalElements > 5000 || rows.length + data.content.length > 5000) {
      throw new DashboardDataError('Lịch sử kho quá lớn để tổng hợp biểu đồ tại đây. Bạn vẫn có thể xem báo cáo chi tiết.');
    }
    rows.push(...data.content);
    if (page + 1 >= data.totalPages) return rows;
  }
  throw new DashboardDataError('Lịch sử kho quá lớn để tổng hợp biểu đồ tại đây.');
}

export async function loadDashboardAnalytics(api, params, signal) {
  const [movements, periodRows, products, categories] = await Promise.all([
    loadDashboardPages(api, '/inventory/movements', { warehouseId: params.warehouseId }, signal),
    loadDashboardPages(api, '/reports/period', params, signal),
    loadDashboardPages(api, '/products', {}, signal),
    loadDashboardPages(api, '/categories', {}, signal),
  ]);
  return buildDashboardAnalytics({ ...params, movements, periodRows, products, categories });
}

export function buildDashboardAnalytics({ fromDate, toDate, movements, periodRows, products, categories }) {
  const days = [];
  for (let day = fromDate; day <= toDate && days.length < 366; day = nextDay(day)) days.push(day);
  const units = [...new Set([...periodRows.map(row => row.product.unitCode), ...movements.map(row => row.product.unitCode)])].sort();
  const seriesByUnit = {};
  for (const unit of units) {
    let balance = periodRows.filter(row => row.product.unitCode === unit).reduce((sum, row) => sum + scaled(row.openingQuantity), 0n);
    const byDay = new Map(days.map(date => [date, { received: 0n, issued: 0n, adjustment: 0n }]));
    for (const row of movements) {
      if (row.product.unitCode !== unit) continue;
      const point = byDay.get(vietnamDay.format(new Date(row.occurredAt)));
      if (!point) continue;
      const delta = scaled(row.quantityDelta);
      if (row.type === 'RECEIPT') point.received += delta;
      else if (row.type === 'ISSUE') point.issued -= delta;
      else point.adjustment += delta;
    }
    seriesByUnit[unit] = days.map(date => {
      const point = byDay.get(date);
      balance += point.received - point.issued + point.adjustment;
      return { date, received: decimal(point.received), issued: decimal(point.issued), balance: decimal(balance) };
    });
  }
  const productGroups = new Map(products.map(row => [row.id, row.categoryId]));
  const categoryNames = new Map(categories.map(row => [row.id, row.name]));
  const groups = new Map();
  for (const row of periodRows) {
    const categoryId = productGroups.get(row.product.id) || 'unclassified';
    const key = `${categoryId}:${row.product.unitCode}`;
    const group = groups.get(key) || { categoryId, name: categoryNames.get(categoryId) || 'Chưa phân nhóm', unitCode: row.product.unitCode, loss: 0n, denominator: 0n };
    group.loss += scaled(row.lossQuantity);
    group.denominator += scaled(row.openingQuantity) + scaled(row.receivedQuantity) + scaled(row.positiveAdjustment);
    groups.set(key, group);
  }
  const lossByCategory = [...groups.values()].map(({ loss, denominator, ...group }) => ({
    ...group, lossQuantity: decimal(loss),
    rate: denominator <= 0n ? null : Number((loss * 10000n + denominator / 2n) / denominator) / 100,
  })).sort((a, b) => (b.rate ?? -1) - (a.rate ?? -1) || a.name.localeCompare(b.name, 'vi'));
  return { seriesByUnit, lossByCategory };
}

export const shortDate = value => value ? `${value.slice(8, 10)}/${value.slice(5, 7)}` : '—';
