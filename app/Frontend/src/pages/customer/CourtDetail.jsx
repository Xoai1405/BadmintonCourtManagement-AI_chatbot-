import { draftNavigationState, resolveChatbotDraft, saveChatbotDraft, selectDraftSlots, vietnamDate } from "../../utils/chatbotBookingDraft";
import { useEffect, useRef, useState } from "react";
import { Link, useLocation, useParams, useNavigate } from "react-router-dom";
import {
  ArrowLeft,
  Crown,
  FileText,
  Calendar,
  Info,
  X,
} from "lucide-react";
import { courtApi } from "../../api/CourtApi";
import { useAuth } from "../../hooks/useAuth";
import { getCourtTypeLabel } from "../../utils/CourtUtils";
//Helper trả chuỗi ngày-tháng-năm
function toDateInputValue(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");

  return `${year}-${month}-${day}`;
}
//Helper kiểm tra thời khung giờ quá khứ
function isPastSlot(selectedDate, startTime, now) {
  if (!selectedDate || !now) {
    return false;
  }

  const [year, month, day] = selectedDate.split("-").map(Number);
  const [hour, minute] = startTime.split(":").map(Number);

  const slotStart = new Date(`${year}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}T${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}:00+07:00`);

  return slotStart <= now;
}

//Helper formattime
function formatTime(time) {
  return time.slice(0, 5);
}

