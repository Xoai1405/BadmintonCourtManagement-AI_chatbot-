import axiosClient from "./axiosClient";
import { serviceApi } from "./serviceApi.js";

export const staffBookingStatuses = [
  { value: "ALL", label: "Tất cả" },
  { value: "PENDING", label: "Chờ xác nhận" },
  { value: "CONFIRMED", label: "Đã xác nhận" },
  { value: "CHECKED_IN", label: "Đã nhận sân" },
  { value: "COMPLETED", label: "Hoàn thành" },
  { value: "CANCELLED", label: "Đã hủy" },
  { value: "NO_SHOW", label: "No-show" },
];
export const staffRecurringStatuses = [
  { value: "ACTIVE", label: "Đang hoạt động" },
  { value: "COMPLETED", label: "Hoàn thành" },
  { value: "CANCELLED", label: "Đã hủy" },
];
export const staffBookingTypes = [{ value: "ALL", label: "Tất cả" }, { value: "SINGLE", label: "Đặt sân lẻ" }, { value: "RECURRING", label: "Lịch cố định" }];
export const bookingStatusLabel = (status) => [...staffBookingStatuses, ...staffRecurringStatuses].find((item) => item.value === status)?.label ?? status;
// "Chờ thanh toán" là trạng thái giao diện, suy ra từ PENDING + UNPAID; không tạo thêm enum DB.
export const bookingWorkflowState = (booking) => {
  const isRecurring = booking.type === "RECURRING";
  const pending = isRecurring ? booking.status === "ACTIVE" : booking.status === "PENDING";
  if (pending && booking.paymentStatus === "UNPAID") return "AWAITING_PAYMENT";
  // Với gói cố định, paidBy chỉ có sau khi nhân viên xác nhận.
  if (pending && booking.paymentStatus === "PAID" && (!isRecurring || !booking.paidBy)) return "AWAITING_CONFIRMATION";
  return "NORMAL";
};
export const bookingWorkflowLabel = (booking) => {
  const state = bookingWorkflowState(booking);
  if (state === "AWAITING_PAYMENT") return "Chờ thanh toán";
  if (state === "AWAITING_CONFIRMATION") return "Chờ xác nhận";
  return bookingStatusLabel(booking.status);
};
// Kết toán theo buổi: chỉ có sau khi nhân viên xác nhận (tiền sân đã thanh toán).
// SETTLED = Đã kết toán, PAID (chưa hủy) = Chưa kết toán, còn lại = null (hiển thị "–").
export const settlementStatus = (booking) => {
  if (booking.paymentStatus === "SETTLED") return "SETTLED";
  if (booking.paymentStatus === "PAID" && booking.status !== "CANCELLED") return "UNSETTLED";
  return null;
};
export const settlementLabel = (value) => ({ SETTLED: "Đã kết toán", UNSETTLED: "Chưa kết toán" }[value] ?? "–");
export const formatBookingMoney = (amount) => `${new Intl.NumberFormat("vi-VN").format(amount)}đ`;
export const formatBookingDate = (date) => date.split("-").reverse().join("/");
export const formatBookingDays = (days) => days.map((day) => day === 7 ? "CN" : `T${day + 1}`).join(", ");

const normalize = (value = "") => value.trim().toLocaleLowerCase("vi-VN")
  .normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d");
