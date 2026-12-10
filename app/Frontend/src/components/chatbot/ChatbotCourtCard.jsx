import { Link } from "react-router-dom";
import { Crown, FileText, CalendarDays, Clock, ArrowRight } from "lucide-react";
import { useState } from "react";
import { ImageOff } from "lucide-react";
import { getCourtTypeLabel } from "../../utils/CourtUtils";

// Định dạng tiền tệ VND.
function formatVnd(value) {
  if (value === null || value === undefined || value === "") {
    return null;
  }

  const amount = Number(value);

  if (!Number.isFinite(amount)) {
    return null;
  }

  return `${new Intl.NumberFormat("vi-VN").format(amount)}đ`;
}

// Định dạng ngày yyyy-MM-dd thành dd/MM/yyyy.
function formatDate(value) {
  if (!value) return null;

  const parts = value.split("-");

  if (parts.length !== 3) return value;

  return `${parts[2]}/${parts[1]}/${parts[0]}`;
}

// Định dạng giờ HH:mm:ss thành HH:mm.
function formatTime(value) {
  if (!value) return null;

  return value.slice(0, 5);
}

export default function ChatbotCourtCard({ court, onSelect, disabled }) {
  const [imageError, setImageError] = useState(false);
  const isActive = court.status === "ACTIVE";

  const isAvailable = court.available === true;


  const normalPrice = formatVnd(court.priceNormalHour);
  const peakPrice = formatVnd(court.pricePeakHour);
  const totalPrice = formatVnd(court.totalPrice);

  const courtTypeLabel = getCourtTypeLabel(court.courtType);

  const dateLabel = formatDate(court.date);

  const timeLabel =
    court.startTime && court.endTime
      ? `${formatTime(court.startTime)} - ${formatTime(court.endTime)}`
      : null;

  return (
    <article className="w-full overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm transition hover:shadow-md">
      {/* COURT IMAGE */}
      <div className="relative h-36 overflow-hidden bg-slate-100">
        {court.imageUrl && !imageError ? (
          <img
            src={court.imageUrl}
            alt={court.name || "Sân cầu lông"}
            onError={() => setImageError(true)}
            className="h-full w-full object-cover"
          />
        ) : (
          <div className="flex h-full w-full flex-col items-center justify-center gap-2 bg-emerald-50 text-emerald-600">
            <ImageOff size={30} />
            <span className="text-xs">Chưa có hình ảnh sân</span>
          </div>
        )}

        <span className="absolute right-2 top-2 rounded-full bg-emerald-100 px-2.5 py-1 text-[10px] font-semibold text-emerald-700">
          {court.available === true
            ? "Còn trống"
            : court.available === false
              ? "Không còn trống"
              : "Đang hoạt động"}
        </span>
      </div>

      {/* COURT INFORMATION */}
      <div className="space-y-3 p-3">
        {/* NAME + TYPE */}
        <div>
          <h3 className="text-sm font-bold text-slate-800">
            {court.name || "Sân cầu lông"}
          </h3>

          <div className="mt-1 flex items-center gap-1.5 text-xs text-slate-500">
            {court.courtType === "VIP_INDOOR" ? (
              <Crown size={13} className="text-amber-500" />
            ) : (
              <FileText size={13} />
            )}

            {courtTypeLabel}
          </div>
        </div>

        {/* DESCRIPTION */}
        {court.description && (
          <p className="line-clamp-2 text-xs leading-relaxed text-slate-500">
            {court.description}
          </p>
        )}

        {/* DATE AND TIME */}
        {(dateLabel || timeLabel) && (
          <div className="space-y-1.5 rounded-lg bg-emerald-50 p-2.5 text-xs text-emerald-800">
            {dateLabel && (
              <div className="flex items-center gap-2">
                <CalendarDays size={14} />
                <span>Ngày: {dateLabel}</span>
              </div>
            )}

            {timeLabel && (
              <div className="flex items-center gap-2">
                <Clock size={14} />
                <span>Khung giờ: {timeLabel}</span>
              </div>
            )}
          </div>
        )}

        {/* PRICE */}
        <div className="border-t border-slate-100 pt-3">
          {totalPrice !== null ? (
            <>
              <p className="text-[11px] text-slate-500">
                Tổng giá khung giờ đã chọn
              </p>

              <p className="mt-1 text-lg font-bold text-[#00C475]">
                {totalPrice}
              </p>
            </>
          ) : (
            <>
              <p className="text-[11px] text-slate-500">Giá thuê theo giờ</p>

              <p className="mt-1 text-lg font-bold text-[#00C475]">
                {normalPrice || "Chưa cập nhật"}
                {normalPrice && (
                  <span className="text-xs font-normal text-slate-500">
                    /giờ
                  </span>
                )}
              </p>
            </>
          )}

          {peakPrice && (
            <p className="mt-1 text-[11px] text-slate-400">
              Giờ cao điểm: {peakPrice}/giờ
            </p>
          )}
        </div>

        {onSelect && isActive && (
          <button type="button" disabled={disabled} onClick={() => onSelect(court)}
            className="w-full rounded-lg border border-emerald-500 px-3 py-2 text-xs font-semibold text-emerald-700 disabled:opacity-50">
            {isAvailable && court.date ? "Tiếp tục đặt sân" : "Chọn sân này"}
          </button>
        )}
        {/* DETAIL BUTTON */}
        <Link
          to={`/customer/courts/${court.id}`}
          className={`flex w-full items-center justify-center gap-2 rounded-lg px-3 py-2.5 text-xs font-semibold transition ${
            isActive
              ? "bg-[#00C475] text-white hover:bg-[#00AD68]"
              : "pointer-events-none bg-slate-200 text-slate-400"
          }`}
        >
          Xem chi tiết sân
          <ArrowRight size={14} />
        </Link>
      </div>
    </article>
  );
}
