import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { AxiosError } from 'axios';
import { createApiClient } from './client.js';
import { createDocumentIntent } from './idempotency.js';

const baseURL = 'http://localhost:8080/api/v1';

describe('API credential boundary', () => {
  it('keeps one create key for retry, changes it for a different payload or a new intent', () => {
    const intent = createDocumentIntent();
    const payload = { warehouseId: '9007199254740993', lines: [{ quantity: '0.125' }] };
    const key = intent.forPayload(payload).headers['Idempotency-Key'];
    assert.equal(intent.forPayload(structuredClone(payload)).headers['Idempotency-Key'], key);
    assert.notEqual(intent.forPayload({ ...payload, note: 'Đã đối chiếu' }).headers['Idempotency-Key'], key);
    assert.notEqual(createDocumentIntent().forPayload(payload).headers['Idempotency-Key'], key);
  });
  it('preserves the caller key across transport attempts', async () => {
    const api = createApiClient({ baseURL, getToken: () => 'test-token' });
    const options = createDocumentIntent().forPayload({ warehouseId: '1' });
    const seen = [];
    const adapter = async config => { seen.push(config.headers.get('Idempotency-Key')); return { data: {}, status: 201, headers: {}, config }; };
    await api.post('/stock-counts', { warehouseId: '1' }, { ...options, adapter });
    await api.post('/stock-counts', { warehouseId: '1' }, { ...options, adapter });
    assert.equal(seen[0], options.headers['Idempotency-Key']);
    assert.equal(seen[1], seen[0]);
  });
  for (const status of [403, 409, 503]) {
    it(`notifies a current session about ${status} without signing it out`, async () => {
      const failures = [];
      let expired = false;
      const api = createApiClient({ baseURL, getToken: () => 'token', onFailure: error => failures.push(error.response.status), onUnauthorized: () => { expired = true; } });
      await assert.rejects(api.get('/receipts', { adapter: async config => { throw new AxiosError('failure', 'ERR_BAD_RESPONSE', config, null, { status }); } }));
      assert.deepEqual(failures, [status]);
      assert.equal(expired, false);
    });
  }
  it('ignores a delayed conflict from a previous login', async () => {
    let token = 'old';
    let notified = false;
    const api = createApiClient({ baseURL, getToken: () => token, onFailure: () => { notified = true; } });
    await assert.rejects(api.get('/receipts', { adapter: async config => { token = 'new'; throw new AxiosError('conflict', 'ERR_BAD_REQUEST', config, null, { status: 409 }); } }));
    assert.equal(notified, false);
  });
  it('adds a create key to document creation but excludes preview and posting', async () => {
    const api = createApiClient({ baseURL, getToken: () => 'test-token' });
    const seen = [];
    const adapter = async config => { seen.push(config.headers.get('Idempotency-Key')); return { data: {}, status: 201, headers: {}, config }; };
    await api.post('/receipts', {}, { adapter });
    await api.post('/issues/fefo-preview', {}, { adapter });
    await api.post('/receipts/1/post', {}, { adapter });
    assert.match(seen[0], /^[0-9a-f-]{36}$/i);
    assert.equal(seen[1], undefined);
    assert.equal(seen[2], undefined);
  });
  it('attaches the current token only to the configured API', async () => {
    const api = createApiClient({ baseURL, getToken: () => 'test-token' });
    let observed;
    await api.get('/auth/me', { adapter: async (config) => {
      observed = config;
      return { data: {}, status: 200, statusText: 'OK', headers: {}, config };
    } });
    assert.equal(observed.headers.get('Authorization'), 'Bearer test-token');
  });

  for (const target of ['https://external.invalid/steal', 'http://localhost:8080/other', '//external.invalid/steal']) {
  it(`rejects an out-of-scope target ${target} before dispatching`, async () => {
    let dispatched = false;
    const api = createApiClient({ baseURL, getToken: () => 'test-token' });
    await assert.rejects(api.get(target, { adapter: async () => { dispatched = true; } }));
    assert.equal(dispatched, false);
  });
  }

  it('clears the session after a 401 for its current token', async () => {
    let expired = false;
    const expire = () => { expired = true; };
    const api = createApiClient({ baseURL, getToken: () => 'token-a', onUnauthorized: expire });
    await assert.rejects(api.get('/auth/me', { adapter: async (config) => {
      throw new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config, null, { status: 401 });
    } }));
    assert.equal(expired, true);
  });

  it('does not invalidate a newer login when an old request returns 401', async () => {
    let token = 'old-token';
    let expired = false;
    const expire = () => { expired = true; };
    const api = createApiClient({ baseURL, getToken: () => token, onUnauthorized: expire });
    await assert.rejects(api.get('/auth/me', { adapter: async (config) => {
      token = 'new-token';
      throw new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config, null, { status: 401 });
    } }));
    assert.equal(expired, false);
  });

  it('does not send a previous token or clear a session for login failures', async () => {
    let expired = false;
    let observedAuthorization;
    const expire = () => { expired = true; };
    const api = createApiClient({ baseURL, getToken: () => 'previous-token', onUnauthorized: expire });
    await assert.rejects(api.post('/auth/login', {}, { adapter: async (config) => {
      observedAuthorization = config.headers.get('Authorization');
      throw new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config, null, { status: 401 });
    } }), (error) => error instanceof AxiosError && error.response?.status === 401);
    assert.equal(observedAuthorization, undefined);
    assert.equal(expired, false);
  });
});