const normalizePhone = (value = "") => value.replace(/[\s().+-]/g, "");
// ===== Booking lẻ thật từ backend (/api/v1/staff/bookings) =====
const hhmm = (value) => (value ? String(value).slice(0, 5) : "");
// Mã phương thức thanh toán lưu trong DB -> nhãn tiếng Việt
export const paymentMethodLabel = (method) => ({ CASH: "Tiền mặt", BANK_TRANSFER: "Chuyển khoản" }[method] ?? method);
const staffApiError = (err, fallback) => new Error(
  err.response?.data?.message
  || (typeof err.response?.data === "string" ? err.response.data : "")
  || fallback,
  { cause: err },
);
function realToStaffBooking(booking) {
  const packageId = booking.recurringBookingId;
  return {
    id: booking.bookingId, code: booking.bookingCode, type: packageId ? "SESSION" : "SINGLE", isReal: true,
    // Buổi thuộc gói lịch cố định: tiền sân đã trừ ưu đãi, xác nhận / hủy ở trang gói
    ...(packageId ? { packageId: `recurring-${packageId}`, packageCode: `#${packageId}`,
      packageStatus: booking.packageStatus, discountPercent: Number(booking.discountPercent ?? 0), discountAmount: 0 } : {}),
    customer: { id: booking.customer?.userId, fullName: booking.customer?.fullName ?? "",
      phone: booking.customer?.phoneNumber ?? "", email: booking.customer?.email ?? "" },
    courtId: booking.courtId, courtName: booking.courtName, courtType: booking.courtType,
    startDate: booking.bookingDate, endDate: booking.bookingDate,
    startTime: hhmm(booking.startTime), endTime: hhmm(booking.endTime),
    status: booking.bookingStatus, paymentStatus: booking.paymentStatus,
    paymentMethodCode: booking.paymentMethod,
    courtFee: Number(booking.courtPrice ?? 0), serviceFee: Number(booking.servicePrice ?? 0), amount: Number(booking.totalAmount ?? 0),
    services: (booking.services ?? []).map((service) => ({
      serviceId: service.serviceId,
      name: service.name,
      quantity: Number(service.quantity ?? 0),
      unitPrice: Number(service.priceAtBooking ?? 0),
      priceAtBooking: Number(service.priceAtBooking ?? 0),
      subtotal: Number(service.subtotal ?? 0),
    })),
    cancellationReason: booking.cancelReason, cancelledAt: booking.cancelledAt, expireAt: booking.expireAt, createdAt: booking.createdAt,
    staffName: booking.paidBy || booking.createdByStaffName || "–",
    paymentMethod: paymentMethodLabel(booking.paymentMethod), paidAt: booking.paidAt, paidBy: booking.paidBy,
  };
}
// Thứ trong tuần backend (MON..SUN) -> số dùng ở UI (1 = Thứ 2 ... 7 = Chủ nhật)
const DAY_NUMBERS = { MON: 1, TUE: 2, WED: 3, THU: 4, FRI: 5, SAT: 6, SUN: 7 };
export const toDayNumbers = (days = []) => days.map((day) => DAY_NUMBERS[day] ?? day);
// Gói lịch cố định thật từ backend -> model UI
export function realToPackage(pkg) {
  const sessions = (pkg.sessions ?? []).map((session) => ({
    id: session.bookingId, code: session.bookingCode, type: "SESSION",
    startDate: session.bookingDate, endDate: session.bookingDate,
    startTime: hhmm(session.startTime), endTime: hhmm(session.endTime),
    status: session.bookingStatus, paymentStatus: session.paymentStatus,
    courtFee: Number(session.courtPrice ?? 0), serviceFee: Number(session.servicePrice ?? 0), amount: Number(session.totalAmount ?? 0),
  }));
  return {
    id: `recurring-${pkg.recurringBookingId}`, packageId: pkg.recurringBookingId, code: pkg.code, type: "RECURRING", isReal: true,
    customer: { id: pkg.customer?.userId, fullName: pkg.customer?.fullName ?? "",
      phone: pkg.customer?.phoneNumber ?? "", email: pkg.customer?.email ?? "" },
    courtId: pkg.courtId, courtName: pkg.courtName, courtType: pkg.courtType,
    courtImageUrl: pkg.courtImageUrl, courtDescription: pkg.courtDescription,
    startDate: pkg.startDate, endDate: pkg.endDate, startTime: hhmm(pkg.startTime), endTime: hhmm(pkg.endTime),
    daysOfWeek: toDayNumbers(pkg.daysOfWeek),
    status: pkg.status, paymentStatus: pkg.paymentStatus,
    paymentMethod: paymentMethodLabel(pkg.paymentMethod), paidAt: pkg.paidAt,
    staffName: pkg.paidByStaffName || "–", paidBy: pkg.paidByStaffName || null, expireAt: pkg.expireAt,
    amount: Number(pkg.totalAmount ?? 0), discountPercent: Number(pkg.discountPercent ?? 0),
    sessionCount: pkg.sessionCount, completedSessionCount: pkg.completedSessionCount,
    settledSessionCount: pkg.settledSessionCount, paidSessionCount: pkg.settledSessionCount,
    cancellationReason: pkg.cancelReason, cancelledAt: pkg.cancelledAt, createdAt: pkg.createdAt,
    sessions, lookupSessions: sessions,
  };
}
const staffLookupQuery = ({ fromDate = "", toDate = "", statuses = [] } = {}) => {
  const params = new URLSearchParams();
  if (fromDate) params.set("fromDate", fromDate);
  if (toDate) params.set("toDate", toDate);
  statuses.forEach((status) => params.append("statuses", status));
  return params.toString();
};
export const staffRecurringRealApi = {
  getAll: async (filters) => {
    const query = staffLookupQuery(filters);
    try { return (await axiosClient.get(`/api/v1/staff/recurring-bookings${query ? `?${query}` : ""}`)).data; }
    catch (err) { throw staffApiError(err, "Không tải được danh sách lịch cố định"); }
  },
  get: async (id) => {
    try { return (await axiosClient.get(`/api/v1/staff/recurring-bookings/${id}`)).data; }
    catch (err) { throw staffApiError(err, "Không tìm thấy gói lịch cố định."); }
  },
  confirm: async (id) => {
    try { return (await axiosClient.patch(`/api/v1/staff/recurring-bookings/${id}/confirm`)).data; }
    catch (err) { throw staffApiError(err, "Không thể xác nhận gói"); }
  },
  cancel: async (id, reason) => {
    try { return (await axiosClient.patch(`/api/v1/staff/recurring-bookings/${id}/cancel`, { reason })).data; }
    catch (err) { throw staffApiError(err, "Không thể hủy gói"); }
  },
};
export const staffBookingRealApi = {
  getBookings: async (filters) => {
    const query = staffLookupQuery(filters);
    try { return (await axiosClient.get(`/api/v1/staff/bookings${query ? `?${query}` : ""}`)).data; }
    catch (err) { throw staffApiError(err, "Không tải được danh sách booking"); }
  },
  getBooking: async (id) => {
    try { return (await axiosClient.get(`/api/v1/staff/bookings/${id}`)).data; }
    catch (err) { throw staffApiError(err, "Không tìm thấy booking. Vui lòng quay lại danh sách."); }
  },
  confirm: async (id) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/confirm`)).data; }
    catch (err) { throw staffApiError(err, "Không thể xác nhận booking"); }
  },
  checkIn: async (id) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/check-in`)).data; }
    catch (err) { throw staffApiError(err, "Không thể check-in booking"); }
  },
  cancel: async (id, reason) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/cancel`, { reason })).data; }
    catch (err) { throw staffApiError(err, "Không thể hủy booking"); }
  },
  reschedule: async (id, payload) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/reschedule`, payload)).data; }
    catch (err) { throw staffApiError(err, "Không thể dời lịch booking"); }
  },
  // Xác nhận thu đủ tiền (kết toán)
  settle: async (id) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/settle`)).data; }
    catch (err) { throw staffApiError(err, "Không thể xác nhận thu tiền"); }
  },
  complete: async (id) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/complete`)).data; }
    catch (err) { throw staffApiError(err, "Không thể hoàn thành booking"); }
  },
  noShow: async (id) => {
    try { return (await axiosClient.patch(`/api/v1/staff/bookings/${id}/no-show`)).data; }
    catch (err) { throw staffApiError(err, "Không thể đánh dấu bùng lịch"); }
  },
  addService: async (id, serviceId, quantity) => {
    try { return (await axiosClient.post(`/api/v1/staff/bookings/${id}/services`, { serviceId: Number(serviceId), quantity: Number(quantity) })).data; }
    catch (err) { throw staffApiError(err, "Không thể thêm dịch vụ vào booking"); }
  },
  removeService: async (id, serviceId) => {
    try { return (await axiosClient.delete(`/api/v1/staff/bookings/${id}/services/${serviceId}`)).data; }
    catch (err) { throw staffApiError(err, "Không thể xóa dịch vụ khỏi booking"); }
  },
};

