import axios from "axios";

import { getAccessToken } from "../auth/accessTokenStore";
import { refreshSession } from "../auth/refreshSession";
import { isLogoutPending } from "../auth/logoutState";
const axiosClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,

  headers: {
    "Content-Type": "application/json",
  },

  // Cho phép Browser gửi và nhận Cookie cross-origin
  withCredentials: true,
});

// Không tự động Refresh khi request thuộc nhóm Auth API
function isAuthEndpoint(url = "") {
  return url.includes("/api/v1/auth/");
}

// Request Interceptor
axiosClient.interceptors.request.use(
  (config) => {
    // Chặn API nghiệp vụ khi người dùng đã yêu cầu Logout.
    // Các Auth API như Logout và Login vẫn được phép.
    if (isLogoutPending() && !isAuthEndpoint(config.url)) {
      return Promise.reject(new axios.CanceledError("Logout is pending"));
    }

    const token = getAccessToken();

    config.headers = config.headers || {};

    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    } else {
      delete config.headers.Authorization;
    }

    config._accessToken = token;

    return config;
  },
  (error) => Promise.reject(error),
);

// Response Interceptor
axiosClient.interceptors.response.use(
  (response) => response,

  async (error) => {
    const originalRequest = error.config;
    const status = error.response?.status;

    // Người dùng đã yêu cầu Logout.
    // Không được tự động Refresh trong trạng thái này.
    if (isLogoutPending()) {
      return Promise.reject(error);
    }

    // Không xử lý những lỗi không phải 401
    if (status !== 401 || !originalRequest) {
      return Promise.reject(error);
    }

    // Không Refresh các API xác thực
    if (isAuthEndpoint(originalRequest.url)) {
      return Promise.reject(error);
    }

    // Request này đã được Retry nhưng vẫn nhận 401
    // Không tiếp tục Refresh để tránh vòng lặp vô hạn
    if (originalRequest._retry) {
      window.dispatchEvent(new Event("auth:unauthorized"));

      return Promise.reject(error);
    }

    const currentToken = getAccessToken();

    // Không còn Access Token hợp lệ trong Memory
    if (!currentToken) {
      window.dispatchEvent(new Event("auth:unauthorized"));

      return Promise.reject(error);
    }

    originalRequest._retry = true;

    try {
      // Một request khác có thể đã Refresh thành công
      // trong lúc request này đang chờ response
      if (originalRequest._accessToken !== currentToken) {
        return axiosClient(originalRequest);
      }

      // Chờ Refresh Promise dùng chung
      await refreshSession();

      // Request Interceptor sẽ tự lấy Access Token mới
      return axiosClient(originalRequest);
    } catch (refreshError) {
      // Refresh API trả 401 thì refreshSession đã phát
      // auth:unauthorized để AuthContext xử lý.

      // Với lỗi mạng, 5xx hoặc lỗi khác,
      // không tự động đăng xuất người dùng.
      if (refreshError.response?.status !== 401) {
        window.dispatchEvent(new Event("auth:restore-failed"));
      }

      return Promise.reject(refreshError);
    }
  },
);

export default axiosClient;
