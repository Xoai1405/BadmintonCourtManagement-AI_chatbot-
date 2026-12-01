
export const LOGOUT_PENDING_KEY = "smashflow.logoutPending";

export function markLogoutPending() {
  localStorage.setItem(LOGOUT_PENDING_KEY, "true");
}

export function isLogoutPending() {
  return localStorage.getItem(LOGOUT_PENDING_KEY) === "true";
}

export function clearLogoutPending() {
  localStorage.removeItem(LOGOUT_PENDING_KEY);
}

// Dùng chung một request nếu nhiều luồng cùng muốn
// hoàn tất yêu cầu Logout đang chờ.
let pendingLogoutPromise = null;

export function retryPendingLogout(logoutRequest) {
  if (!isLogoutPending()) {
    return Promise.resolve();
  }

  if (!pendingLogoutPromise) {
    pendingLogoutPromise = Promise.resolve()
      .then(() => logoutRequest())
      .then(() => {
        clearLogoutPending();
      })
      .finally(() => {
        pendingLogoutPromise = null;
      });
  }

  return pendingLogoutPromise;
}
