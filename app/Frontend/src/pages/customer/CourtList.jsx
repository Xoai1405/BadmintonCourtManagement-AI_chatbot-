import CourtCard from '../../components/CourtCard';
import { courtApi } from '../../api/CourtApi';
import { Calendar, Clock, Search, X } from 'lucide-react';
import { useState, useEffect, useMemo } from 'react';
import ChatbotButton from "../../components/ChatbotButton";
import { getCourtTypeLabel } from '../../utils/CourtUtils';

const COURT_TYPES = ['STANDARD_OUTDOOR', 'STANDARD_INDOOR', 'VIP_INDOOR'];

// Mốc 30 phút để chọn khung giờ (giờ hoạt động thật do API lịch trống quyết định)
const TIME_OPTIONS = Array.from({ length: (23 - 5) * 2 + 1 }, (_, i) => {
  const minutes = 5 * 60 + i * 30;
  return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;
});

const toMinutes = (time) => {
  const [h, m] = String(time).slice(0, 5).split(':').map(Number);
  return h * 60 + m;
};

const todayString = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

const formatDate = (value) => value.split('-').reverse().join('/');

// Sân còn trống: không chọn khung giờ -> còn ít nhất 1 ô trống trong ngày;
// có khung giờ -> mọi ô 30 phút trong [từ, đến) đều trống.
const isCourtAvailable = (slots, startTime, endTime) => {
  if (!startTime) return slots.some((slot) => slot.status === 'AVAILABLE');
  const from = toMinutes(startTime);
  const to = toMinutes(endTime);
  const needed = slots.filter((slot) => toMinutes(slot.startTime) >= from && toMinutes(slot.startTime) < to);
  return needed.length === (to - from) / 30 && needed.every((slot) => slot.status === 'AVAILABLE');
};

