// Mock còn dùng cho luồng thêm khách tại quầy và cấu hình giờ mặc định.

const MOCK_DELAY_MS = 400;
const wait = (ms = MOCK_DELAY_MS) => new Promise((resolve) => setTimeout(resolve, ms));

// ---------------------------------------------------------------- Cấu hình chung
export const mockBusinessHours = { openTime: "06:00", closeTime: "23:00" };

export const PAYMENT_METHODS = [
  { value: "CASH", label: "Tiền mặt" },
  { value: "BANK_TRANSFER", label: "Chuyển khoản" },
];

// ---------------------------------------------------------------- Khách hàng
let customers = [
  { userId: 101, fullName: "Nguyễn Văn An", phoneNumber: "0909123456", email: "an.nguyen@email.com", totalBookings: 24, isFrequent: true },
  { userId: 102, fullName: "Trần Thị Bình", phoneNumber: "0912456789", email: "binh.tran@email.com", totalBookings: 3, isFrequent: false },
  { userId: 103, fullName: "Lê Hoàng Cường", phoneNumber: "0987654321", email: "cuong.le@email.com", totalBookings: 15, isFrequent: true },
  { userId: 104, fullName: "Phạm Minh Dũng", phoneNumber: "0934111222", email: "dung.pham@email.com", totalBookings: 0, isFrequent: false },
  { userId: 105, fullName: "Võ Thị Hạnh", phoneNumber: "0978333444", email: "hanh.vo@email.com", totalBookings: 8, isFrequent: true },
  { userId: 106, fullName: "Đặng Quốc Khánh", phoneNumber: "0965777888", email: "khanh.dang@email.com", totalBookings: 1, isFrequent: false },
];

// ---------------------------------------------------------------- Helpers thời gian
export const toMinutes = (hhmm) => {
  const [h, m] = hhmm.split(":").map(Number);
  return h * 60 + m;
};

export const toHHMM = (minutes) =>
  `${String(Math.floor(minutes / 60)).padStart(2, "0")}:${String(minutes % 60).padStart(2, "0")}`;

const formatLocalDate = (date) =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;

export const todayString = () => formatLocalDate(new Date());

export const formatVnd = (value) => `${new Intl.NumberFormat("vi-VN").format(Math.round(value || 0))}đ`;

export const mockStaffBookingApi = {
  async createCustomer({ fullName, phoneNumber, email }) {
    await wait();
    const phone = phoneNumber.replace(/\D/g, "");
    if (customers.some((c) => c.phoneNumber === phone)) {
      throw new Error("Số điện thoại này đã tồn tại trong hệ thống.");
    }
    const customer = {
      userId: Math.max(...customers.map((c) => c.userId)) + 1,
      fullName: fullName.trim(),
      phoneNumber: phone,
      email: email.trim(),
      totalBookings: 0,
      isFrequent: false,
    };
    customers = [customer, ...customers];
    return customer;
  },
};
