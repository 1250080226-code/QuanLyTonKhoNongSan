import { variance } from './operations.js';

export const draftFingerprint = draft => JSON.stringify(draft, (key, value) => key === '_preview' ? undefined : value);

export function expiryState(expiryDate, businessDate) {
  const valid = value => typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value);
  if (!valid(expiryDate) || !valid(businessDate)) return { kind: 'unknown', days: null, label: 'Hạn chưa xác định' };
  const days = Math.round((Date.parse(`${expiryDate}T00:00:00Z`) - Date.parse(`${businessDate}T00:00:00Z`)) / 86400000);
  return days < 0 ? { kind: 'expired', days, label: 'Hết hạn' } : days < 7 ? { kind: 'near', days, label: days === 0 ? 'Đến hạn hôm nay' : `Cận hạn · ${days} ngày` } : { kind: 'good', days, label: `Tốt · ${days} ngày` };
}

export function countProgress(lines) {
  const result = { total: lines.length, filled: 0, pending: 0, negative: 0, positive: 0, unchanged: 0, missingReasons: 0 };
  for (const line of lines) {
    const delta = variance(line.countedQuantity ?? '', line.bookQuantity);
    if (delta === '—') { result.pending++; continue; }
    result.filled++;
    if (delta === '0.000') result.unchanged++;
    else {
      if (delta.startsWith('-')) result.negative++; else result.positive++;
      if (!line.reasonCode || (line.reasonCode === 'OTHER' && !line.reason?.trim())) result.missingReasons++;
    }
  }
  return result;
}

export function lotLabelData(lot) {
  if (!/^[1-9][0-9]*$/.test(lot.id) || !lot.batchCode) throw new Error('Chưa có mã lô hợp lệ để in tem.');
  return {
    qr: JSON.stringify({ version: 1, type: 'NONGSAN_LOT', lotId: lot.id, batchCode: lot.batchCode, warehouseId: lot.warehouseId }),
    barcode: `LOT:${lot.id}`,
  };
}
