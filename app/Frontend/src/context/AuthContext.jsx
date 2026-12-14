import { clearChatbotDrafts } from "../utils/chatbotBookingDraft";

import {
  createContext,
  useState,
  useEffect,
  useCallback,
} from "react";

import { authApi } from "../api/authApi";

import {
  setAccessToken,
  clearAccessToken,
} from "../auth/accessTokenStore";

import { refreshSession } from "../auth/refreshSession";

import {
  LOGOUT_PENDING_KEY,
  markLogoutPending,
  isLogoutPending,
  retryPendingLogout,
  clearLogoutPending,
} from "../auth/logoutState";
import { clearPendingBooking } from "../utils/pendingBookingStorage";

export const AuthContext = createContext(null);

export const AUTH_STATUS = {
  INITIALIZING: "INITIALIZING",
  AUTHENTICATED: "AUTHENTICATED",
  UNAUTHENTICATED: "UNAUTHENTICATED",
  RESTORE_FAILED: "RESTORE_FAILED",
};

// Chuẩn hóa User từ Login/Refresh Response
function mapUser(data) {
  return {
    id: data.id,
    fullName: data.fullName,
    email: data.email,
    phoneNumber: data.phoneNumber,
    role: data.role,
  };
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);

  const [authStatus, setAuthStatus] = useState(
    AUTH_STATUS.INITIALIZING
  );

  // Xóa trạng thái xác thực ở Frontend
  const clearAuthState = useCallback(() => {
    clearChatbotDrafts();
    clearAccessToken();
    setUser(null);
    setAuthStatus(AUTH_STATUS.UNAUTHENTICATED);
  }, []);

  // Login
  const login = useCallback(async (credentials) => {
    // Hoàn tất Logout cũ trước khi tạo Session mới
    try {
      await retryPendingLogout(authApi.logout);
    } catch {
      throw new Error(
        "Không thể hoàn tất phiên đăng xuất trước đó. Vui lòng thử lại."
      );
    }

    const data = await authApi.login(credentials);

    if (!data?.token) {
      throw new Error(
        "Backend không trả về access token"
      );
    }

    const userData = mapUser(data);

    // Lưu Access Token trong Memory
    setAccessToken(data.token);

    // Cập nhật User
    setUser(userData);

    // Đăng nhập thành công
    setAuthStatus(AUTH_STATUS.AUTHENTICATED);

    clearLogoutPending();

    return userData;
  }, []);

  // Logout
  const logout = useCallback(async () => {
    // 1. Ghi nhận yêu cầu Logout trước khi xóa trạng thái
    markLogoutPending();

    // 2. Local Logout ngay lập tức
    clearPendingBooking();
    clearAuthState();

    // 3. Yêu cầu Backend thu hồi Session
    try {
      await authApi.logout();

      // 4. Chỉ xóa Pending khi Backend xác nhận thành công
      clearLogoutPending();

      return { serverRevoked: true };

    } catch (error) {
      // Giữ Pending để thử lại ở lần mở ứng dụng sau
      return { serverRevoked: false };
    }
  }, [clearAuthState]);

  // Lắng nghe các sự kiện xác thực
  useEffect(() => {
    const handleUnauthorized = () => {
      // Initial refresh returns 401 for guests. Preserve their tab's draft.
      if (user) clearAuthState();
      else setAuthStatus(AUTH_STATUS.UNAUTHENTICATED);
    };

    // Đồng bộ Logout từ tab khác
    const handleStorageChange = (event) => {
      if (
        event.key === LOGOUT_PENDING_KEY &&
        event.newValue === "true"
      ) {
        clearAuthState();
      }
    };

    // Cập nhật User sau khi Refresh thành công
    const handleSessionRefreshed = (event) => {
      if (isLogoutPending()) return;

      const data = event.detail;

      if (data?.id == null || !data?.role) {
        return;
      }

      setUser(mapUser(data));
      setAuthStatus(AUTH_STATUS.AUTHENTICATED);
    };

    // Xử lý lỗi mạng hoặc Server khi Restore
    const handleRestoreFailed = () => {
      if (isLogoutPending()) {
        clearAuthState();
        return;
      }

      setAuthStatus(AUTH_STATUS.RESTORE_FAILED);
    };

    window.addEventListener(
      "auth:unauthorized",
      handleUnauthorized
    );

    window.addEventListener(
      "auth:session-refreshed",
      handleSessionRefreshed
    );

    window.addEventListener(
      "auth:restore-failed",
      handleRestoreFailed
    );

    window.addEventListener(
      "storage",
      handleStorageChange
    );

    return () => {
      window.removeEventListener(
        "auth:unauthorized",
        handleUnauthorized
      );

      window.removeEventListener(
        "auth:session-refreshed",
        handleSessionRefreshed
      );

      window.removeEventListener(
        "auth:restore-failed",
        handleRestoreFailed
      );

      window.removeEventListener(
        "storage",
        handleStorageChange
      );
    };
  }, [clearAuthState, user]);

  // Xóa Access Token và User cũ từ phiên bản localStorage trước đây
  useEffect(() => {
    localStorage.removeItem("token");
    localStorage.removeItem("user");
  }, []);

  // Restore Session khi ứng dụng khởi động
  useEffect(() => {
    let isMounted = true;

    const restore = async () => {
      // Logout Pending luôn được ưu tiên
      // Tuyệt đối không gọi Refresh trong trường hợp này
      if (isLogoutPending()) {
        try {
          await retryPendingLogout(authApi.logout);
        } catch {
          // Giữ Pending để lần sau thử lại
        }

        if (isMounted) {
          setAuthStatus(AUTH_STATUS.UNAUTHENTICATED);
        }

        return;
      }

      try {
        await refreshSession();

        // refreshSession phát event auth:session-refreshed
        // để cập nhật User và Auth Status

      } catch (error) {
        if (!isMounted) return;

        // Logout có thể xảy ra trong khi Restore đang chạy
        if (isLogoutPending()) {
          setAuthStatus(AUTH_STATUS.UNAUTHENTICATED);
          return;
        }

        if (error.response?.status === 401) {
          setAuthStatus(AUTH_STATUS.UNAUTHENTICATED);
        } else {
          setAuthStatus(AUTH_STATUS.RESTORE_FAILED);
        }
      }
    };

    restore();

    return () => {
      isMounted = false;
    };
  }, []);

  // isAuthenticated được suy ra từ authStatus và User
  const isAuthenticated =
    authStatus === AUTH_STATUS.AUTHENTICATED &&
    Boolean(user);

  // Đồng bộ lại thông tin User (và Access Token mới nếu có) sau khi cập nhật hồ sơ
  const updateUser = useCallback((profileData) => {
    if (!profileData) return;
    if (profileData.token) {
      setAccessToken(profileData.token);
    }
    setUser((prev) =>
      mapUser({
        ...(prev || {}),
        ...profileData,
      })
    );
  }, []);

  const value = {
    user,
    authStatus,
    isAuthenticated,
    login,
    logout,
    updateUser,
  };

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}
