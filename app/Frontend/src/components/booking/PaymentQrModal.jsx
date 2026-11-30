import { useState } from 'react';

// Popup thanh toán chuyển khoản bằng mã QR, dùng chung cho trang "Booking của tôi" (danh sách)
// và trang chi tiết booking. Mã QR hiện là ảnh minh họa (/qr-placeholder.svg).
// booking: { code, total (chuỗi đã định dạng tiền), label }
// onConfirm(booking): Promise, gọi API báo đã thanh toán; lỗi throw ra để popup hiển thị.
const PaymentQrModal = ({ booking, onClose, onConfirm }) => {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  if (!booking) return null;
  const submit = async () => {
    try {
      setSubmitting(true); setError('');
      await onConfirm(booking);
      onClose();
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Không thể ghi nhận thanh toán.');
    } finally { setSubmitting(false); }
  };
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/45 p-4" role="dialog" aria-modal="true" aria-labelledby="payment-modal-title">
      <div className="w-full max-w-sm rounded-2xl bg-white p-6 shadow-2xl">
        <h2 id="payment-modal-title" className="text-xl font-bold text-gray-800">Thanh toán chuyển khoản</h2>
        <p className="mt-2 text-sm text-gray-500">Quét mã QR để thanh toán {booking.label || 'booking'} <strong>{booking.code}</strong>.</p>
        <img src="/qr-placeholder.svg" alt="Mã QR thanh toán minh họa" className="mx-auto my-5 h-48 w-48 rounded-lg border border-gray-200 p-2" />
        <p className="mb-4 text-center text-lg font-bold text-emerald-600">{booking.total}</p>
        <p className="mb-4 rounded-lg bg-amber-50 p-3 text-xs leading-5 text-amber-700">Sau khi bạn xác nhận đã thanh toán, nhân viên có 30 phút để kiểm tra. Quá thời hạn, booking sẽ tự động bị hủy.</p>
        {error && <p className="mb-3 text-sm text-red-600" role="alert">{error}</p>}
        <div className="flex justify-end gap-3">
          <button type="button" onClick={onClose} disabled={submitting} className="rounded-lg border border-gray-200 px-4 py-2 text-sm font-semibold text-gray-600">Đóng</button>
          <button type="button" onClick={submit} disabled={submitting} className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-600 disabled:opacity-60">{submitting ? 'Đang xử lý...' : 'Tôi đã thanh toán'}</button>
        </div>
      </div>
    </div>
  );
};

export default PaymentQrModal;
