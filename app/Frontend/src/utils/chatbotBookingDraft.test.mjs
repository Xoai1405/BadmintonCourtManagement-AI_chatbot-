import { test } from 'node:test';
import assert from 'node:assert/strict';
import { selectDraftSlots, saveChatbotDraft, loadChatbotDraft, clearChatbotDrafts } from './chatbotBookingDraft.js';
const draft = { type: 'SINGLE', courtId: 2, bookingDate: '2030-12-10', startTime: '17:00', endTime: '18:00' };
const slots = [
  { startTime: '17:00:00', endTime: '17:30:00', status: 'AVAILABLE' },
  { startTime: '17:30:00', endTime: '18:00:00', status: 'AVAILABLE' },
];
test('17–18 selects both slots; never partially selects occupied, missing or past slots', () => {
  assert.deepEqual(selectDraftSlots(slots, draft, new Date('2030-12-09')), ['17:00:00-17:30:00', '17:30:00-18:00:00']);
  assert.equal(selectDraftSlots([slots[0]], draft), null);
  assert.equal(selectDraftSlots([slots[0], { ...slots[1], status: 'BOOKED' }], draft), null);
  assert.equal(selectDraftSlots(slots, draft, new Date('2030-12-11')), null);
});
test('draft storage is account isolated, expires and clears independently of pending booking', () => {
  const values = {};
  globalThis.sessionStorage = {
    setItem(k, v) { values[k] = v; this[k] = v; }, getItem(k) { return values[k] ?? null; },
    removeItem(k) { delete values[k]; delete this[k]; },
  };
  saveChatbotDraft(1, draft);
  assert.deepEqual(loadChatbotDraft(1), draft);
  assert.equal(loadChatbotDraft(2), null);
  const key = 'smashflow_chatbot_draft:1';
  sessionStorage.setItem(key, JSON.stringify({ draft, expiresAt: 1 }));
  assert.equal(loadChatbotDraft(1), null);
  sessionStorage.setItem('smashflow_pending_booking', 'preserve');
  saveChatbotDraft(1, draft); clearChatbotDrafts();
  assert.equal(loadChatbotDraft(1), null);
  assert.equal(sessionStorage.getItem('smashflow_pending_booking'), 'preserve');
});

import { dayNumbers, DAY_TO_ENUM } from './bookingWeekdays.js';
import { claimGuestDraft, draftNavigationState, resolveChatbotDraft } from './chatbotBookingDraft.js';
test('recurring handoff preserves weekdays including WED and rejects other accounts', () => {
  assert.deepEqual(dayNumbers(['MON', 'WED', 'SUN']), [0, 1, 3]);
  assert.equal(DAY_TO_ENUM[3], 'WED');
  const recurring = { type: 'RECURRING', courtId: 2, daysOfWeek: ['WED'], startDate: '2030-12-01', endDate: '2030-12-31', startTime: '17:00', endTime: '18:00' };
  const state = draftNavigationState(1, recurring);
  assert.deepEqual(resolveChatbotDraft(1, state), recurring);
  assert.equal(resolveChatbotDraft(2, state), null);
  assert.equal(resolveChatbotDraft(1, { chatbotDraft: { ...state.chatbotDraft, expiresAt: 1 } }), null);
});

test('logout/reset invalidates router history drafts even for the same account', () => {
  const state = draftNavigationState(1, draft);
  clearChatbotDrafts();
  assert.equal(resolveChatbotDraft(1, state), null);
});

test('guest reload, account isolation and transfer of edited choices', () => {
  saveChatbotDraft(undefined, draft);
  const route = draftNavigationState(undefined, draft);
  assert.deepEqual(resolveChatbotDraft(null, route), draft);
  assert.deepEqual(loadChatbotDraft(null), draft);
  assert.equal(resolveChatbotDraft(3, route), null);
  const edited = { ...draft, endTime: '19:00' };
  const claimed = claimGuestDraft({ id: 3, role: 'CUSTOMER' }, edited);
  assert.deepEqual(resolveChatbotDraft(3, claimed), edited);
  assert.equal(resolveChatbotDraft(4, claimed), null);
  assert.equal(resolveChatbotDraft(undefined, route), null);
  assert.equal(loadChatbotDraft(undefined), null);
  assert.equal(claimGuestDraft({ id: 4, role: 'STAFF' }, draft), null);
  assert.equal(loadChatbotDraft(4), null);
});

import { savePendingBooking, loadPendingBooking, clearPendingBooking } from './pendingBookingStorage.js';
test('single confirmation expires and cannot follow a different court', () => {
  savePendingBooking(draft);
  assert.equal(loadPendingBooking(3), null);
  assert.equal(loadPendingBooking(2).startTime, '17:00');
  sessionStorage.setItem('smashflow_pending_booking', JSON.stringify({ ...draft, expiresAt: 1 }));
  assert.equal(loadPendingBooking(2), null);
  clearPendingBooking();
});

test('recurring login transfers the current form without a price or old preview', () => {
  const form = { type: 'RECURRING', courtId: 2, daysOfWeek: ['MON','WED','FRI'],
    startTime: '17:00', endTime: '18:00', startDate: '2030-01-01', endDate: '2030-02-01' };
  const state = claimGuestDraft({ role: 'CUSTOMER', id: 12 }, form);
  assert.deepEqual(resolveChatbotDraft(12, state), form);
  assert.equal(resolveChatbotDraft(13, state), null);
  clearChatbotDrafts();
  assert.equal(resolveChatbotDraft(12, state), null);
});