export default function CourtList() {
  const [courts, setCourts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Bộ lọc
  const [date, setDate] = useState(todayString());
  const [courtType, setCourtType] = useState('ALL');
  const [startTime, setStartTime] = useState('');
  const [endTime, setEndTime] = useState('');
  const [filterError, setFilterError] = useState('');

  // Kết quả tìm sân trống: null = chưa tìm
  const [searching, setSearching] = useState(false);
  const [searchResult, setSearchResult] = useState(null); // { availableIds:Set, date, startTime, endTime }

  useEffect(() => {
    const fetchCourts = async () => {
      try {
        const data = await courtApi.getAllCourt();
        setCourts(data);
      } catch (err) {
        setError(err.message || 'Không lấy được danh sách sân');
      } finally {
        setLoading(false);
      }
    };

    fetchCourts();
  }, []);

  // Loại sân lọc ngay khi chọn; ngày + khung giờ áp dụng khi bấm "Tìm sân trống"
  const visibleCourts = useMemo(() => courts.filter((court) => {
    if (courtType !== 'ALL' && court.courtType !== courtType) return false;
    if (searchResult && !searchResult.availableIds.has(court.id)) return false;
    return true;
  }), [courts, courtType, searchResult]);

  const handleStartChange = (value) => {
    setStartTime(value);
    if (value && (!endTime || toMinutes(endTime) <= toMinutes(value))) {
      setEndTime(TIME_OPTIONS.find((t) => toMinutes(t) >= toMinutes(value) + 60) || '');
    }
    if (!value) setEndTime('');
  };

  const handleSearch = async () => {
    if (!date) return setFilterError('Vui lòng chọn ngày.');
    if (date < todayString()) return setFilterError('Không thể tìm sân cho ngày đã qua.');
    if (startTime && (!endTime || toMinutes(endTime) <= toMinutes(startTime))) {
      return setFilterError('Giờ kết thúc phải sau giờ bắt đầu.');
    }
    setFilterError('');
    setSearching(true);
    try {
      const activeCourts = courts.filter((court) => court.status === 'ACTIVE');
      const results = await Promise.all(activeCourts.map(async (court) => {
        try {
          const data = await courtApi.getAvailability(court.id, date);
          return isCourtAvailable(data?.slots ?? [], startTime, endTime) ? court.id : null;
        } catch {
          return null;
        }
      }));
      setSearchResult({ availableIds: new Set(results.filter(Boolean)), date, startTime, endTime });
    } finally {
      setSearching(false);
    }
  };

  const clearFilters = () => {
    setDate(todayString());
    setCourtType('ALL');
    setStartTime('');
    setEndTime('');
    setFilterError('');
    setSearchResult(null);
  };

  if (loading) {
    return <div className="p-6">Đang tải danh sách sân...</div>;
  }

  if (error) {
    return <div className="p-6 text-red-500">{error}</div>;
  }

  const hasActiveFilter = courtType !== 'ALL' || searchResult || startTime;
  const selectClass = 'w-full h-full pl-4 pr-10 outline-none text-sm text-gray-600 bg-transparent appearance-none cursor-pointer';
  const chevron = (
    <div className="absolute right-3 top-1/2 -translate-y-1/2 pointer-events-none text-gray-500">
      <svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="m6 9 6 6 6-6"/></svg>
    </div>
  );

  return (
    <div className="min-h-screen bg-gray-50 pb-20">

      <div className="max-w-6xl mx-auto px-4 mt-8">
        <h1 className="text-3xl font-bold mb-2 text-gray-800">Danh sách sân</h1>
        <p className="text-gray-500 mb-6 text-sm">Chọn ngày và khung giờ để xem sân còn trống</p>

        {/* Bộ lọc tìm kiếm */}
        <div className="flex flex-wrap gap-4 mb-3 items-center">

          {/* Ngày */}
          <div className="relative flex items-center bg-white border border-gray-200 rounded-md shadow-sm h-10 w-48">
            <Calendar className="absolute left-3 text-gray-500 pointer-events-none" size={18} />
            <input
              type="date"
              aria-label="Ngày chơi"
              value={date}
              min={todayString()}
              onChange={(e) => { setDate(e.target.value); setSearchResult(null); }}
              className="pl-10 pr-3 py-2 w-full h-full outline-none text-sm text-gray-600 bg-transparent rounded-md"
            />
          </div>

          {/* Khung giờ */}
          <div className="flex items-center gap-2">
            <div className="relative bg-white border border-gray-200 rounded-md shadow-sm h-10 w-36">
              <Clock className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-500 pointer-events-none" size={16} />
              <select aria-label="Từ giờ" value={startTime} onChange={(e) => { handleStartChange(e.target.value); setSearchResult(null); }} className={`${selectClass} pl-9`}>
                <option value="">Từ giờ</option>
                {TIME_OPTIONS.slice(0, -1).map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
              {chevron}
            </div>
            <span className="text-gray-400 text-sm">–</span>
            <div className="relative bg-white border border-gray-200 rounded-md shadow-sm h-10 w-32">
              <select aria-label="Đến giờ" value={endTime} disabled={!startTime} onChange={(e) => { setEndTime(e.target.value); setSearchResult(null); }} className={`${selectClass} disabled:cursor-not-allowed disabled:text-gray-300`}>
                <option value="">Đến giờ</option>
                {TIME_OPTIONS.filter((t) => startTime && toMinutes(t) > toMinutes(startTime)).map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
              {chevron}
            </div>
          </div>

          {/* Loại sân */}
          <div className="bg-white border border-gray-200 rounded-md shadow-sm h-10 w-56 relative">
            <select aria-label="Loại sân" value={courtType} onChange={(e) => setCourtType(e.target.value)} className={selectClass}>
              <option value="ALL">Tất cả loại sân</option>
              {COURT_TYPES.map((type) => <option key={type} value={type}>{getCourtTypeLabel(type)}</option>)}
            </select>
            {chevron}
          </div>

          {/* Nút tìm kiếm */}
          <button
            type="button"
            onClick={handleSearch}
            disabled={searching}
            className="h-10 px-6 bg-[#00C475] text-white text-sm font-medium rounded-md shadow-sm hover:bg-[#00B068] transition-colors flex items-center justify-center gap-2 disabled:opacity-60"
          >
            <Search size={16} /> {searching ? 'Đang tìm...' : 'Tìm sân trống'}
          </button>

          {hasActiveFilter && (
            <button type="button" onClick={clearFilters} className="h-10 px-3 text-sm text-gray-500 hover:text-gray-800 flex items-center gap-1">
              <X size={15} /> Xóa lọc
            </button>
          )}
        </div>

        {/* Thông báo lỗi / kết quả lọc */}
        <div className="min-h-[24px] mb-5 text-sm">
          {filterError ? (
            <p className="text-red-500 m-0">{filterError}</p>
          ) : searchResult ? (
            <p className="text-gray-600 m-0">
              Có <strong className="text-[#00C475]">{visibleCourts.length} sân</strong> còn trống ngày <strong>{formatDate(searchResult.date)}</strong>
              {searchResult.startTime ? <>, khung{' '}<strong>{searchResult.startTime} – {searchResult.endTime}</strong></> : null}.
            </p>
          ) : null}
        </div>

        {/* Danh sách thẻ sân */}
        {visibleCourts.length === 0 ? (
          <div className="bg-white border border-dashed border-gray-200 rounded-xl py-14 text-center text-gray-500 text-sm">
            {searchResult ? 'Không có sân nào còn trống với bộ lọc đã chọn. Hãy thử ngày hoặc khung giờ khác.' : 'Không có sân phù hợp.'}
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {visibleCourts.map(court => (
              // Mang theo ngày đã chọn sang trang chi tiết sân
              <CourtCard key={court.id} court={court} detailQuery={`?date=${date}`} />
            ))}
          </div>
        )}

        <ChatbotButton/>
      </div>

    </div>
  );
}
