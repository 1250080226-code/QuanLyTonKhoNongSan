// Nhãn và hàm dựng dữ liệu cho xuất kho theo yêu cầu khách hàng và kiểm tra chất lượng.
export const requestStatuses = {
  CHO_DUYET: 'Chờ duyệt', DA_DUYET: 'Đã duyệt · giữ hàng', DANG_SOAN: 'Đang soạn hàng', DA_XUAT: 'Đã xuất',
  HOAN_TAT: 'Hoàn tất', TU_CHOI: 'Từ chối', DA_HUY: 'Đã hủy',
};
export const requestStatusTone = { CHO_DUYET: 'is-near', DA_DUYET: 'is-good', DANG_SOAN: 'is-near', DA_XUAT: 'is-good', HOAN_TAT: 'is-good', TU_CHOI: 'is-danger', DA_HUY: 'is-expired' };
export const grades = { LOAI_1: 'Loại 1', LOAI_2: 'Loại 2' };
export const paymentStatuses = { CHUA_TT: 'Chưa thanh toán', DA_TT: 'Đã thanh toán' };
export const paymentMethods = { TIEN_MAT: 'Tiền mặt', CHUYEN_KHOAN: 'Chuyển khoản', KHAC: 'Khác' };
/** Số tiền người dùng gõ có thể có dấu chấm/khoảng trắng phân cách hàng nghìn: "1.250.000" → "1250000"; giữ phần thập phân sau dấu phẩy. */
export function normalizeMoney(value) {
  const text = String(value ?? '').trim().replace(/[\s.]/g, '').replace(',', '.');
  return /^[0-9]{1,16}(\.[0-9]{1,2})?$/.test(text) ? text : null;
}
export function paymentPayload(request, form) {
  return { expectedVersion: request.version, amount: normalizeMoney(form.amount) ?? form.amount, method: form.method, note: (form.note ?? '').trim() || null };
}
export const formatMoney = value => value == null ? '—' : Number(value).toLocaleString('vi-VN', { maximumFractionDigits: 2 }) + ' ₫';
export const checkTypes = { NHAP: 'Lúc nhập kho', DINH_KY: 'Định kỳ khi lưu kho', XUAT: 'Trước khi xuất' };
export const checkResults = { DAT: 'Đạt', KHONG_DAT: 'Không đạt' };
export const failureActions = { HA_CAP: 'Hạ cấp (loại 1 → loại 2)', CACH_LY: 'Cách ly chờ kiểm tra lại', HUY: 'Hủy (hư hỏng)' };
export const scheduleStates = { EXPIRED: 'Hết hạn – lập kiểm kê hủy', NEVER: 'Chưa kiểm tra', NEVER_OVERDUE: 'Chưa kiểm tra · quá hạn', OVERDUE: 'Quá hạn kiểm tra', DUE_TODAY: 'Đến hạn hôm nay', OK: 'Trong hạn' };
export const scheduleTone = { EXPIRED: 'is-danger', NEVER: 'is-near', NEVER_OVERDUE: 'is-danger', OVERDUE: 'is-danger', DUE_TODAY: 'is-near', OK: 'is-good' };
export const storageBuckets = { '0_7': '0–7 ngày', '8_30': '8–30 ngày', OVER_30: 'Trên 30 ngày' };
// Nội dung kiểm tra theo kế hoạch: cảm quan, hạn dùng, hạng/quy cách, khối lượng, bao bì/nhãn.
export const criteria = [
  { code: 'MAU_SAC', label: 'Màu sắc', group: 'Cảm quan' },
  { code: 'DO_TUOI', label: 'Độ tươi', group: 'Cảm quan' },
  { code: 'MUI', label: 'Mùi', group: 'Cảm quan' },
  { code: 'DAP_NAT', label: 'Dập nát', group: 'Cảm quan' },
  { code: 'NAM_MOC', label: 'Nấm mốc', group: 'Cảm quan' },
  { code: 'SAU_MOT', label: 'Sâu mọt', group: 'Cảm quan' },
  { code: 'HAN_SU_DUNG', label: 'Hạn sử dụng còn lại', group: 'Hạn dùng' },
  { code: 'HANG_QUY_CACH', label: 'Đúng hạng / quy cách / độ chín', group: 'Quy cách' },
  { code: 'KHOI_LUONG', label: 'Khối lượng thực tế (cân lại)', group: 'Khối lượng' },
  { code: 'BAO_BI_NHAN', label: 'Bao bì và nhãn đúng mã lô', group: 'Bao bì' },
];
export const criterionLabel = Object.fromEntries(criteria.map(row => [row.code, row.label]));

