import assert from 'node:assert/strict';
const base = process.env.CHATBOT_TEST_URL;
const token = process.env.CHATBOT_TEST_TOKEN;
if (!base || !token) throw new Error('Set CHATBOT_TEST_URL and CHATBOT_TEST_TOKEN; never commit tokens.');
async function request(path, body, authenticated = true) {
  return fetch(new URL(path, base), { method: body ? 'POST' : 'GET',
    headers: { 'Content-Type': 'application/json', ...(authenticated ? { Authorization: `Bearer ${token}` } : {}) },
    ...(body ? { body: JSON.stringify(body) } : {}) });
}
assert.equal((await request('/api/v1/chatbot/support', null, false)).status, 401);
const support = await request('/api/v1/chatbot/support');
assert.equal(support.status, 200);
const contact = await support.json();
assert.ok(['AVAILABLE', 'UNAVAILABLE'].includes(contact.status));
assert.ok(!contact.phone || /^\+?\d{8,15}$/.test(contact.phone));
for (const action of ['SUPPORT', 'CANCEL']) {
  const response = await request('/api/v1/chatbot/chat', { message: 'Smoke test', history: [], action });
  assert.equal(response.status, 200);
  const data = await response.json();
  assert.ok(typeof data.reply === 'string');
  if (action === 'SUPPORT') assert.ok(data.supportHandoff);
  else assert.equal(data.bookingDraft, null);
}
if (process.env.CHATBOT_TEST_COURT && process.env.CHATBOT_TEST_DATE) {
  const response = await request('/api/v1/chatbot/chat', { message: 'Chọn sân', action: 'SELECT_COURT',
    courtId: Number(process.env.CHATBOT_TEST_COURT), bookingDraft: {
      type: 'SINGLE', bookingDate: process.env.CHATBOT_TEST_DATE, startTime: '17:00', endTime: '18:00' } });
  assert.equal(response.status, 200);
  const data = await response.json();
  assert.equal(data.bookingDraft.startTime, '17:00');
  assert.equal(data.bookingDraft.endTime, '18:00');
  assert.ok(['READY', 'CONFLICT'].includes(data.bookingPreview.status));
}
console.log('Live support/cancel/draft assertions passed. No booking created; no AI call made.');
