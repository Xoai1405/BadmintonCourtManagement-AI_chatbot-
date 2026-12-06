import axiosClient from "./axiosClient";

export const adminApi = {
  getStaffAccounts: async () => {
    const response = await axiosClient.get("/api/admin/staffs");
    return response.data;
  },

  createStaffAccount: async (payload) => {
    try {
      const response = await axiosClient.post("/api/admin/staffs", payload);
      return response.data;
    } catch (err) {
      const data = err.response?.data;
      const message = (typeof data === "string" ? data : data?.message) || "Không thể tạo tài khoản nhân viên";
      throw new Error(message, { cause: err });
    }
  },

  updateStaffAccount: async (id, payload) => {
    try {
      const response = await axiosClient.put(`/api/admin/staffs/${id}`, payload);
      return response.data;
    } catch (err) {
      const data = err.response?.data;
      const message = (typeof data === "string" ? data : data?.message) || "Không thể cập nhật tài khoản nhân viên";
      throw new Error(message, { cause: err });
    }
  },

  deleteStaffAccount: async (id) => {
    try {
      await axiosClient.delete(`/api/admin/staffs/${id}`);
    } catch (err) {
      const data = err.response?.data;
      const message = (typeof data === "string" ? data : data?.message) || "Không thể xóa tài khoản nhân viên";
      throw new Error(message, { cause: err });
    }
  },

  setStaffAccountStatus: async (id, status) => {
    try {
      const response = await axiosClient.patch(`/api/admin/staffs/${id}/status`, { status });
      return response.data;
    } catch (err) {
      const data = err.response?.data;
      const message = (typeof data === "string" ? data : data?.message) || "Không thể đổi trạng thái tài khoản";
      throw new Error(message, { cause: err });
    }
  },

  getCustomers: async (filters = {}) => {
    const params = {};
    if (filters.name?.trim()) params.name = filters.name.trim();
    if (filters.phone?.trim()) params.phone = filters.phone.trim();
    if (filters.email?.trim()) params.email = filters.email.trim();

    const response = await axiosClient.get("/api/admin/customers", { params });
    return response.data;
  },

  getCustomerBookings: async (id) => {
    try {
      const response = await axiosClient.get(`/api/admin/customers/${id}/bookings`);
      return Array.isArray(response.data) ? response.data : [];
    } catch {
      return [];
    }
  },

  getCustomerBookingDetail: async (customerId, bookingId) => {
    try {
      const response = await axiosClient.get(`/api/admin/customers/bookings/${bookingId}/detail`);
      return response.data;
    } catch {
      return null;
    }
  },

  getDiscountConfigs: async () => {
    const response = await axiosClient.get("/api/admin/discount_configs");
    return response.data;
  },

  createDiscountConfig: async (payload) => {
    try {
      const response = await axiosClient.post("/api/admin/discount_configs", payload);
      return response.data;
    } catch (err) {
      const message = err.response?.data?.message || err.response?.data || "Không thể tạo mức chiết khấu";
      throw new Error(message, { cause: err });
    }
  },

  updateDiscountConfig: async (id, payload) => {
    try {
      const response = await axiosClient.put(`/api/admin/discount_configs/${id}`, payload);
      return response.data;
    } catch (err) {
      const message = err.response?.data?.message || err.response?.data || "Không thể cập nhật mức chiết khấu";
      throw new Error(message, { cause: err });
    }
  },

  deleteDiscountConfig: async (id) => {
    try {
      await axiosClient.delete(`/api/admin/discount_configs/${id}`);
    } catch (err) {
      const message = err.response?.data?.message || err.response?.data || "Không thể xóa mức chiết khấu";
      throw new Error(message, { cause: err });
    }
  },
};