export const newRequestLine = () => ({ productId: '', quantity: '', grade: '', minShelfLifeDays: '', ripeness: '', packaging: '', otherRequirements: '' });
export const newRequest = warehouseId => ({ warehouseId, customerId: '', desiredDate: '', deliveryAddress: '', note: '', lines: [newRequestLine()] });
const optionalText = value => (value ?? '').trim() || null;

export function requestPayload(draft) {
  return {
    warehouseId: draft.warehouseId, customerId: draft.customerId, desiredDate: draft.desiredDate,
    deliveryAddress: optionalText(draft.deliveryAddress), note: optionalText(draft.note),
    lines: draft.lines.map(line => ({
      productId: line.productId, quantity: line.quantity, grade: line.grade || null,
      minShelfLifeDays: line.minShelfLifeDays === '' || line.minShelfLifeDays == null ? null : Number(line.minShelfLifeDays),
      ripeness: optionalText(line.ripeness), packaging: optionalText(line.packaging), otherRequirements: optionalText(line.otherRequirements),
    })),
  };
}
/** Mặc định duyệt bằng min(số lượng yêu cầu, tồn khả dụng còn trống). */
export function defaultApproval(request) {
  return Object.fromEntries(request.lines.map(line => {
    const free = line.availability?.freeQuantity ?? '0';
    return [line.id, Number(free) < Number(line.requestedQuantity) ? trimDecimal(free) : trimDecimal(line.requestedQuantity)];
  }));
}
export function isPartialApproval(request, approved) {
  return request.lines.some(line => Number(approved[line.id] || 0) < Number(line.requestedQuantity));
}
export function approvalPayload(request, approved, note) {
  return { expectedVersion: request.version, note: optionalText(note), lines: request.lines.map(line => ({ lineId: line.id, approvedQuantity: approved[line.id] ?? '0' })) };
}
export const trimDecimal = value => {
  const text = String(value ?? '');
  return text.includes('.') ? text.replace(/0+$/, '').replace(/\.$/, '') : text;
};
export function requirementText(line) {
  return [line.grade && grades[line.grade], line.minShelfLifeDays != null && `HSD còn ≥ ${line.minShelfLifeDays} ngày`, line.ripeness && `Độ chín: ${line.ripeness}`,
    line.packaging && `Đóng gói: ${line.packaging}`, line.otherRequirements].filter(Boolean).join(' · ') || 'Không có yêu cầu riêng';
}

export const newCheck = (lot, checkType = 'DINH_KY', requestId = '') => ({
  lotId: lot.lotId ?? lot.id, lotVersion: lot.lotVersion ?? lot.version ?? '', batchCode: lot.batchCode, product: lot.product,
  checkType, requestId, grade: '', failureAction: '', sampleRate: '10', weighedQuantity: '', temperature: '', humidity: '', note: '',
  criteria: criteria.map(row => ({ code: row.code, value: '', passed: true })),
});
export const checkPassed = draft => draft.criteria.every(row => row.passed);
export function checkPayload(draft) {
  const passed = checkPassed(draft);
  return {
    lotId: draft.lotId, checkType: draft.checkType, requestId: draft.checkType === 'XUAT' ? draft.requestId : null, expectedLotVersion: draft.lotVersion,
    grade: draft.grade || null, failureAction: passed ? null : (draft.failureAction || null),
    sampleRate: optionalText(draft.sampleRate), weighedQuantity: optionalText(draft.weighedQuantity), temperature: optionalText(draft.temperature), humidity: optionalText(draft.humidity),
    note: optionalText(draft.note), criteria: draft.criteria.map(row => ({ code: row.code, value: optionalText(row.value), passed: row.passed })),
  };
}
/** Ngày trước, giờ sau, không hiện giây: 20/11/2026 16:36. */
export const formatTime = value => {
  if (!value) return '—';
  const date = new Date(value), zone = { timeZone: 'Asia/Ho_Chi_Minh' };
  return date.toLocaleDateString('vi-VN', { ...zone, day: '2-digit', month: '2-digit', year: 'numeric' }) + ' ' + date.toLocaleTimeString('vi-VN', { ...zone, hour: '2-digit', minute: '2-digit' });
};
