const PENDING_BOOKING_KEY = "smashflow_pending_booking";

function isValidDraft(draft) {
  return Boolean(
    draft &&
      Number(draft.courtId) > 0 &&
      typeof draft.bookingDate === "string" &&
      draft.bookingDate &&
      typeof draft.startTime === "string" &&
      draft.startTime &&
      typeof draft.endTime === "string" &&
      draft.endTime,
  );
}

export function savePendingBooking(bookingData) {
  if (!isValidDraft(bookingData)) return;
  try {
    sessionStorage.setItem(PENDING_BOOKING_KEY, JSON.stringify({ ...bookingData, expiresAt: Date.now() + 30 * 60 * 1000 }));
  } catch {
    // Bỏ qua nếu trình duyệt chặn sessionStorage
  }
}

export function loadPendingBooking(expectedCourtId) {
  try {
    const raw = sessionStorage.getItem(PENDING_BOOKING_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!isValidDraft(parsed) || !(parsed.expiresAt > Date.now())) {
      sessionStorage.removeItem(PENDING_BOOKING_KEY);
      return null;
    }
    if (
      expectedCourtId !== undefined &&
      Number(parsed.courtId) !== Number(expectedCourtId)
    ) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function clearPendingBooking() {
  try {
    sessionStorage.removeItem(PENDING_BOOKING_KEY);
  } catch {
    // Bỏ qua nếu trình duyệt chặn sessionStorage
  }
}