// Thêm API xem trước lịch đặt cố định (Preview & Check conflict) //BaoDen Them
export const previewRecurringBookingApi = async (payload) => { //BaoDen Them
  const response = await axiosClient.post("/api/recurring-bookings/preview", payload); //BaoDen Them
  return response.data; //BaoDen Them
}; //BaoDen Them

// Thêm API tạo đơn đặt lịch cố định //BaoDen Them
export const createRecurringBookingApi = async (payload) => { //BaoDen Them
  const response = await axiosClient.post("/api/recurring-bookings", payload); //BaoDen Them
  return response.data; //BaoDen Them
}; //BaoDen Them

const staffBookingOptionsRequests = new Map();

export const bookingApi = {
  getStaffBookingLookup: async ({ fromDate = "", toDate = "", statuses = [] } = {}) => {
    let singleStatuses = statuses.filter((value) => value.startsWith("SINGLE:"))
      .map((value) => value.slice("SINGLE:".length));
    let recurringStatuses = statuses.filter((value) => value.startsWith("RECURRING:"))
      .map((value) => value.slice("RECURRING:".length));
    if (!statuses.length) {
      singleStatuses = ["CONFIRMED", "CHECKED_IN", "COMPLETED", "CANCELLED", "NO_SHOW"];
      recurringStatuses = ["ACTIVE", "COMPLETED", "CANCELLED"];
    }
    const [singleBookings, recurringBookings] = await Promise.all([
      staffBookingRealApi.getBookings({ fromDate, toDate, statuses: singleStatuses }),
      staffRecurringRealApi.getAll({ fromDate, toDate, statuses: recurringStatuses }),
    ]);
    return [...singleBookings.map(realToStaffBooking), ...recurringBookings.map(realToPackage)];
  },
  filterStaffBookings: (items, filters = {}) => {
    const query = { ...filters, courtIds: (filters.courtIds ?? (filters.courtId ? [filters.courtId] : [])).map(String) };
    return items.filter((booking) => normalize(booking.customer.fullName).includes(normalize(query.name))
      && normalizePhone(booking.customer.phone).includes(normalizePhone(query.phone))
      && normalize(booking.customer.email).includes(normalize(query.email))
      && (!query.courtIds.length || query.courtIds.includes(String(booking.courtId))));
  },
  getStaffBookingDetail: async (id) => {
    const groupId = String(id).match(/^recurring-(\d+)$/)?.[1];
    if (groupId) return realToPackage(await staffRecurringRealApi.get(groupId));
    // Booking lẻ và buổi thuộc gói đều lấy từ backend
    return realToStaffBooking(await staffBookingRealApi.getBooking(id));
  },
  getStaffBookingOptions: ({ includeCourts = true, includeServices = true } = {}) => {
    const requestKey = `${includeCourts}:${includeServices}`;
    if (!staffBookingOptionsRequests.has(requestKey)) {
      const request = Promise.all([
        includeCourts ? axiosClient.get("/api/v1/courts").then((res) => res.data).catch(() => []) : Promise.resolve([]),
        includeServices ? serviceApi.getAllServices() : Promise.resolve([]),
      ])
        .then(([courtsRes, services]) => ({
          courts: courtsRes.map((court) => ({ ...court, id: court.id })),
          services: services.filter((service) => service.status === "ACTIVE").map((service) => ({ ...service, id: service.serviceId })),
        }))
        .finally(() => staffBookingOptionsRequests.delete(requestKey));
      staffBookingOptionsRequests.set(requestKey, request);
    }
    return staffBookingOptionsRequests.get(requestKey);
  },
  updateStaffBookingStatus: async (id, status, input = {}) => {
    // Booking lẻ và buổi trong gói (backend)
    const realActions = { CONFIRMED: staffBookingRealApi.confirm, CHECKED_IN: staffBookingRealApi.checkIn,
      NO_SHOW: staffBookingRealApi.noShow, COMPLETED: staffBookingRealApi.complete };
    if (status === "CANCELLED") {
      return realToStaffBooking(await staffBookingRealApi.cancel(id, input.reason));
    }
    if (realActions[status]) return realToStaffBooking(await realActions[status](id));
    throw new Error("Chức năng này đang được phát triển.");
  },
  rescheduleStaffBooking: async (id, payload) =>
    realToStaffBooking(await staffBookingRealApi.reschedule(id, payload)),
  addStaffBookingService: async (id, serviceId, quantity) =>
    realToStaffBooking(await staffBookingRealApi.addService(id, serviceId, quantity)),
  removeStaffBookingService: async (id, serviceId) =>
    realToStaffBooking(await staffBookingRealApi.removeService(id, serviceId)),
  collectStaffBookingPayment: async (id) => {
    // Kết toán qua backend (booking lẻ và buổi trong gói)
    return realToStaffBooking(await staffBookingRealApi.settle(id));
  },
  cancelStaffRecurringBooking: async (id, input = {}) => {
    const reason = input.reason?.trim();
    if (!reason || reason.length > 500) throw new Error("Vui lòng nhập lý do hủy từ 1 đến 500 ký tự.");
    return realToPackage(await staffRecurringRealApi.cancel(String(id).replace(/^recurring-/, ""), reason));
  },
  // Xác nhận đã nhận tiền sân trọn gói: mọi buổi chuyển Đã xác nhận + Đã thanh toán
  confirmStaffRecurringBooking: async (id) =>
    realToPackage(await staffRecurringRealApi.confirm(String(id).replace(/^recurring-/, ""))),
  create: async (payload) => {
    try {
      const response = await axiosClient.post(
        "/api/v1/bookings",
        payload,
      );

      return response.data;
    } catch (err) {
      const message =
        err.response?.data?.message
        || err.response?.data
        || "Không thể tạo đặt sân";

      throw new Error(message, { cause: err });
    }
  },
  getMyBookingsApi: async () => {
  const response = await axiosClient.get("/api/v1/bookings/me");
  return response.data;
},
  markMyBookingPaymentSubmitted: async (bookingId) =>
    (await axiosClient.patch(`/api/v1/bookings/${bookingId}/payment-submitted`)).data,
  cancelMyBooking: async (bookingId, reason) =>
    (await axiosClient.patch(`/api/v1/bookings/${bookingId}/cancel`, { reason })).data,
  rescheduleMyBooking: async (bookingId, payload) =>
    (await axiosClient.patch(`/api/v1/bookings/${bookingId}/reschedule`, payload)).data,

  // Gói lịch cố định của khách
  getMyRecurringBookings: async () => (await axiosClient.get("/api/recurring-bookings/me")).data,
  getMyRecurringBookingDetail: async (id) => (await axiosClient.get(`/api/recurring-bookings/${id}`)).data,
  markMyRecurringPaymentSubmitted: async (id) =>
    (await axiosClient.patch(`/api/recurring-bookings/${id}/payment-submitted`)).data,
  cancelMyRecurringBooking: async (id, reason) =>
    (await axiosClient.patch(`/api/recurring-bookings/${id}/cancel`, { reason })).data,

  getBookingDetail: async(bookingId) => {
    const response = await axiosClient.get(`/api/v1/bookings/detail/${bookingId}`);
    return response.data;
  }
};
