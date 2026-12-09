import axiosClient from "./axiosClient";

const getErrorMessage = (err, fallback) => {
  const data = err.response?.data;
  if (typeof data === "string" && data.trim()) return data;
  return data?.message || data?.error || fallback;
};

export const profileApi = {
  getProfile: async () => {
    try {
      const response = await axiosClient.get("/api/v1/profile");
      return response.data;
    } catch (err) {
      throw new Error(getErrorMessage(err, "Không thể tải thông tin cá nhân"), { cause: err });
    }
  },

  updateProfile: async (payload) => {
    try {
      const response = await axiosClient.put("/api/v1/profile", payload);
      return response.data;
    } catch (err) {
      throw new Error(getErrorMessage(err, "Cập nhật thông tin cá nhân thất bại"), { cause: err });
    }
  },
};
