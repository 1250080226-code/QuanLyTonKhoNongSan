// Nạp bộ dữ liệu demo sạch cho kho DEMO01 QUA API của web (đúng mọi quy tắc nghiệp vụ, không ghi thẳng SQL).
// Chạy sau reset-demo01.sql, khi backend đang chạy:
//   PowerShell:  $env:NONGSAN_ADMIN_PASSWORD='...'; node database/sample-data/demo-v18/seed-demo.mjs
// Mật khẩu chỉ đọc từ biến môi trường, không lưu vào file. Ngày nhập/hạn dùng tính theo NGÀY CHẠY script.
const API = process.env.NONGSAN_API || 'http://127.0.0.1:8080/api/v1';
const USER = process.env.NONGSAN_ADMIN_USERNAME || 'admin';
const PASSWORD = process.env.NONGSAN_ADMIN_PASSWORD;
if (!PASSWORD) throw new Error('Thiếu biến môi trường NONGSAN_ADMIN_PASSWORD.');

const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());
const day = offset => { const d = new Date(today + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + offset); return d.toISOString().slice(0, 10); };
const key = () => crypto.randomUUID();

const login = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: USER, password: PASSWORD }) })).json();
if (!login.accessToken) throw new Error('Đăng nhập thất bại: ' + (login.message || ''));
const auth = { Authorization: 'Bearer ' + login.accessToken };
async function call(method, path, body, headers = {}) {
  const response = await fetch(API + path, { method, headers: { ...auth, ...headers, ...(body && { 'Content-Type': 'application/json' }) }, body: body && JSON.stringify(body) });
  const text = await response.text(); const data = text ? JSON.parse(text) : null;
  if (!response.ok) throw new Error(`${method} ${path} → ${response.status}: ${data?.message || text}`);
  return data;
}
const all = async path => { const data = await call('GET', path + (path.includes('?') ? '&' : '?') + 'size=100'); return data.content || data; };

const warehouse = (await all('/warehouses')).find(row => row.code === 'DEMO01');
if (!warehouse) throw new Error('Không thấy kho DEMO01.');
const W = warehouse.id;
if ((await call('GET', `/receipts?warehouseId=${W}&size=1`)).totalElements > 0) throw new Error('Kho DEMO01 còn dữ liệu giao dịch. Chạy reset-demo01.sql trước.');
const byCode = rows => Object.fromEntries(rows.map(row => [row.code, row]));
const P = byCode(await all('/products')), S = byCode(await all('/suppliers')), C = byCode(await all('/customers')), L = byCode(await all(`/locations?warehouseId=${W}`));
const log = (...args) => console.log('•', ...args);

// Chu kỳ kiểm tra định kỳ theo nhóm hàng: rau quả tươi 2 ngày, hạt/ngũ cốc 7 ngày.
for (const row of await call('GET', '/quality-checks/intervals')) {
  const days = { DEMO_RAU_CU: 2, DEMO_TRAI_CAY: 2, DEMO_HAT: 7, DEMO_NGU_COC: 7 }[row.code];
  if (days) await call('PATCH', `/quality-checks/intervals/${row.categoryId}`, { days });
}
log('Đặt chu kỳ kiểm tra: trái cây/rau củ 2 ngày, hạt/ngũ cốc 7 ngày');

