import { test } from 'node:test';
import assert from 'node:assert/strict';
import { vietnamMonth, nextVietnamMonthDelay, seasonSummary } from './seasonality.js';

test('season calendar follows Vietnam at month and year boundaries', () => {
  assert.deepEqual(vietnamMonth(new Date('2026-11-30T16:59:59Z')), { year: 2026, month: 11 });
  assert.deepEqual(vietnamMonth(new Date('2026-11-30T17:00:00Z')), { year: 2026, month: 12 });
  assert.deepEqual(vietnamMonth(new Date('2026-12-31T17:00:00Z')), { year: 2027, month: 1 });
  assert.equal(nextVietnamMonthDelay(new Date('2026-12-31T16:59:59Z')), 1000);
  assert.equal(nextVietnamMonthDelay(new Date('2028-02-28T17:00:00Z')), 86400000);
});

test('monthly seasons support disjoint months and a season spanning a new year', () => {
  const product = { seasonMode: 'MONTHLY', seasonMonths: [11, 12, 1, 2] };
  for (const month of [11, 12, 1, 2]) assert.equal(seasonSummary(product, month).status, 'IN_SEASON');
  for (const month of [3, 6, 10]) assert.equal(seasonSummary(product, month).status, 'OFF_SEASON');
  assert.equal(seasonSummary(product, 11).schedule, 'Tháng 1, 2, 11, 12');
  assert.deepEqual(product.seasonMonths, [11, 12, 1, 2]);
});

test('unknown schedules never imply year-round availability or actual stock', () => {
  assert.equal(seasonSummary({}, 11).status, 'UNSPECIFIED');
  assert.equal(seasonSummary({ seasonMode: 'UNSPECIFIED', seasonMonths: [] }, 11).status, 'UNSPECIFIED');
  assert.equal(seasonSummary({ seasonMode: 'MONTHLY', seasonMonths: [] }, 11).status, 'UNSPECIFIED');
  assert.equal(seasonSummary({ seasonMode: 'MONTHLY', seasonMonths: [0, 13] }, 11).status, 'UNSPECIFIED');
  for (let month = 1; month <= 12; month++) assert.equal(seasonSummary({ seasonMode: 'YEAR_ROUND' }, month).status, 'YEAR_ROUND');
});
