import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { CheckCircle2, Clock, CreditCard, X } from "lucide-react";
import PaymentQrModal from "./PaymentQrModal";

// Popup "Gửi yêu cầu ... thành công" dùng chung cho đặt sân lẻ (BookingConfirm)
// và đặt lịch cố định (RecurringBooking), để hai nơi đồng nhất giao diện / nội dung.
//
// Props:
//  - title: tiêu đề popup
//  - rows: [{ label, value }] các dòng thông tin
//  - totalLabel, totalText: dòng tổng tiền (totalText đã định dạng, vd "78.000đ")
//  - payment: { id, code, total, label } truyền cho popup QR
//  - onConfirmPayment(payment): Promise, gọi API báo đã thanh toán
//  - detailPath: trang chi tiết của booking vừa tạo
//  - onClose: đóng popup (nút X)
export default function BookingSuccessModal({
  title,
  rows = [],
  totalLabel = "Tổng tiền",
  totalText,
  payment,
  onConfirmPayment,
  detailPath,
  onClose,
}) {
  const navigate = useNavigate();
  const [isPaymentOpen, setIsPaymentOpen] = useState(false);
  const [paid, setPaid] = useState(false);

  return (
    <>
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-900/60 backdrop-blur-sm px-4">
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="booking-success-title"
          className="relative bg-white rounded-2xl shadow-xl w-full max-w-[460px] max-h-[95vh] overflow-y-auto p-8 text-center"
        >
          <button
            type="button"
            aria-label="Đóng"
            onClick={onClose}
            className="absolute top-4 right-4 text-gray-400 hover:bg-gray-100 p-1.5 rounded-full transition-colors"
          >
            <X size={20} />
          </button>

          {/* a. Icon */}
          <div className="w-16 h-16 bg-[#00C475] text-white rounded-full flex items-center justify-center mx-auto mb-5 shadow-sm">
            <CheckCircle2 size={36} strokeWidth={2.5} />
          </div>

          <h2 id="booking-success-title" className="text-xl font-bold text-gray-800 mb-3">
            {title}
          </h2>

          {/* b. Nhãn trạng thái */}
          {paid ? (
            <span className="inline-block bg-amber-50 text-amber-600 border border-amber-100 px-4 py-1 rounded-full text-[13px] font-semibold mb-8">
              Chờ xác nhận
            </span>
          ) : (
            <span className="inline-block bg-orange-50 text-orange-500 border border-orange-100 px-4 py-1 rounded-full text-[13px] font-semibold mb-8">
              Đang giữ chỗ
            </span>
          )}

          <div className="space-y-4 text-sm mb-8">
            {rows.map((row) => (
              <div key={row.label} className="flex justify-between items-center gap-4">
                <span className="text-gray-500 shrink-0">{row.label}</span>
                <span className="font-bold text-gray-800 text-right">{row.value}</span>
              </div>
            ))}
            <div className="flex justify-between items-center pt-2">
              <span className="text-gray-500">{totalLabel}</span>
              <span className="font-bold text-[#00C475] text-base">{totalText}</span>
            </div>
          </div>

          {/* c. Ghi chú */}
          {paid ? (
            <div className="bg-emerald-50 border border-emerald-100 rounded-lg p-3.5 mb-8 flex items-start gap-3 text-left">
              <CheckCircle2 size={18} className="text-emerald-500 shrink-0 mt-0.5" />
              <p className="text-[13px] text-emerald-700/90 leading-relaxed m-0">
                Đã ghi nhận thanh toán. Nhân viên sẽ xác nhận trong 30 phút.
              </p>
            </div>
          ) : (
            <div className="bg-orange-50 border border-orange-100 rounded-lg p-3.5 mb-8 flex items-start gap-3 text-left">
              <Clock size={18} className="text-orange-500 shrink-0 mt-0.5" />
              <p className="text-[13px] text-orange-600/90 leading-relaxed m-0">
                Đơn đặt sân đang được giữ chỗ trong 10p. Vui lòng hoàn tất thanh toán trước thời điểm hết hạn.
                Booking sẽ tự động hủy nếu không được thanh toán.
              </p>
            </div>
          )}

          {/* d. Các nút */}
          <div className="flex flex-col gap-3">
            {!paid && payment && (
              <button
                type="button"
                onClick={() => setIsPaymentOpen(true)}
                className="w-full py-3 bg-[#00C475] text-white rounded-lg text-sm font-semibold hover:bg-[#00B068] transition-colors flex items-center justify-center gap-2"
              >
                <CreditCard size={18} /> Thanh toán
              </button>
            )}
            <button
              type="button"
              onClick={() => navigate(detailPath)}
              className="w-full py-3 bg-[#00C475] text-white rounded-lg text-sm font-semibold hover:bg-[#00B068] transition-colors"
            >
              Xem chi tiết booking
            </button>
            <button
              type="button"
              onClick={() => navigate("/customer/courts")}
              className="w-full py-3 border border-gray-200 text-gray-600 rounded-lg text-sm font-semibold hover:bg-gray-50 transition-colors"
            >
              Về danh sách sân
            </button>
          </div>
        </div>
      </div>

      {/* Popup QR dùng chung với trang "Booking của tôi" */}
      {isPaymentOpen && (
        <PaymentQrModal
          booking={payment}
          onClose={() => setIsPaymentOpen(false)}
          onConfirm={async (data) => {
            await onConfirmPayment(data);
            setPaid(true);
          }}
        />
      )}
    </>
  );
}
