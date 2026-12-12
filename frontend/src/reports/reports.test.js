import { it } from 'node:test';
import assert from 'node:assert/strict';
import { formatDecimal, reportParams, emptyReportFilters } from './reports.js';

it('formats large decimal quantities exactly and preserves negative fractional signs', () => {
  assert.equal(formatDecimal('9999999999999999.999'), '9.999.999.999.999.999,999');
  assert.equal(formatDecimal('-0.125'), '-0,125');
  assert.equal(formatDecimal(null), '—');
  assert.equal(formatDecimal('40.000'), '40');
  assert.equal(formatDecimal('12.500'), '12,5');
  assert.equal(formatDecimal('720000.00'), '720.000');
  assert.equal(formatDecimal('1000000.000'), '1.000.000');
});
it('applies only filters meaningful to each report and keeps identifiers as strings', () => {
  const filters = { ...emptyReportFilters, productId: '9007199254740993', locationId: '8', fromDate: '2026-11-01', toDate: '2026-11-06', qualityStatus: 'DAMAGED', reasonCode: 'COUNT_ERROR' };
  assert.deepEqual(reportParams('period', '1', filters), { warehouseId: '1', page: 0, size: 20, productId: '9007199254740993', locationId: '8', fromDate: '2026-11-01', toDate: '2026-11-06' });
  assert.equal('locationId' in reportParams('low-stock', '1', filters), false);
  assert.equal('fromDate' in reportParams('inventory', '1', filters), false);
  assert.equal(reportParams('expiry', '1', filters).includeExpired, false);
});
