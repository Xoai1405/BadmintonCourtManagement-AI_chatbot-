import { courtApi } from "../../api/CourtApi";
import { claimGuestDraft, resolveChatbotDraft, selectDraftSlots, clearChatbotDrafts } from "../../utils/chatbotBookingDraft";
import { useEffect, useState } from "react";
import { useLocation, useNavigate, useParams } from "react-router-dom";
import {
  AlertCircle,
  ArrowLeft,
  Banknote,
  CalendarClock,
  LayoutGrid,
  MessageCircle,
} from "lucide-react";

import { bookingApi } from "../../api/bookingApi";
import AuthRequiredModal from "../../components/auth/AuthRequiredModal";
import { useAuth } from "../../hooks/useAuth";
import { getCourtTypeLabel } from "../../utils/CourtUtils";
import BookingSuccessModal from "../../components/booking/BookingSuccessModal";
import {
  clearPendingBooking,
  savePendingBooking,
} from "../../utils/pendingBookingStorage";

export default function BookingConfirm() {
  const { id } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const { user } = useAuth();
  const [draft] = useState(() => location.state?.chatbotDraft
    ? resolveChatbotDraft(user?.id, location.state) : null);
  const [bookingData, setBookingData] = useState(null);

  const { courtId, bookingDate, startTime, endTime } = draft ?? {};
  const hasValidBookingData = draft?.type === "SINGLE" && Number(id) === Number(courtId)
    && bookingDate && startTime && endTime;

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState("");
  const [showSuccessModal, setShowSuccessModal] = useState(false);
  const [showAuthModal, setShowAuthModal] = useState(false);
  const [bookingResult, setBookingResult] = useState(null);
  useEffect(() => {
    if (!hasValidBookingData) {
      navigate('/customer/courts/' + id, { replace: true });
      return;
    }
    let active = true;
    Promise.all([courtApi.getCourt(id), courtApi.getAvailability(id, bookingDate)])
      .then(([court, { slots }]) => {
        if (!active) return;
        const ids = selectDraftSlots(slots, draft);
        if (!ids) {
          setSubmitError('Khung giờ ' + startTime + '–' + endTime + ' ngày ' + bookingDate + ' không còn trống. Vui lòng chọn lại.');
          return;
        }
        const selectedSlots = slots.filter(s => ids.includes(s.startTime + '-' + s.endTime));
        setBookingData({ court, selectedSlots });
      })
      .catch(() => {
        if (active) setSubmitError('Không thể kiểm tra lịch sân. Vui lòng thử lại.');
      });
    return () => { active = false; };
  }, [bookingDate, draft, endTime, hasValidBookingData, id, navigate, startTime]);

  if (!bookingData) return (
    <div className="p-6" role="status">
      {submitError || "Đang kiểm tra lịch và giá sân…"}
      {submitError && <button className="ml-3 underline" onClick={() => navigate('/customer/courts/' + id)}>Chọn lại</button>}
    </div>
  );

  const { court, selectedSlots } = bookingData;
  const slotCount = selectedSlots.length;
  const durationHours = slotCount * 0.5;

  const previewTotalPrice = selectedSlots.reduce((sum, slot) => sum + Number(slot.price) / 2, 0);

  const unitPrice = Number(
    court.priceNormalHour ?? court.basePrice ?? court.price_normal_hour ?? 0,
  );

  // Gọi backend để tạo Booking.
  // axiosClient tự gửi Bearer token qua interceptor.
  const submitBooking = async () => {
    try {
      setIsSubmitting(true);
      setSubmitError("");

      const booking = await bookingApi.create({
        courtId,
        bookingDate,
        startTime,
        endTime,
      });

      clearPendingBooking();
      clearChatbotDrafts();
      // bookingResult là dữ liệu thật backend trả về:
      // bookingCode, totalAmount, expireAt, PENDING...
      setBookingResult(booking);
      setShowSuccessModal(true);
    } catch (error) {
      // Bao gồm 409 khi một khách khác vừa giữ/đặt cùng khung giờ.
      setSubmitError(
        error.message || "Không thể tạo đặt sân. Vui lòng thử lại.",
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleConfirmBooking = async () => {
    if (!user) {
      savePendingBooking(draft);
      setShowAuthModal(true);
      return;
    }

    await submitBooking();
  };

  const handleAuthSuccess = (loggedInUser) => {
    setShowAuthModal(false);
    clearPendingBooking();
    const state = claimGuestDraft(loggedInUser, draft);
    navigate(state ? location.pathname : "/", { replace: true, state });
  };

  const handleCancelBooking = () => {
    clearChatbotDrafts();
    clearPendingBooking();
    navigate(`/customer/courts/${courtId}`);
  };

  // Sau khi backend tạo booking, giá backend tính là giá chính thức.
  const confirmedTotal = Number(
    bookingResult?.totalAmount ?? previewTotalPrice,
  );

  return (
    <div className="min-h-screen bg-gray-50/50 pb-20">

      <div className="max-w-4xl mx-auto px-4 mt-8">
        <button
          type="button"
          onClick={() => navigate(`/customer/courts/${courtId}`)}
          className="flex items-center gap-1 text-[13px] text-[#00C475] font-medium mb-4 hover:underline"
        >
          <ArrowLeft size={14} />
          Quay lại đặt sân
        </button>

        <h1 className="text-[22px] font-bold text-gray-800 mb-6">
          Đặt sân - {court.name}
        </h1>

        {submitError && (
          <div className="mb-6 bg-red-50 border border-red-200 rounded-xl p-4 flex items-start gap-3">
            <AlertCircle className="text-red-500 shrink-0 mt-0.5" size={22} />

            <div className="flex-1">
              <h3 className="text-sm font-bold text-red-800">
                Xác nhận không thành công
              </h3>

              <p className="text-sm text-red-600 mt-1">{submitError}</p>

              <button
                type="button"
                onClick={() => navigate(`/customer/courts/${courtId}`)}
                className="mt-3 px-4 py-2 bg-white border border-red-200 text-red-600 text-xs font-bold rounded-lg hover:bg-red-50 transition-colors shadow-sm"
              >
                ← Quay lại chọn khung giờ khác
              </button>
            </div>
          </div>
        )}

        <div className="bg-white rounded-2xl shadow-[0_2px_20px_-5px_rgba(0,0,0,0.05)] p-8">
          <div className="mb-8">
            <h2 className="text-xl font-bold text-gray-800 mb-1">
              Xác nhận đặt sân
            </h2>

            <p className="text-sm text-gray-400">
              Vui lòng kiểm tra lại thông tin trước khi đặt sân
            </p>
          </div>

          <div className="flex flex-col">
            <div className="flex items-start gap-4 py-5 border-b border-gray-100">
              <div className="w-12 h-12 bg-emerald-50 rounded-xl flex items-center justify-center text-[#00C475] shrink-0">
                <LayoutGrid size={24} strokeWidth={1.5} />
              </div>

              <div className="flex-1 grid grid-cols-2 gap-4 items-center h-12">
                <span className="text-gray-500 font-medium">Sân</span>

                <div>
                  <p className="font-bold text-gray-800">{court.name}</p>

                  <p className="text-sm text-gray-500 mt-0.5">
                    {getCourtTypeLabel(court.courtType)}
                  </p>
                </div>
              </div>
            </div>

            <div className="flex items-start gap-4 py-5 border-b border-gray-100">
              <div className="w-12 h-12 bg-emerald-50 rounded-xl flex items-center justify-center text-[#00C475] shrink-0">
                <CalendarClock size={24} strokeWidth={1.5} />
              </div>

              <div className="flex-1 grid grid-cols-2 gap-4 items-center h-12">
                <span className="text-gray-500 font-medium">Thời gian</span>

                <div>
                  <p className="font-bold text-gray-800">
                    {startTime} - {endTime}
                  </p>

                  <p className="text-sm text-gray-500 mt-0.5">
                    {bookingDate}
                    {slotCount > 0 && (
                      <>
                        {" "}
                        · {slotCount} khung · {durationHours} giờ
                      </>
                    )}
                  </p>
                </div>
              </div>
            </div>

            <div className="flex items-start gap-4 py-5">
              <div className="w-12 h-12 bg-emerald-50 rounded-xl flex items-center justify-center text-[#00C475] shrink-0">
                <Banknote size={24} strokeWidth={1.5} />
              </div>

              <div className="flex-1 grid grid-cols-2 gap-4 items-center h-12">
                <span className="text-gray-500 font-bold uppercase tracking-wide">
                  Tổng tiền dự kiến
                </span>

                <div>
                  <p className="font-bold text-xl text-[#00C475]">
                    {previewTotalPrice.toLocaleString("vi-VN")}đ
                  </p>

                  {unitPrice > 0 && (
                    <p className="text-sm text-gray-500 mt-0.5">
                      Giá hiển thị có thể thay đổi theo giờ cao điểm
                    </p>
                  )}
                </div>
              </div>
            </div>
          </div>

          <div className="flex justify-end gap-3 mt-8">
            <button
              type="button"
              onClick={handleCancelBooking}
              disabled={isSubmitting}
              className="px-8 py-2.5 bg-white border border-gray-200 text-gray-700 rounded-lg text-sm font-semibold hover:bg-gray-50 transition-colors disabled:opacity-50"
            >
              Hủy
            </button>

            <button
              type="button"
              onClick={handleConfirmBooking}
              disabled={isSubmitting}
              className="px-8 py-2.5 rounded-lg text-sm font-semibold text-white transition-colors bg-[#00C475] hover:bg-[#00B068] disabled:bg-gray-400 disabled:cursor-not-allowed"
            >
              {isSubmitting ? "Đang xử lý..." : "Xác nhận đặt sân"}
            </button>
          </div>
        </div>
      </div>

      <button className="fixed bottom-8 right-8 w-14 h-14 bg-[#00C475] rounded-full flex items-center justify-center text-white shadow-lg hover:bg-[#00B068] transition-colors">
        <MessageCircle size={28} />
      </button>

      <AuthRequiredModal
        open={showAuthModal}
        onClose={() => { clearPendingBooking(); setShowAuthModal(false); }}
        onSuccess={handleAuthSuccess}
      />

      {showSuccessModal && (
        <BookingSuccessModal
          title="Gửi yêu cầu đặt sân thành công"
          rows={[
            { label: "Mã booking", value: bookingResult?.bookingCode },
            { label: "Sân", value: court.name },
            { label: "Thời gian", value: `${bookingDate} · ${startTime} - ${endTime}` },
          ]}
          totalLabel="Tổng tiền"
          totalText={`${confirmedTotal.toLocaleString("vi-VN")}đ`}
          payment={bookingResult?.id ? {
            id: bookingResult.id,
            code: bookingResult.bookingCode,
            total: `${confirmedTotal.toLocaleString("vi-VN")}đ`,
            label: "booking",
          } : null}
          onConfirmPayment={(data) => bookingApi.markMyBookingPaymentSubmitted(data.id)}
          detailPath={bookingResult?.id ? `/customer/bookings/${bookingResult.id}` : "/customer/bookings"}
          onClose={() => setShowSuccessModal(false)}
        />
      )}
    </div>
  );
}
