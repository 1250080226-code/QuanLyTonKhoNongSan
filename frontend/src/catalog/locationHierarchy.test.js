import { it } from 'node:test';
import assert from 'node:assert/strict';
import { buildLocationHierarchy } from './locationHierarchy.js';

const location = (id, areaName, rackName, tierName, extra = {}) => ({ id, code: `VT${id}`, warehouseId: '1', areaName, rackName, tierName, isActive: true, ...extra });

it('keeps identical rack and tier names in their own areas, preserving every location', () => {
  const rows = [location('1', 'Khu A', 'Kệ 1', 'Tầng 1'), location('2', 'Khu A', 'Kệ 1', 'Tầng 1'), location('3', 'Khu B', 'Kệ 1', 'Tầng 1')];
  const result = buildLocationHierarchy(rows, '1');
  assert.deepEqual(result.areas.map(area => [area.name, area.racks.length]), [['Khu A', 1], ['Khu B', 1]]);
  assert.deepEqual(result.areas[0].racks[0].tiers[0].locations.map(row => row.id), ['1', '2']);
  assert.deepEqual(result.totals, { areas: 2, racks: 2, locations: 3, active: 3, inactive: 0 });
});

it('includes inactive locations but excludes locations from a different warehouse', () => {
  const rows = [location('1', 'Khu A', 'Kệ 1', 'Tầng 1'), location('2', 'Khu A', 'Kệ 2', 'Tầng 1', { isActive: false }), location('3', 'Khu B', 'Kệ 1', 'Tầng 1', { warehouseId: '2' })];
  const result = buildLocationHierarchy(rows, '1');
  assert.deepEqual(result.totals, { areas: 1, racks: 2, locations: 2, active: 1, inactive: 1 });
  assert.equal(result.areas[0].racks[1].tiers[0].locations[0].isActive, false);
});

it('sorts rack and tier numbers naturally while preserving large string IDs and input order', () => {
  const rows = [location('9007199254740993', 'Khu A', 'Kệ 10', 'Tầng 1'), location('3', 'Khu A', 'Kệ 2', 'Tầng 10'), location('2', 'Khu A', 'Kệ 2', 'Tầng 2')];
  const original = structuredClone(rows);
  const result = buildLocationHierarchy(rows, '1');
  assert.deepEqual(result.areas[0].racks.map(rack => rack.name), ['Kệ 2', 'Kệ 10']);
  assert.deepEqual(result.areas[0].racks[0].tiers.map(tier => tier.name), ['Tầng 2', 'Tầng 10']);
  assert.equal(result.areas[0].racks[1].tiers[0].locations[0].id, '9007199254740993');
  assert.deepEqual(rows, original);
});

it('supports an empty warehouse and literal names that resemble object properties', () => {
  assert.deepEqual(buildLocationHierarchy([], '1'), { areas: [], totals: { areas: 0, racks: 0, locations: 0, active: 0, inactive: 0 } });
  const result = buildLocationHierarchy([location('1', '__proto__', 'constructor', 'toString')], '1');
  assert.equal(result.areas[0].racks[0].tiers[0].locations[0].code, 'VT1');
});
