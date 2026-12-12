import { test } from 'node:test';
import assert from 'node:assert/strict';
import { publicFilters, publicImagePath } from './catalog.js';

test('public filters preserve large identifiers and normalize invalid or excessive pagination', () => {
  assert.deepEqual(publicFilters(new URLSearchParams('category=9007199254740993&page=2&search=%20xoài%20')), { categoryId: '9007199254740993', search: 'xoài', page: 2, size: 12 });
  for (const value of ['-1','1.5','1e3','2147483647','javascript:alert(1)']) assert.equal(publicFilters(new URLSearchParams({ page: value })).page, 0);
  assert.equal(publicFilters(new URLSearchParams({ category: '1;DROP TABLE products', search: 'x'.repeat(300) })).categoryId, '');
  assert.equal(publicFilters(new URLSearchParams({ search: 'x'.repeat(300) })).search.length, 200);
});

test('public image paths encode untrusted path and version segments', () => {
  assert.equal(publicImagePath({ id: '9007199254740993', imageVersion: '7' }), '/products/9007199254740993/image?v=7');
  assert.equal(publicImagePath({ id: '../private', imageVersion: '&token=bad' }), '/products/..%2Fprivate/image?v=%26token%3Dbad');
});