// 1) Nhập kho: 5 phiếu, ghi sổ.
const receipts = [
  ['DEMO_NCC01', 'Gạo và ngũ cốc vụ mới', [['DEMO_SP001', 'DEMO_A01', -10, 120, '300', '28000.00', 'LOAI_1'], ['DEMO_SP001', 'DEMO_A01', -40, 92, '200', '27000.00', 'LOAI_1'], ['DEMO_SP002', 'DEMO_A02', -15, 101, '150', '32000.00', 'LOAI_1']]],
  ['DEMO_NCC03', 'Hạt và gia vị', [['DEMO_SP003', 'DEMO_A03', -20, 193, '120', '95000.00', 'LOAI_1'], ['DEMO_SP004', 'DEMO_A04', -10, 56, '80', '150000.00', 'LOAI_1'], ['DEMO_SP005', 'DEMO_A05', -30, 132, '40', '120000.00', 'LOAI_2']]],
  ['DEMO_NCC06', 'Xoài cát Hòa Lộc 3 đợt hái', [['DEMO_SP006', 'DEMO_B01', -3, 7, '60', '45000.00', 'LOAI_1'], ['DEMO_SP006', 'DEMO_B01', -1, 15, '50', '47000.00', 'LOAI_1'], ['DEMO_SP006', 'DEMO_B01', -2, 10, '20', '40000.00', null]]],
  ['DEMO_NCC07', 'Thanh long và chuối', [['DEMO_SP007', 'DEMO_B02', -2, 12, '50', '25000.00', 'LOAI_1'], ['DEMO_SP008', 'DEMO_B03', -4, 4, '40', '18000.00', 'LOAI_1'], ['DEMO_SP008', 'DEMO_B03', -1, 11, '40', '16000.00', 'LOAI_2']]],
  ['DEMO_NCC09', 'Rau củ', [['DEMO_SP009', 'DEMO_B04', -1, 6, '30', '12000.00', 'LOAI_1'], ['DEMO_SP010', 'DEMO_B05', -5, 30, '100', '22000.00', 'LOAI_1']]],
];
const lots = {};
for (const [supplier, note, lines] of receipts) {
  const body = { warehouseId: W, supplierId: S[supplier].id, note: '[Demo V18] ' + note,
    lines: lines.map(([product, location, made, expiry, quantity, unitCost]) => ({ productId: P[product].id, locationId: L[location].id, supplierLotCode: null, manufacturedDate: day(made), expiryDate: day(expiry), quantity, unitCost })) };
  const receipt = await call('POST', '/receipts', body, { 'Idempotency-Key': key() });
  const posted = await call('POST', `/receipts/${receipt.id}/post`, { expectedVersion: receipt.version });
  posted.lines.forEach((line, index) => { const grade = lines[index][6]; (lots[lines[index][0]] ||= []).push({ id: line.lotId, batchCode: line.batchCode, grade, expiry: line.expiryDate }); });
  log('Nhập', posted.code.slice(0, 14) + '…', note);
}

// 2) Kiểm tra lúc nhập + phân hạng (chừa 1 lô xoài CHƯA phân hạng để demo).
const criteria = ['MAU_SAC', 'DO_TUOI', 'MUI', 'DAP_NAT', 'NAM_MOC', 'SAU_MOT', 'HAN_SU_DUNG', 'HANG_QUY_CACH', 'KHOI_LUONG', 'BAO_BI_NHAN'];
const lotVersion = async id => (await call('GET', `/lots/${id}`)).version;
async function check(lot, type, { requestId = null, grade = null, fail = null, action = null, note = null } = {}) {
  return call('POST', '/quality-checks', { lotId: lot, checkType: type, requestId, expectedLotVersion: await lotVersion(lot), grade, failureAction: action,
    sampleRate: '10', weighedQuantity: null, temperature: type === 'DINH_KY' ? '12.5' : null, humidity: type === 'DINH_KY' ? '85' : null, note,
    criteria: criteria.map(code => ({ code, value: code === fail ? 'Phát hiện vấn đề trên mẫu' : null, passed: code !== fail })) });
}
for (const list of Object.values(lots)) for (const lot of list) if (lot.grade) await check(lot.id, 'NHAP', { grade: lot.grade });
log('Kiểm tra nhập và phân hạng các lô (1 lô xoài để chưa phân hạng)');

// 3) Kiểm tra định kỳ: thanh long bị nấm mốc → cách ly.
await check(lots.DEMO_SP007[0].id, 'DINH_KY', { fail: 'NAM_MOC', action: 'CACH_LY', note: 'Đốm nấm trên 12% mẫu, cách ly chờ kiểm tra lại' });
log('Kiểm tra định kỳ thanh long: không đạt → cách ly');

// 4) Phiếu xuất trực tiếp (cách cũ) + kiểm kê hao hụt khoai lang.
const direct = await call('POST', '/issues', { warehouseId: W, customerId: C.DEMO_KH02.id, allocationMode: 'AUTO', manualReason: '', note: '[Demo V18] Xuất bổ sung cho cửa hàng', lines: [{ productId: P.DEMO_SP001.id, quantity: '30' }] }, { 'Idempotency-Key': key() });
await call('POST', `/issues/${direct.id}/post`, { expectedVersion: direct.version });
log('Xuất trực tiếp 30 kg gạo ST25 (FEFO lấy lô hạn sớm hơn)');
const count = await call('POST', '/stock-counts', { warehouseId: W, productId: P.DEMO_SP010.id, note: '[Demo V18] Kiểm kê khoai lang' }, { 'Idempotency-Key': key() });
const counted = await call('PATCH', `/stock-counts/${count.id}`, { expectedVersion: count.version, note: '[Demo V18] Kiểm kê khoai lang', lines: count.lines.map(line => ({ id: line.id, countedQuantity: '98', reasonCode: 'NATURAL_LOSS', reason: 'Hao hụt do mất nước' })) });
await call('POST', `/stock-counts/${count.id}/post`, { expectedVersion: counted.version });
log('Kiểm kê khoai lang: hao hụt 2 kg');

