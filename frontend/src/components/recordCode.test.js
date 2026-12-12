import test from 'node:test';
import assert from 'node:assert/strict';
import { compactRecordCode } from './recordCode.js';

test('short codes remain complete and missing codes have an explicit empty value', () => {
  assert.equal(compactRecordCode('DEMO_B01'), 'DEMO_B01');
  assert.equal(compactRecordCode(null), '—');
  assert.equal(compactRecordCode(''), '—');
});
test('long identifiers show both distinguishing ends without changing the original', () => {
  const value = 'LO-ef25492816554e9fb874d4c2bdfd1d4f';
  const compact = compactRecordCode(value);
  assert.equal([...compact].length, 22);
  assert.ok(compact.startsWith('LO-ef25492816'));
  assert.ok(compact.endsWith('bdfd1d4f'));
  assert.ok(compact.includes('…'));
  assert.notEqual(compact, compactRecordCode(value.slice(0, -1) + '0'));
  assert.equal(value, 'LO-ef25492816554e9fb874d4c2bdfd1d4f');
});
test('compacting never splits Unicode characters', () => {
  const value = 'LÔ-' + '🌾'.repeat(30);
  const result = compactRecordCode(value);
  assert.equal([...result].length, 22);
  assert.equal(result.includes('\uFFFD'), false);
});
