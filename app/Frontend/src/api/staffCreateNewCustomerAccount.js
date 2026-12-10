import axiosClient from "./axiosClient";

const getErrorMessage = (err, fallback) => {
  const data = err.response?.data;
  if (typeof data === "string" && data) return data; // 404 trả về chuỗi thuần
  return data?.message || data?.error || fallback;
};

const request = async (operation, fallback) => {
  try {
    const response = await operation();
    return response.data;
  } catch (err) {
    throw new Error(getErrorMessage(err, fallback), { cause: err });
  }
};

export const staffCreateNewCustomerAccount = {
  createNewCustomerAccount: (payload) => request(
    () => axiosClient.post("/api/v1/staff/customers", payload),
    "Tạo tài khoản khách hàng tại quầy thất bại, vui lòng thử lại",
  ),

}