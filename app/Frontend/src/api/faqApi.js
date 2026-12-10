
import axiosClient from "./axiosClient";

const BASE_URL = "/api/v1/admin/faqs";

function getErrorMessage(error, fallback) {
  const data = error.response?.data;

  if (typeof data === "string" && data.trim()) {
    return data;
  }

  if (data?.message) {
    return data.message;
  }

  return fallback;
}

export const faqApi = {
  getFaqs: async (filters = {}) => {
    try {
      const response = await axiosClient.get(BASE_URL, {
        params: {
          keyword: filters.keyword || undefined,
          category: filters.category || undefined,
          status: filters.status || undefined,
          page: filters.page ?? 0,
          size: filters.size ?? 10,
          sortBy: filters.sortBy ?? "updatedAt",
          direction: filters.direction ?? "DESC",
        },
      });

      return response.data;
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể tải danh sách FAQ."),
        { cause: error },
      );
    }
  },

  getStatistics: async () => {
    try {
      const response = await axiosClient.get(`${BASE_URL}/statistics`);
      return response.data;
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể tải thống kê FAQ."),
        { cause: error },
      );
    }
  },

  getFaqById: async (id) => {
    try {
      const response = await axiosClient.get(`${BASE_URL}/${id}`);
      return response.data;
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể tải chi tiết FAQ."),
        { cause: error },
      );
    }
  },

  createFaq: async (payload) => {
    try {
      const response = await axiosClient.post(BASE_URL, payload);
      return response.data;
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể tạo FAQ."),
        { cause: error },
      );
    }
  },

  updateFaq: async (id, payload) => {
    try {
      const response = await axiosClient.put(
        `${BASE_URL}/${id}`,
        payload,
      );
      return response.data;
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể cập nhật FAQ."),
        { cause: error },
      );
    }
  },

  updateFaqStatus: async (id, status) => {
    try {
      const response = await axiosClient.patch(
        `${BASE_URL}/${id}/status`,
        { status },
      );
      return response.data;
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể thay đổi trạng thái FAQ."),
        { cause: error },
      );
    }
  },

  deleteFaq: async (id) => {
    try {
      await axiosClient.delete(`${BASE_URL}/${id}`);
    } catch (error) {
      throw new Error(
        getErrorMessage(error, "Không thể xóa FAQ."),
        { cause: error },
      );
    }
  },
};
