export function newIdempotencyKey() {
  if (!globalThis.crypto?.randomUUID) throw new Error('Trình duyệt cần HTTPS hoặc localhost để tạo khóa giao dịch an toàn.');
  return globalThis.crypto.randomUUID();
}

// One deliberate creation may have several transport attempts. Keep the key in
// memory until success/abandonment; changing the submitted DTO starts a new intent.
export function createDocumentIntent() {
  let signature;
  let key;
  return {
    forPayload(payload) {
      const next = JSON.stringify(payload);
      if (key === undefined || next !== signature) { signature = next; key = newIdempotencyKey(); }
      return { headers: { 'Idempotency-Key': key } };
    },
  };
}