export default function CourtDetail() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { isAuthenticated, user } = useAuth();
  const [chatDraft] = useState(() => { const d = resolveChatbotDraft(user?.id, location.state); return d?.type === "SINGLE" && Number(d.courtId) === Number(id) ? d : null; });
  const draftApplied = useRef(false);
  const [guestNoticeDismissed, setGuestNoticeDismissed] = useState(false);
  // Ngày mở sẵn khi đi từ trang Danh sách sân (?date=YYYY-MM-DD)
  const [selectedDate, setSelectedDate] = useState(() => {
    if (chatDraft?.bookingDate) return chatDraft.bookingDate;
    const dateParam = new URLSearchParams(location.search).get("date") || "";
    const isValid = /^\d{4}-\d{2}-\d{2}$/.test(dateParam);
    return isValid && dateParam >= toDateInputValue(new Date()) ? dateParam : "";
  });
  const [now, setNow] = useState(null);

  //Cập nhật thời gian mỗi 30s
  useEffect(() => {
    const updateClock = () => {
      const currentTime = new Date();

      setNow(currentTime);

      if (!selectedDate) {
        setSelectedDate(vietnamDate(currentTime));
      }
    };

    updateClock();

    const intervalId = window.setInterval(updateClock, 30_000);

    return () => window.clearInterval(intervalId);
  }, [selectedDate]);

  const [timeSlots, setTimeSlots] = useState([]);
  const [slotLoading, setSlotLoading] = useState(false);
  const [slotError, setSlotError] = useState("");
  const [selectedSlots, setSelectedSlots] = useState([]);

  const [selectionError, setSelectionError] = useState("");

  //Fetch slot mỗi khi đổi sân hoặc ngày
  useEffect(() => {
    if (!id || !selectedDate) {
      return;
    }

    let cancelled = false;
    const fetchAvailability = async () => {
      await Promise.resolve();
      if (cancelled) return;
      setSelectedSlots([]);
      try {
        setSlotLoading(true);
        setSlotError("");

        const data = await courtApi.getAvailability(id, selectedDate);

        if (cancelled) return;
        setTimeSlots(data.slots);
        if (!draftApplied.current && chatDraft) {
          draftApplied.current = true;
          if (chatDraft.bookingDate === selectedDate && Number(chatDraft.courtId) === Number(id)) {
            const ids = selectDraftSlots(data.slots, chatDraft);
            setSelectedSlots(ids || []);
            setSelectionError(ids ? "" : `Khung giờ mong muốn ${chatDraft.startTime}–${chatDraft.endTime} ngày ${chatDraft.bookingDate} không còn khả dụng. Vui lòng chọn lại.`);
          }
        }
      } catch (err) {
        if (cancelled) return;
        setSlotError(err.message || "Không thể tải các khung giờ");
      } finally {
        if (!cancelled) setSlotLoading(false);
      }
    };

    fetchAvailability();
    return () => { cancelled = true; };
  }, [id, selectedDate, chatDraft]);
  const [court, setCourt] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const toggleSlot = (slot) => {
    if (slot.status !== "AVAILABLE") return;
    if (selectedSlots.includes(slot.id)) {
      setSelectedSlots(selectedSlots.filter((sId) => sId !== slot.id));
    } else {
      setSelectedSlots([...selectedSlots, slot.id]);
    }
  };
  const handleCreateBooking = () => {
    if (slotLoading || !selectedSlots.length) return;
    if (!isContinuousSelection) {
      setSelectionError("Vui lòng chọn các khung giờ liên tiếp.");
      return;
    }

    setSelectionError("");

    const firstSlot = selectedSlotDetails[0];
    const lastSlot = selectedSlotDetails[selectedSlotDetails.length - 1];

    // Chuyển hướng sang trang Confirm và truyền toàn bộ dữ liệu qua State
    const nextDraft = {
      type: "SINGLE",
      courtId: Number(id),
      bookingDate: selectedDate,
      startTime: formatTime(firstSlot.startTime),
      endTime: formatTime(lastSlot.endTime),
    };
    saveChatbotDraft(user?.id, nextDraft);
    navigate(`/customer/courts/${id}/confirm`, {
      state: draftNavigationState(user?.id, nextDraft),
    });
  };
  useEffect(() => {
    const fetchCourt = async () => {
      try {
        const data = await courtApi.getCourt(id);
        setCourt(data);
      } catch (err) {
        setError(err.message || "Không lấy được thông tin sân");
      } finally {
        setLoading(false);
      }
    };

    fetchCourt();
  }, [id]);
  if (loading) {
    return <div className="p-6">Đang tải thông tin sân...</div>;
  }

  if (error) {
    return <div className="p-6 text-red-500">{error}</div>;
  }

  if (!court) {
    return <div className="p-6">Không tìm thấy sân.</div>;
  }

  const totalAmount = timeSlots
    .filter((slot) => {
      const slotId = `${slot.startTime}-${slot.endTime}`;

      return selectedSlots.includes(slotId);
    })
    .reduce((total, slot) => {
      return total + Number(slot.price) / 2;
    }, 0);

  const selectedSlotDetails = timeSlots
    .filter((slot) => {
      const slotId = `${slot.startTime}-${slot.endTime}`;

      return selectedSlots.includes(slotId);
    })
    .sort((a, b) => a.startTime.localeCompare(b.startTime));

  const isContinuousSelection =
    selectedSlotDetails.length > 0 &&
    selectedSlotDetails.every((slot, index) => {
      if (index === 0) {
        return true;
      }

      return selectedSlotDetails[index - 1].endTime === slot.startTime;
    });

  const hasNonContinuousSelection =
    selectedSlots.length > 1 && !isContinuousSelection;

  ///////////Khối return chính

  return (
    <div className="min-h-screen bg-white pb-20">
      {/* 1. THANH MENU DÙNG CHUNG (Tự động lấy Logo và UI từ file Navbar.jsx) */}

      {/* 2. NỘI DUNG TRANG CHI TIẾT SÂN */}
      <div className="max-w-6xl mx-auto px-4 mt-6">
        <Link
          to="/customer/courts"
          className="inline-flex items-center gap-2 text-[#00C475] font-medium hover:underline mb-6 text-sm"
        >
          <ArrowLeft size={16} /> Quay lại danh sách sân
        </Link>

        <div className="flex flex-col lg:flex-row gap-8">
          {/* CỘT TRÁI */}
          <div className="w-full lg:w-1/3">
            <div className="sticky top-24">
              <div className="bg-white rounded-xl shadow-[0_2px_10px_-3px_rgba(6,81,237,0.1)] overflow-hidden">
                <img
                  src={court.imageUrl || "/images/default-court.webp"}
                  alt={court.name}
                  className="w-full h-56 object-cover"
                />
                <div className="p-5">
                  <div className="flex justify-between items-center mb-2">
                    <h2 className="text-2xl font-bold text-gray-800">
                      {court.name}
                    </h2>
                    <span className="px-3 py-1 text-xs font-semibold rounded-full bg-emerald-50 text-[#00C475]">
                      Hoạt động
                    </span>
                  </div>
                  <p className="text-sm text-gray-500 mb-4">
                    {getCourtTypeLabel(court.courtType)}
                  </p>

                  <div className="flex items-start gap-2 text-sm text-gray-600 mb-6 bg-gray-50 p-3 rounded-lg">
                    {court.courtType.toString() === "VIP_INDOOR" ? (
                      <Crown size={20} className="text-yellow-500 shrink-0" />
                    ) : (
                      <FileText size={20} className="text-gray-400 shrink-0" />
                    )}
                    <p>{court.description}</p>
                  </div>

                  <div>
                    <p className="font-bold text-lg text-[#00C475]">
                      {court.priceNormalHour.toLocaleString()}đ
                      <span className="text-sm text-gray-500 font-normal">
                        /giờ
                      </span>
                    </p>
                    <p className="text-xs text-gray-400">
                      (Giờ cao điểm: {court.pricePeakHour.toLocaleString()}đ/giờ)
                    </p>
                  </div>
                </div>
              </div>

              {!isAuthenticated && !guestNoticeDismissed && (
                <div className="mt-4 flex items-start gap-2.5 rounded-xl border border-emerald-200/80 bg-emerald-50/75 p-3.5 text-xs text-slate-700">
                  <Info size={16} className="mt-0.5 shrink-0 text-[#00C475]" />
                  <p className="flex-1 leading-relaxed">
                    Bạn đang xem ở chế độ khách.{" "}
                    <Link
                      to="/login"
                      state={{ returnTo: location.pathname }}
                      className="font-semibold text-[#00C475] underline underline-offset-2 hover:text-[#00B068]"
                    >
                      Đăng nhập
                    </Link>{" "}
                    để đặt sân và lưu lịch sử booking.
                  </p>
                  <button
                    type="button"
                    onClick={() => setGuestNoticeDismissed(true)}
                    aria-label="Đóng thông báo chế độ khách"
                    className="rounded p-0.5 text-slate-400 hover:bg-emerald-100/70 hover:text-slate-600"
                  >
                    <X size={14} />
                  </button>
                </div>
              )}
            </div>
          </div>

          {/* CỘT PHẢI */}
          <div className="w-full lg:w-2/3 bg-gray-50 p-6 rounded-xl">
            <div className="mb-6 inline-block">
              <div className="relative flex items-center bg-white border border-gray-200 rounded-md h-10 w-48">
                <Calendar className="absolute left-3 text-gray-500" size={18} />
                <input
                  type="date"
                  value={selectedDate}
                  min={now ? toDateInputValue(now) : undefined}
                  onChange={(event) => {
                    setSelectedDate(event.target.value);
                    setSelectedSlots([]);
                  }}
                  className="pl-10 pr-3 py-2 w-full h-full outline-none text-sm text-gray-700 bg-transparent rounded-md"
                />
              </div>
            </div>

            <p className="text-sm text-gray-500 mb-4">
              Chọn các khung giờ liên tiếp (30 phút/khung)
            </p>

            <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 gap-3 mb-8">
              {slotLoading && (
                <p className="mb-4 text-sm text-gray-500">
                  Đang tải khung giờ...
                </p>
              )}

              {slotError && (
                <p className="mb-4 text-sm text-red-500">{slotError}</p>
              )}
              {timeSlots.map((slot) => {
                const slotId = `${slot.startTime}-${slot.endTime}`;

                const isSelected = selectedSlots.includes(slotId);

                // Frontend khóa ngay theo đồng hồ.
                // Backend status vẫn là nguồn dữ liệu chính.
                const isPast =
                  slot.status === "PAST" ||
                  isPastSlot(selectedDate, slot.startTime, now);

                const isUnavailable = isPast || slot.status === "BOOKED";
                let btnClass =
                  "py-2 rounded border text-xs font-medium transition-colors duration-200 ";

                if (isUnavailable) {
                  btnClass +=
                    "bg-gray-200 text-gray-400 border-gray-200 cursor-not-allowed";
                } else if (isSelected) {
                  btnClass +=
                    "bg-[#00C475] text-white border-[#00C475] shadow-sm";
                } else {
                  btnClass +=
                    "bg-white text-gray-600 border-gray-200 hover:border-[#00C475] hover:text-[#00C475]";
                }

                return (
                  <button
                    key={slotId}
                    onClick={() => {
                      if (!isUnavailable) {
                        toggleSlot({ ...slot, id: slotId });
                      }
                    }}
                    className={btnClass}
                    disabled={isUnavailable}
                  >
                    {formatTime(slot.startTime)} - {formatTime(slot.endTime)}
                    {slot.isPeak && (
                      <span className="mt-1 block text-[10px] font-semibold text-orange-500">
                        Cao điểm
                      </span>
                    )}
                  </button>
                );
              })}
            </div>

            <div className="flex gap-6 text-sm text-gray-500 mb-8 border-b border-gray-200 pb-8">
              <div className="flex items-center gap-2">
                <div className="w-4 h-4 bg-gray-200 rounded border border-gray-200"></div>{" "}
                Đã đặt
              </div>
              <div className="flex items-center gap-2">
                <div className="w-4 h-4 bg-white border border-gray-200 rounded"></div>{" "}
                Còn trống
              </div>
              <div className="flex items-center gap-2">
                <div className="w-4 h-4 bg-[#00C475] rounded"></div> Đang chọn
              </div>
            </div>

            <div className="flex justify-between items-center bg-emerald-50/50 p-5 rounded-xl border border-emerald-100/50">
              <div>
                <p className="text-sm text-gray-600 mb-1">
                  Đã chọn:{" "}
                  <span className="font-bold text-gray-800">
                    {selectedSlots.length} khung
                  </span>
                </p>
                <p className="text-sm text-gray-600">
                  Tổng tiền:{" "}
                  <span className="text-xl font-bold text-[#00C475]">
                    {totalAmount.toLocaleString()}đ
                  </span>
                </p>
              </div>
              {selectionError && (
                <p className="mb-3 text-sm text-red-500">{selectionError}</p>
              )}
              <button
                type="button"
                onClick={handleCreateBooking}
                disabled={selectedSlots.length === 0 || !isContinuousSelection}
                className={`px-8 py-3 rounded-lg font-bold transition-all flex items-center gap-2 ${
                  selectedSlots.length > 0 && isContinuousSelection
                    ? "bg-[#00C475] text-white shadow-md hover:bg-[#00B068]"
                    : "bg-gray-200 text-gray-400 cursor-not-allowed"
                }`}
              >
                Xác nhận khung giờ
                <span className="text-lg">→</span>
              </button>
            </div>

            {hasNonContinuousSelection && (
              <p className="mt-2 text-sm font-medium text-red-500">
                Vui lòng chọn các khung giờ liên tiếp để tiếp tục.
              </p>
            )}
          </div>
        </div>
      </div>

    </div>
  );
}