// 5) Đơn yêu cầu xuất ở các bước khác nhau để demo.
const request = (customer, desired, address, note, lines) => call('POST', '/issue-requests', { warehouseId: W, customerId: C[customer].id, desiredDate: day(desired), deliveryAddress: address, note: '[Demo V18] ' + note,
  lines: lines.map(([product, quantity, grade = null, minShelfLifeDays = null, ripeness = null, packaging = null]) => ({ productId: P[product].id, quantity, grade, minShelfLifeDays, ripeness, packaging, otherRequirements: null })) });
const approve = (r, quantities, note = null) => call('POST', `/issue-requests/${r.id}/approve`, { expectedVersion: r.version, note, lines: r.lines.map((line, i) => ({ lineId: line.id, approvedQuantity: quantities[i] })) });

// Đơn 1 – HOÀN TẤT + đã thanh toán (xem truy xuất nguồn gốc).
let r1 = await request('DEMO_KH01', 1, 'Chợ đầu mối Bình Điền', 'Đại lý lấy gạo định kỳ', [['DEMO_SP001', '100', 'LOAI_1', 60, null, 'Bao 25 kg']]);
r1 = await approve(r1, ['100']);
let created = await call('POST', `/issue-requests/${r1.id}/issue`, { expectedVersion: r1.version, allocationMode: 'AUTO' });
for (const lot of created.request.pickList?.lots || (await call('GET', `/issue-requests/${r1.id}`)).pickList.lots) await check(lot.lotId, 'XUAT', { requestId: r1.id });
await call('POST', `/issues/${created.issue.id}/post`, { expectedVersion: created.issue.version });
r1 = await call('GET', `/issue-requests/${r1.id}`);
r1 = await call('POST', `/issue-requests/${r1.id}/payment`, { expectedVersion: r1.version, amount: '3200000', method: 'CHUYEN_KHOAN', note: 'UNC demo 0001' });
await call('POST', `/issue-requests/${r1.id}/complete`, { expectedVersion: r1.version });
log('Đơn 1 (KH01, gạo 100 kg): hoàn tất, đã thanh toán');

// Đơn 2 – ĐANG SOẠN HÀNG: chờ kiểm tra xuất + ghi sổ (làm tiếp khi demo).
let r2 = await request('DEMO_KH06', 2, '12 Nguyễn Trãi, Q.1', 'Cửa hàng trái cây cần xoài loại 1', [['DEMO_SP006', '40', 'LOAI_1', 3, 'Chín 70%', 'Thùng 10 kg']]);
r2 = await approve(r2, ['40']);
await call('POST', `/issue-requests/${r2.id}/issue`, { expectedVersion: r2.version, allocationMode: 'AUTO' });
log('Đơn 2 (KH06, xoài 40 kg loại 1): đang soạn hàng, chờ kiểm tra xuất');

// Đơn 3 – ĐÃ DUYỆT, chưa soạn (đang giữ hàng; demo phiếu xuất trực tiếp không lấy được phần giữ).
let r3 = await request('DEMO_KH03', 3, 'Siêu thị An Nhiên, Thủ Đức', 'Siêu thị đặt cà phê', [['DEMO_SP003', '80', 'LOAI_1', 90, null, 'Bao 20 kg']]);
await approve(r3, ['80']);
log('Đơn 3 (KH03, cà phê 80 kg): đã duyệt, đang giữ hàng');

// Đơn 4 – CHỜ DUYỆT, đủ hàng (demo duyệt).
await request('DEMO_KH05', 2, 'Đại lý Hương Việt, Q.7', 'Đại lý cần khoai lang và bắp', [['DEMO_SP010', '50', 'LOAI_1', 5], ['DEMO_SP009', '10', null, 2, null, 'Túi 5 kg']]);
log('Đơn 4 (KH05, khoai lang + bắp): chờ duyệt, đủ hàng');

// Đơn 5 – CHỜ DUYỆT, thiếu hàng (demo duyệt một phần): hạt điều chỉ có 80 kg.
await request('DEMO_KH08', 4, 'Cửa hàng Nông Trại, Q.3', 'Cần hạt điều số lượng lớn', [['DEMO_SP004', '100', 'LOAI_1']]);
log('Đơn 5 (KH08, hạt điều 100 kg > tồn 80 kg): chờ duyệt, thiếu hàng');

console.log(`\nXong. Ngày nghiệp vụ ${today}. Mở http://127.0.0.1:5173 (Ctrl+F5).`);
