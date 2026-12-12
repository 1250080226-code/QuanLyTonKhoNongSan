import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { catalogPayload, loadOptions, newCatalogRow, canEditCatalog } from './catalogs.js';
import { validateProductImageFile } from './productImages.js';

describe('Catalog form boundary', () => {
  it('submits an explicit seasonal calendar without response-only data', () => {
    const draft = { ...newCatalogRow('products'), seasonMode: 'MONTHLY', seasonMonths: [1, 2, 11, 12], seasonNote: 'Theo vùng trồng', seasonStatus: 'IN_SEASON' };
    const body = catalogPayload('products', draft);
    assert.deepEqual(body.seasonMonths, [1, 2, 11, 12]);
    assert.equal(body.seasonMode, 'MONTHLY');
    assert.equal(body.seasonNote, 'Theo vùng trồng');
    assert.equal('seasonStatus' in body, false);
    assert.equal('seasonMode' in catalogPayload('suppliers', draft), false);
    assert.equal(newCatalogRow('products').seasonMode, 'UNSPECIFIED');
  });
  it('clears months for a year-round or unspecified calendar', () => {
    for (const seasonMode of ['YEAR_ROUND', 'UNSPECIFIED']) {
      assert.deepEqual(catalogPayload('products', { ...newCatalogRow('products'), seasonMode, seasonMonths: [11] }).seasonMonths, []);
    }
  });
  it('keeps new products private and submits only the explicit public presentation fields', () => {
    const draft = newCatalogRow('products');
    assert.equal(draft.isPublished, false);
    const body = catalogPayload('products', { ...draft, isPublished: true, publicDescription: 'Xoài tươi', packagingSpecification: 'Thùng 5 kg', qualityStandard: 'Theo thỏa thuận giao nhận', currentQty: '10' });
    assert.equal(body.isPublished, true);
    assert.equal(body.packagingSpecification, 'Thùng 5 kg');
    assert.equal(body.qualityStandard, 'Theo thỏa thuận giao nhận');
    assert.equal(body.publicDescription, 'Xoài tươi');
    assert.equal('currentQty' in body, false);
  });
  it('accepts optional PNG/JPEG files and rejects empty, oversized or unsupported uploads', () => {
    assert.doesNotThrow(() => validateProductImageFile({ type: 'image/png', size: 100 }));
    assert.doesNotThrow(() => validateProductImageFile({ type: 'image/jpeg', size: 2 * 1024 * 1024 }));
    for (const file of [{ type: 'image/svg+xml', size: 100 }, { type: 'image/png', size: 0 }, { type: 'image/png', size: 2 * 1024 * 1024 + 1 }]) {
      assert.throws(() => validateProductImageFile(file));
    }
  });
  it('submits a selected product image and an explicit removal without sending response metadata', () => {
    const draft = { ...newCatalogRow('products'), imageDataUrl: 'data:image/png;base64,c2FtcGxl', hasImage: true, imageVersion: '3' };
    const body = catalogPayload('products', draft);
    assert.equal(body.imageDataUrl, draft.imageDataUrl);
    assert.equal('hasImage' in body, false);
    assert.equal('imageVersion' in body, false);
    assert.equal(catalogPayload('products', { ...draft, imageDataUrl: '' }).imageDataUrl, '');
    assert.equal(catalogPayload('products', newCatalogRow('products')).imageDataUrl, undefined);
    assert.equal('imageDataUrl' in catalogPayload('categories', draft), false);
  });
  it('submits decimal quantities and identifiers as strings and strips response fields', () => {
    const draft = { ...newCatalogRow('products'), id: '9007199254740993', version: '7', code: 'NS01', name: 'Cải thìa', categoryId: '9007199254740994', unitId: '2', safetyStock: '10.125', unexpected: 'discard' };
    const body = catalogPayload('products', draft);
    assert.equal(body.categoryId, '9007199254740994');
    assert.equal(body.safetyStock, '10.125');
    assert.equal(body.expectedVersion, '7');
    assert.equal('id' in body, false);
    assert.equal('unexpected' in body, false);
    assert.equal(draft.version, '7');
  });
  it('converts unit precision while omitting a version on creation', () => {
    const body = catalogPayload('units', { ...newCatalogRow('units'), decimalPlaces: '2' });
    assert.equal(body.decimalPlaces, 2);
    assert.equal('expectedVersion' in body, false);
  });
  it('keeps location payload separate from product fields', () => {
    const body = catalogPayload('locations', { ...newCatalogRow('locations', '1'), name: 'response label', unitId: '7' });
    assert.equal(body.warehouseId, '1');
    assert.equal('name' in body, false);
    assert.equal('unitId' in body, false);
  });
  it('sends optional supplier logos without metadata and keeps customer payloads separate', () => {
    const supplier = { ...newCatalogRow('suppliers'), hasImage: true, imageVersion: '2', imageDataUrl: 'data:image/png;base64,c2FtcGxl' };
    assert.equal(catalogPayload('suppliers', supplier).imageDataUrl, supplier.imageDataUrl);
    assert.equal('hasImage' in catalogPayload('suppliers', supplier), false);
    assert.equal('imageVersion' in catalogPayload('suppliers', supplier), false);
    assert.equal(catalogPayload('suppliers', { ...supplier, imageDataUrl: '' }).imageDataUrl, '');
    assert.equal(catalogPayload('suppliers', newCatalogRow('suppliers')).imageDataUrl, undefined);
    assert.equal('imageDataUrl' in catalogPayload('customers', supplier), false);
  });
  it('loads reference data beyond the first page', async () => {
    const api = { get: async (_path, { params }) => ({ data: { content: [{ id: String(params.page + 1) }], totalPages: 2 } }) };
    assert.deepEqual(await loadOptions(api, 'units'), [{ id: '1' }, { id: '2' }]);
  });
  it('shows edit actions only for manager and administrator', () => {
    assert.equal(canEditCatalog({ roleCodes: ['ROLE_STAFF'] }), false);
    assert.equal(canEditCatalog({ roleCodes: ['ROLE_WAREHOUSE_MANAGER'] }), true);
    assert.equal(canEditCatalog({ roleCodes: ['ROLE_ADMIN'] }), true);
  });
});
