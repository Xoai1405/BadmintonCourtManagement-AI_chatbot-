
const AUTH_SESSION_LOCK = "smashflow-auth-session";

export function withAuthSessionLock(callback) {
  // Web Locks đồng bộ thao tác giữa các tab cùng Origin.
  if (
    typeof navigator !== "undefined" &&
    navigator.locks?.request
  ) {
    return navigator.locks.request(
      AUTH_SESSION_LOCK,
      { mode: "exclusive" },
      callback
    );
  }

  // Fallback cho trình duyệt không hỗ trợ Web Locks.
  // Chỉ đảm bảo luồng gọi tại tab hiện tại.
  return callback();
}
