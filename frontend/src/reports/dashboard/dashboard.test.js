import { it } from 'node:test';
import assert from 'node:assert/strict';
import { buildDashboardAnalytics, loadDashboardPages, dashboardRange } from './dashboard.js';

const period = (id, unit, opening, received, loss) => ({ product: { id, unitCode: unit }, openingQuantity: opening, receivedQuantity: received, positiveAdjustment: '0', lossQuantity: loss });

it('groups loss by category and unit using a weighted denominator, never an average of rates', () => {
  const data = buildDashboardAnalytics({ fromDate: '2026-11-01', toDate: '2026-11-02', movements: [],
    products: [{ id: '9007199254740993', categoryId: '7' }, { id: '2', categoryId: '7' }, { id: '3', categoryId: '7' }], categories: [{ id: '7', name: 'Rau củ' }],
    periodRows: [period('9007199254740993', 'KG', '10', '0', '1'), period('2', 'KG', '90', '0', '0'), period('3', 'THUNG', '2', '0', '1')] });
  assert.equal(data.lossByCategory.find(row => row.unitCode === 'KG').rate, 1);
  assert.equal(data.lossByCategory.find(row => row.unitCode === 'THUNG').rate, 50);
});

it('uses Vietnamese calendar days, excludes count adjustments from receipts/issues and fills missing days', () => {
  const movements = [
    { product: { unitCode: 'KG' }, occurredAt: '2026-11-01T16:59:59Z', type: 'RECEIPT', quantityDelta: '1.125' },
    { product: { unitCode: 'KG' }, occurredAt: '2026-11-01T17:00:00Z', type: 'ISSUE', quantityDelta: '-0.125' },
    { product: { unitCode: 'KG' }, occurredAt: '2026-11-02T01:00:00Z', type: 'STOCK_COUNT', quantityDelta: '-0.500' },
    { product: { unitCode: 'THUNG' }, occurredAt: '2026-11-01T01:00:00Z', type: 'RECEIPT', quantityDelta: '20' },
  ];
  const data = buildDashboardAnalytics({ fromDate: '2026-11-01', toDate: '2026-11-03', movements, periodRows: [period('1', 'KG', '9999999999999999.999', '0', '0')], products: [], categories: [] });
  const kg = data.seriesByUnit.KG;
  assert.equal(kg.length, 3);
  assert.equal(kg[0].received, '1.125');
  assert.equal(kg[1].issued, '0.125');
  assert.equal(kg[1].balance, '10000000000000000.499');
  assert.equal(kg[2].received, '0.000');
});

it('keeps undefined loss rates as null when the denominator is zero', () => {
  const data = buildDashboardAnalytics({ fromDate: '2026-11-01', toDate: '2026-11-01', movements: [], periodRows: [period('1', 'KG', '0', '0', '0')], products: [], categories: [] });
  assert.equal(data.lossByCategory[0].rate, null);
});

it('derives presets from the server business day across a year boundary', () => {
  assert.deepEqual(dashboardRange('2026-01-02', '7'), { fromDate: '2025-12-27', toDate: '2026-01-02' });
  assert.deepEqual(dashboardRange('2026-11-07', 'month'), { fromDate: '2026-11-01', toDate: '2026-11-07' });
});

it('reads every page with the original string identifiers and cancellation signal', async () => {
  const signal = new AbortController().signal;
  const api = { get: async (_path, config) => {
    assert.equal(config.params.warehouseId, '9007199254740993');
    assert.equal(config.signal, signal);
    return { data: { content: [config.params.page], totalElements: 2, totalPages: 2 } };
  } };
  assert.deepEqual(await loadDashboardPages(api, '/inventory/movements', { warehouseId: '9007199254740993' }, signal), [0, 1]);
});

it('rejects oversized sources before displaying a partial chart', async () => {
  let calls = 0;
  const api = { get: async () => { calls++; return { data: { content: [], totalElements: 5001, totalPages: 51 } }; } };
  await assert.rejects(loadDashboardPages(api, '/inventory/movements', {}), /lịch sử/i);
  assert.equal(calls, 1);
});
