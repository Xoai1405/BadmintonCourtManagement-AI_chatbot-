import axios from "axios";
import { withAuthSessionLock } from "./sessionLock";
import { isLogoutPending } from "./logoutState";
import { setAccessToken, clearAccessToken } from "./accessTokenStore";

const refreshClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  withCredentials: true,
});

function mapUser(data) {
  return {
    id: data.id,
    fullName: data.fullName,
    email: data.email,
    phoneNumber: data.phoneNumber,
    role: data.role,
  };
}

async function performRefresh() {
  try {
    const response = await refreshClient.post("/api/v1/auth/refresh");

    const data = response.data;

    if (data?.token == null || data?.id == null || !data?.role) {
      throw new Error("Invalid refresh response from server");
    }

    // Không chấp nhận kết quả Refresh đến muộn
    // sau khi người dùng đã yêu cầu Logout.
    if (isLogoutPending()) {
      clearAccessToken();

      throw new Error("Refresh result discarded because logout is pending");
    }

    const user = mapUser(data);

    // Cập nhật Access Token
    setAccessToken(data.token);

    // Thông báo AuthContext cập nhật User
    window.dispatchEvent(
      new CustomEvent("auth:session-refreshed", {
        detail: user,
      }),
    );

    return user;
  } catch (error) {
    if (error.response?.status === 401) {
      clearAccessToken();

      window.dispatchEvent(new Event("auth:unauthorized"));
    }

    throw error;
  }
}

// Single-flight Promise
let refreshPromise = null;

export function refreshSession() {
  if (isLogoutPending()) {
    return Promise.reject(
      new Error("Refresh is blocked because logout is pending"),
    );
  }

  if (!refreshPromise) {
    refreshPromise = withAuthSessionLock(async () => {
      // Kiểm tra lại sau khi lấy được Lock.
      // Một tab khác có thể đã yêu cầu Logout
      // trong lúc tab này đang chờ.
      if (isLogoutPending()) {
        throw new Error("Refresh is blocked because logout is pending");
      }

      return performRefresh();
    }).finally(() => {
      refreshPromise = null;
    });
  }

  return refreshPromise;
}
