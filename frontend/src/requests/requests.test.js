import { it } from 'node:test';
import assert from 'node:assert/strict';
import { normalizeMoney, paymentPayload, approvalPayload, checkPassed, checkPayload, defaultApproval, isPartialApproval, newCheck, newRequest, requestPayload, requirementText, trimDecimal } from './requests.js';
import { findNavigation, navigationFor } from '../components/navigation.js';

it('builds customer requests with nullable quality requirements', () => {
  const draft = newRequest('7');
  draft.customerId = '9'; draft.desiredDate = '2026-11-10';
  draft.lines[0] = { ...draft.lines[0], productId: '3', quantity: '12.5', grade: 'LOAI_1', minShelfLifeDays: '7', ripeness: ' Chín vừa ' };
  const payload = requestPayload(draft);
  assert.deepEqual(payload.lines[0], { productId: '3', quantity: '12.5', grade: 'LOAI_1', minShelfLifeDays: 7, ripeness: 'Chín vừa', packaging: null, otherRequirements: null });
  assert.equal(payload.deliveryAddress, null);
  assert.equal(requirementText(payload.lines[0]), 'Loại 1 · HSD còn ≥ 7 ngày · Độ chín: Chín vừa');
  assert.equal(requirementText({}), 'Không có yêu cầu riêng');
});

it('defaults approval to the free quantity and flags partial approvals', () => {
  const request = { version: '2', lines: [{ id: '1', requestedQuantity: '8.000', availability: { freeQuantity: '5.000' } }, { id: '2', requestedQuantity: '3.000', availability: { freeQuantity: '9.000' } }] };
  const approved = defaultApproval(request);
  assert.deepEqual(approved, { 1: '5', 2: '3' });
  assert.equal(isPartialApproval(request, approved), true);
  assert.equal(isPartialApproval(request, { 1: '8', 2: '3' }), false);
  assert.deepEqual(approvalPayload(request, approved, ''), { expectedVersion: '2', note: null, lines: [{ lineId: '1', approvedQuantity: '5' }, { lineId: '2', approvedQuantity: '3' }] });
  assert.equal(trimDecimal('10.500'), '10.5');
  assert.equal(trimDecimal('0.000'), '0');
});

it('computes the check result from every criterion and drops failure actions on pass', () => {
  const draft = newCheck({ lotId: '4', lotVersion: '3', batchCode: 'LO-1', product: {} }, 'XUAT', '11');
  draft.failureAction = 'CACH_LY';
  assert.equal(checkPassed(draft), true);
  assert.equal(checkPayload(draft).failureAction, null);
  assert.equal(checkPayload(draft).requestId, '11');
  draft.criteria[3].passed = false;
  assert.equal(checkPassed(draft), false);
  assert.equal(checkPayload(draft).failureAction, 'CACH_LY');
  assert.equal(checkPayload({ ...draft, checkType: 'DINH_KY' }).requestId, null);
  assert.equal(checkPayload(draft).criteria.length, 10);
});

it('normalizes Vietnamese money input before confirming payment', () => {
  assert.equal(normalizeMoney('1.250.000'), '1250000');
  assert.equal(normalizeMoney(' 200 000,5 '), '200000.5');
  assert.equal(normalizeMoney('12,345'), null);
  assert.equal(normalizeMoney('abc'), null);
  assert.deepEqual(paymentPayload({ version: '4' }, { amount: '1.250.000', method: 'TIEN_MAT', note: '  ' }), { expectedVersion: '4', amount: '1250000', method: 'TIEN_MAT', note: null });
});

it('shows request and quality screens to every warehouse role without reviving approval-limit menus', () => {
  for (const role of ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER', 'ROLE_STAFF']) {
    const paths = navigationFor({ roleCodes: [role] }).map(row => row.path);
    assert.ok(paths.includes('/yeu-cau-xuat') && paths.includes('/kiem-tra-chat-luong'));
    assert.deepEqual(findNavigation({ roleCodes: [role] }, 'duyet phieu'), []);
  }
  assert.equal(findNavigation({ roleCodes: ['ROLE_STAFF'] }, 'kiem tra chat luong')[0].path, '/kiem-tra-chat-luong');
});
