export const documentTypes = {
  receipts: { title: 'Nhập kho', singular: 'phiếu nhập', path: '/nhap-kho', icon: '↓' },
  issues: { title: 'Xuất kho', singular: 'phiếu xuất', path: '/xuat-kho', icon: '↑' },
  'stock-counts': { title: 'Kiểm kê', singular: 'phiếu kiểm kê', path: '/kiem-ke', icon: '✓' },
};
export const documentStatuses = { DRAFT: 'Nháp', POSTED: 'Đã ghi sổ' };
export const documentStatus = document => document.isCancelled ? 'Nháp đã hủy' : documentStatuses[document.status];
export const qualityStatuses = { AVAILABLE: 'Đạt chất lượng', QUARANTINED: 'Đang cách ly', DAMAGED: 'Hư hỏng' };
export const canManageStock = profile => profile.roleCodes.some(role => ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER'].includes(role));
export const newReceiptLine = () => ({ productId: '', locationId: '', supplierLotCode: '', manufacturedDate: '', expiryDate: '', quantity: '', unitCost: '' });
export const newReceipt = (warehouseId) => ({ warehouseId, supplierId: '', note: '', lines: [newReceiptLine()] });
export const newIssueLine = () => ({ productId: '', quantity: '', allocations: [] });
export const newIssue = warehouseId => ({ warehouseId, customerId: '', allocationMode: 'AUTO', manualReason: '', note: '', lines: [newIssueLine()] });
export const countReasons = { NATURAL_LOSS: 'Hao hụt tự nhiên', DAMAGED: 'Hư hỏng', EXPIRED: 'Hết hạn', COUNT_ERROR: 'Sai số kiểm đếm', OTHER: 'Lý do khác' };
export function issuePayload(draft) {
  return { warehouseId: draft.warehouseId, customerId: draft.customerId, allocationMode: draft.allocationMode, manualReason: draft.manualReason || '', note: draft.note || '',
    lines: draft.lines.map(line => ({ productId: line.productId, quantity: line.quantity,
      ...(draft.allocationMode === 'MANUAL' && { allocations: (line.allocations || []).map(row => ({ lotId: row.lotId, locationId: row.locationId, quantity: row.quantity, balanceVersion: row.balanceVersion })) }) })),
    ...(draft.id && { expectedVersion: draft.version }) };
}
export function countPayload(draft) {
  return { expectedVersion: draft.version, note: draft.note || '', lines: draft.lines.map(line => ({ id: line.id, countedQuantity: line.countedQuantity ?? '', reasonCode: line.reasonCode || null, reason: line.reason || '' })) };
}
export function allocationSignature(lines) {
  return JSON.stringify(lines.flatMap(line => (line.allocations || []).map(row => `${line.productId}:${row.lotId}:${row.locationId}:${row.quantity}`)).sort());
}
export function receiptPayload(draft) {
  const keys = ['productId', 'locationId', 'supplierLotCode', 'manufacturedDate', 'expiryDate', 'quantity', 'unitCost'];
  return { warehouseId: draft.warehouseId, supplierId: draft.supplierId, note: draft.note || '',
    lines: draft.lines.map(line => Object.fromEntries(keys.map(key => [key, line[key] ?? '']))),
    ...(draft.id && { expectedVersion: draft.version }) };
}
export function variance(actual, book) {
  const valid = value => /^[0-9]{1,16}(\.[0-9]{1,3})?$/.test(value);
  if (!valid(actual) || !valid(book)) return '—';
  const scaled = value => { const [whole, fraction = ''] = value.split('.'); return BigInt(whole) * 1000n + BigInt(fraction.padEnd(3, '0')); };
  const delta = scaled(actual) - scaled(book);
  const magnitude = delta < 0n ? -delta : delta;
  return `${delta > 0n ? '+' : delta < 0n ? '-' : ''}${magnitude / 1000n}.${String(magnitude % 1000n).padStart(3, '0')}`;
}
