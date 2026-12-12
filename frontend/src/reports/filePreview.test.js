import { it } from 'node:test';
import assert from 'node:assert/strict';
import { zipSync, strToU8 } from 'fflate';
import { extractWorkbookXml, columnIndex, columnName } from './workbookPreview.js';
import { fetchApiFile } from '../api/download.js';

it('extracts only the expected worksheet and preserves Vietnamese and formula-like text literally', () => {
  const xml = '<worksheet><row><c t="inlineStr"><is><t>=SUM(1,2) · Nông sản</t></is></c></row></worksheet>';
  const bytes = zipSync({ 'xl/worksheets/sheet1.xml': strToU8(xml), 'unrelated.bin': new Uint8Array([1, 2, 3]) });
  assert.deepEqual(extractWorkbookXml(bytes), { sheet: xml, strings: null, styles: null });
});
it('rejects oversized uncompressed XML before allocating a preview', () => {
  const bytes = zipSync({ 'xl/worksheets/sheet1.xml': strToU8('a'.repeat(1024)) });
  assert.throws(() => extractWorkbookXml(bytes, 100), /giới hạn/i);
  assert.throws(() => extractWorkbookXml(zipSync({ 'other.xml': strToU8('x') })), /trang tính/i);
});
it('maps Excel columns without converting identifiers or decimal values', () => {
  assert.equal(columnIndex('A1'), 0); assert.equal(columnIndex('AA99'), 26);
  assert.equal(columnName(25), 'Z'); assert.equal(columnName(26), 'AA');
  assert.throws(() => columnIndex('XFD1'), /cột/i);
});
it('uses the authenticated file client with cancellation and retains server errors from Blob responses', async () => {
  const signal = new AbortController().signal;
  const blob = new Blob(['%PDF-test']);
  const api = { get: async (path, config) => { assert.equal(path, '/receipts/1/pdf'); assert.equal(config.signal, signal); assert.equal(config.responseType, 'blob'); return { data: blob }; } };
  assert.equal(await fetchApiFile(api, '/receipts/1/pdf', {}, signal), blob);
  const failed = { get: async () => { throw { response: { data: new Blob([JSON.stringify({ message: 'Bạn không có quyền xuất file.' })]) } }; } };
  await assert.rejects(fetchApiFile(failed, '/reports/inventory.xlsx', {}), /không có quyền/);
});
