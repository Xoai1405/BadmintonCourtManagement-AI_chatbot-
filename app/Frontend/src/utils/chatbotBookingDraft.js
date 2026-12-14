const PREFIX = 'smashflow_chatbot_draft:';
const TTL = 30 * 60 * 1000;
const GENERATION_KEY = 'smashflow_chatbot_generation';
let memoryGeneration = `${Date.now()}-${Math.random()}`;
function generation() {
  try {
    const saved = sessionStorage.getItem(GENERATION_KEY);
    if (saved) return saved;
    sessionStorage.setItem(GENERATION_KEY, memoryGeneration);
  } catch { /* state-only fallback */ }
  return memoryGeneration;
}
export function clearChatbotDrafts() {
  try { Object.keys(sessionStorage).filter(k => k.startsWith(PREFIX)).forEach(k => sessionStorage.removeItem(k)); } catch { /* storage unavailable */ }
  if (typeof window !== "undefined") window.dispatchEvent(new Event("chatbot:draft-cleared"));
  memoryGeneration = `${Date.now()}-${Math.random()}`;
  try { sessionStorage.setItem(GENERATION_KEY, memoryGeneration); } catch { /* storage unavailable */ }
}
export function saveChatbotDraft(userId, draft) {
  userId ??= 'guest';
  try {
    if (!draft) sessionStorage.removeItem(PREFIX + userId);
    else sessionStorage.setItem(PREFIX + userId, JSON.stringify({ draft, expiresAt: Date.now() + TTL }));
  } catch { /* router state still works */ }
}
function loadStoredItem(userId) {
  userId ??= 'guest';
  try {
    const item = JSON.parse(sessionStorage.getItem(PREFIX + userId));
    if (!item || item.expiresAt <= Date.now()) { sessionStorage.removeItem(PREFIX + userId); return null; }
    return item;
  } catch { return null; }
}
export function loadChatbotDraft(userId) {
  return loadStoredItem(userId)?.draft ?? null;
}
export function vietnamDate(now = new Date()) {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(now);
  const get = type => parts.find(p => p.type === type).value;
  return `${get('year')}-${get('month')}-${get('day')}`;
}
export function selectDraftSlots(slots, draft, now = new Date()) {
  const start = draft?.startTime?.slice(0, 5), end = draft?.endTime?.slice(0, 5);
  if (!start || !end || start >= end || !draft.bookingDate) return null;
  if (new Date(`${draft.bookingDate}T${start}:00+07:00`) <= now) return null;
  const selected = [...slots].filter(s => s.startTime.slice(0, 5) >= start && s.endTime.slice(0, 5) <= end)
    .sort((a, b) => a.startTime.localeCompare(b.startTime));
  const minutes = t => Number(t.slice(0, 2)) * 60 + Number(t.slice(3, 5));
  if (!selected.length || selected[0].startTime.slice(0, 5) !== start || selected.at(-1).endTime.slice(0, 5) !== end
      || selected.length !== (minutes(end) - minutes(start)) / 30
      || selected.some((s, i) => s.status !== 'AVAILABLE' || (i && selected[i - 1].endTime !== s.startTime))) return null;
  return selected.map(s => `${s.startTime}-${s.endTime}`);
}
export function draftNavigationState(userId, draft) {
  return { chatbotDraft: { userId: userId ?? 'guest', draft, expiresAt: Date.now() + TTL, generation: generation() } };
}
export function resolveChatbotDraft(userId, state) {
  const item = state?.chatbotDraft;
  const stored = loadStoredItem(userId);
  if (!item) return stored?.draft ?? null;
  if (item.userId !== (userId ?? 'guest') || item.expiresAt <= Date.now() || item.generation !== generation()) {
    return null;
  }
  return stored && stored.expiresAt >= item.expiresAt ? stored.draft : item.draft;
}

export function claimGuestDraft(user, draft) {
  clearChatbotDrafts();
  if (user?.role !== 'CUSTOMER' || !user.id) return null;
  saveChatbotDraft(user.id, draft);
  return draftNavigationState(user.id, draft);
}

export function guestDraftDestination(draft, returnTo) {
  if (typeof returnTo === 'string' && returnTo.startsWith('/customer/')) {
    const confirmMatch = /^\/customer\/courts\/(\d+)\/confirm$/.exec(returnTo);
    if (!confirmMatch) return returnTo;
    return draft?.type === 'SINGLE' && Number(draft.courtId) === Number(confirmMatch[1])
      ? returnTo
      : `/customer/courts/${confirmMatch[1]}`;
  }
  if (draft?.type === 'RECURRING') return '/customer/recurring-bookings';
  if (draft?.type === 'SINGLE' && draft.courtId) return `/customer/courts/${draft.courtId}`;
  return '/customer/courts';
}
