import { it } from 'node:test';
import assert from 'node:assert/strict';
import { countProgress, draftFingerprint, expiryState, lotLabelData } from './workflow.js';
import { findNavigation, navigationFor } from '../components/navigation.js';

it('keeps only warehouse operations after finance and approvals are retired', () => {
  for (const role of ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER', 'ROLE_STAFF']) {
    const profile = { roleCodes: [role] };
    assert.equal(navigationFor(profile).some(row => ['/duyet-phieu', '/cong-no', '/doanh-thu'].includes(row.path)), false);
    for (const term of ['duyet phieu', 'cong no', 'doanh thu']) assert.deepEqual(findNavigation(profile, term), []);
    for (const path of ['/nhap-kho', '/xuat-kho', '/kiem-ke', '/ton-kho']) assert.ok(navigationFor(profile).some(row => row.path === path));
  }
});

it('keeps administrative navigation out of staff search, including accent-free Vietnamese', () => {
  const staff = { roleCodes: ['ROLE_STAFF'] };
  assert.equal(navigationFor(staff).some(row => ['/tong-quan', '/nguoi-dung'].includes(row.path)), false);
  assert.equal(findNavigation(staff, 'nhap kho')[0].path, '/nhap-kho');
  assert.equal(findNavigation({ roleCodes: ['ROLE_ADMIN'] }, 'nguoi dung')[0].path, '/nguoi-dung');
});
it('classifies EXP through the end of the server business day, including year boundaries', () => {
  assert.equal(expiryState('2026-12-31', '2027-01-01').days, -1);
  assert.equal(expiryState('2026-11-07', '2026-11-07').kind, 'near');
  assert.equal(expiryState('2026-11-13', '2026-11-07').kind, 'near');
  assert.equal(expiryState('2026-11-14', '2026-11-07').kind, 'good');
  assert.equal(expiryState('2026-11-14', null).kind, 'unknown');
});
it('counts valid inputs and signs exactly without adding quantities in different units', () => {
  const data = countProgress([
    { bookQuantity: '9999999999999999.999', countedQuantity: '9999999999999999.998', reasonCode: 'DAMAGED' },
    { bookQuantity: '2', countedQuantity: '3', reasonCode: 'COUNT_ERROR' },
    { bookQuantity: '1', countedQuantity: '' },
    { bookQuantity: '1', countedQuantity: 'abc' },
    { bookQuantity: '0', countedQuantity: '0' },
    { bookQuantity: '2', countedQuantity: '1', reasonCode: 'OTHER', reason: '   ' },
  ]);
  assert.deepEqual(data, { total: 6, filled: 4, pending: 2, negative: 2, positive: 1, unchanged: 1, missingReasons: 1 });
});
it('encodes only the internal lot identity and preserves large identifiers', () => {
  const label = lotLabelData({ id: '9007199254740993', batchCode: 'LO-ABC', warehouseId: '1', unitCost: '999', password: 'do-not-encode' });
  assert.deepEqual(JSON.parse(label.qr), { version: 1, type: 'NONGSAN_LOT', lotId: '9007199254740993', batchCode: 'LO-ABC', warehouseId: '1' });
  assert.equal(label.barcode, 'LOT:9007199254740993');
  assert.equal(label.qr.includes('password'), false);
  assert.throws(() => lotLabelData({ id: '', batchCode: 'LO-ABC' }), /lô/i);
});
it('does not treat a refreshed FEFO preview as an unsaved user edit', () => {
  const draft = { customerId: '1', lines: [{ productId: '2', quantity: '3' }] };
  assert.equal(draftFingerprint(draft), draftFingerprint({ ...draft, _preview: [{ allocations: [{ quantity: '3' }] }] }));
  assert.notEqual(draftFingerprint(draft), draftFingerprint({ ...draft, note: 'Thay đổi ghi chú' }));
});
