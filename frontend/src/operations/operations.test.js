import { it } from 'node:test';
import assert from 'node:assert/strict';
import { receiptPayload, newReceipt, variance, issuePayload, countPayload, allocationSignature, documentStatuses, documentStatus } from './operations.js';

it('keeps two core states and labels withdrawn drafts without making a third state', () => {
  assert.deepEqual(Object.keys(documentStatuses), ['DRAFT', 'POSTED']);
  assert.equal(documentStatus({ status: 'DRAFT', isCancelled: false }), 'Nháp');
  assert.equal(documentStatus({ status: 'DRAFT', isCancelled: true }), 'Nháp đã hủy');
  assert.equal(documentStatus({ status: 'POSTED', isCancelled: false }), 'Đã ghi sổ');
});

it('keeps receipt quantities, dates and identifiers exact and omits server fields', () => {
  const draft = { ...newReceipt('9007199254740993'), id: '4', version: '2', supplierId: '7', status: 'POSTED',
    lines: [{ productId: '8', locationId: '9', quantity: '0.125', unitCost: '18000.00', manufacturedDate: '2026-11-01', expiryDate: '2026-12-01', lotId: 'forbidden' }] };
  const body = receiptPayload(draft);
  assert.equal(body.warehouseId, '9007199254740993');
  assert.equal(body.expectedVersion, '2');
  assert.equal(body.lines[0].quantity, '0.125');
  assert.equal('lotId' in body.lines[0], false);
  assert.equal('status' in body, false);
});
it('displays count variance without losing large decimal quantities', () => {
  assert.equal(variance('9999999999999999.999', '9999999999999999.998'), '+0.001');
  assert.equal(variance('0', '10.125'), '-10.125');
  assert.equal(variance('', '10'), '—');
});
it('sends only manual allocations and never accepts client book quantities', () => {
  const issue = { warehouseId: '1', customerId: '2', allocationMode: 'AUTO', lines: [{ productId: '3', quantity: '0.125', allocations: [{ lotId: '4', locationId: '5', quantity: '0.125', balanceVersion: '6', unitCost: '999' }] }] };
  assert.equal('allocations' in issuePayload(issue).lines[0], false);
  const manual = issuePayload({ ...issue, allocationMode: 'MANUAL', manualReason: 'Chọn lô' });
  assert.equal(manual.lines[0].allocations[0].balanceVersion, '6');
  assert.equal('unitCost' in manual.lines[0].allocations[0], false);
  const count = countPayload({ version: '7', lines: [{ id: '8', countedQuantity: '9.001', bookQuantity: '1000', balanceVersion: '0', reasonCode: '' }] });
  assert.deepEqual(count.lines[0], { id: '8', countedQuantity: '9.001', reasonCode: null, reason: '' });
  assert.equal(count.expectedVersion, '7');
});
it('detects actual allocation changes independently of line order', () => {
  const lines = [{ productId: '1', allocations: [{ lotId: '2', locationId: '3', quantity: '4.000' }] }];
  assert.equal(allocationSignature(lines), allocationSignature([...lines].reverse()));
  assert.notEqual(allocationSignature(lines), allocationSignature([{ productId: '1', allocations: [{ lotId: '9', locationId: '3', quantity: '4.000' }] }]));
});
