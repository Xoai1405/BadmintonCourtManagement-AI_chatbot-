import { useEffect, useId, useRef, useState } from "react";
import { Check, ChevronDown, ClipboardList, Search } from "lucide-react";
import BookingMultiSelect from "../../components/booking/BookingMultiSelect.jsx";
import DateRangePicker from "../../components/booking/DateRangePicker.jsx";
import { createInitialStaffBookingLookupState, useStaffBookingLookupState } from "../../context/StaffBookingLookupContext.jsx";
import { Link } from "react-router-dom";
import { bookingApi, bookingWorkflowLabel, bookingWorkflowState, formatBookingDate, formatBookingDays, formatBookingMoney, settlementLabel, settlementStatus, staffBookingStatuses, staffBookingTypes, staffRecurringStatuses } from "../../api/bookingApi.js";

const allStatusOptions = [
  ...staffBookingStatuses.filter((item) => item.value !== "ALL" && item.value !== "PENDING").map((item) => ({ ...item, value: `SINGLE:${item.value}`, type: "SINGLE", group: "Đặt sân lẻ" })),
  ...staffRecurringStatuses.map((item) => ({ ...item, value: `RECURRING:${item.value}`, type: "RECURRING", group: "Lịch cố định" })),
];
const paymentOptions = [{ value: "UNSETTLED", label: "Chưa kết toán" }, { value: "SETTLED", label: "Đã kết toán" }];

const normalizeSuggestion = (value, field) => field === "phone"
  ? value.replace(/[\s().+-]/g, "")
  : value.trim().toLocaleLowerCase("vi-VN").normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d");

function CustomerSearchInput({ field, label, placeholder = label, value, customers, onChange, onFocus }) {
  const listId = useId();
  const [isOpen, setIsOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(-1);
  const customerField = field === "name" ? "fullName" : field;
  const term = normalizeSuggestion(value, field);
  const seen = new Set();
  const suggestions = term ? customers.filter((customer) => {
    const candidate = normalizeSuggestion(customer[customerField] ?? "", field);
    if (!candidate.includes(term) || seen.has(candidate)) return false;
    seen.add(candidate);
    return true;
  }).slice(0, 6) : [];
  const expanded = isOpen && suggestions.length > 0;
  const choose = (customer) => {
    onChange(customer[customerField]);
    setIsOpen(false);
    setActiveIndex(-1);
  };

  return (
    <div className="staff-customer-autocomplete">
      <input role="combobox" aria-label={label} aria-autocomplete="list" aria-expanded={expanded}
        aria-controls={expanded ? listId : undefined}
        aria-activedescendant={expanded && activeIndex >= 0 ? `${listId}-${activeIndex}` : undefined}
        autoComplete="off" type={field === "phone" ? "tel" : "text"}
        inputMode={field === "email" ? "email" : undefined} placeholder={placeholder} value={value}
        onChange={(event) => { onChange(event.target.value); setActiveIndex(-1); setIsOpen(true); }}
        onFocus={() => { setIsOpen(true); setActiveIndex(-1); onFocus(); }}
        onClick={() => setIsOpen(true)} onBlur={() => { setIsOpen(false); setActiveIndex(-1); }}
        onKeyDown={(event) => {
          if (event.nativeEvent.isComposing) return;
          if ((event.key === "ArrowDown" || event.key === "ArrowUp") && suggestions.length) {
            event.preventDefault();
            setIsOpen(true);
            setActiveIndex((previous) => !expanded || previous < 0
              ? (event.key === "ArrowDown" ? 0 : suggestions.length - 1)
              : (previous + (event.key === "ArrowDown" ? 1 : -1) + suggestions.length) % suggestions.length);
          } else if (event.key === "Enter") {
            if (expanded && activeIndex >= 0) { event.preventDefault(); choose(suggestions[activeIndex]); }
            else setIsOpen(false);
          } else if (event.key === "Escape" && isOpen) {
            event.preventDefault(); setIsOpen(false); setActiveIndex(-1);
          }
        }} />
      {expanded && <ul id={listId} className="staff-customer-suggestions" role="listbox" aria-label={`Gợi ý ${label.toLocaleLowerCase("vi-VN")}`}>
        {suggestions.map((customer, index) => <li id={`${listId}-${index}`} key={customer.id}
          role="option" aria-selected={activeIndex === index} className={activeIndex === index ? "is-active" : ""}
          onPointerDown={(event) => event.preventDefault()} onMouseEnter={() => setActiveIndex(index)}
          onClick={() => choose(customer)}>
          <Search size={16} aria-hidden="true" />
          <span><strong>{customer[customerField]}</strong><small>{field === "name" ? customer.phone : customer.fullName}</small></span>
        </li>)}
      </ul>}
    </div>
  );
}

function ConfirmationCountdown({ expireAt }) {
  const [remaining, setRemaining] = useState(0);
  useEffect(() => {
    const update = () => setRemaining(Math.max(0, Math.floor((new Date(expireAt).getTime() - Date.now()) / 1000)));
    update(); const timer = setInterval(update, 1000);
    return () => clearInterval(timer);
  }, [expireAt]);
  if (remaining <= 0) return <small className="staff-confirmation-deadline">Đang chờ hệ thống tự hủy…</small>;
  const minutes = String(Math.floor(remaining / 60)).padStart(2, "0");
  const seconds = String(remaining % 60).padStart(2, "0");
  return <small className="staff-confirmation-deadline">Tự hủy nếu không xác nhận sau {minutes}:{seconds}</small>;
}

export default function BookingLookupPage() {
  const { state: lookupState, setState: setLookupState } = useStaffBookingLookupState();
  const { filters, query, statuses, paymentStatuses, bookingType } = lookupState;
  const setLookupField = (field, nextValue) => setLookupState((previous) => ({
    ...previous,
    [field]: typeof nextValue === "function" ? nextValue(previous[field]) : nextValue,
  }));
  const setFilters = (nextValue) => setLookupField("filters", nextValue);
  const setQuery = (nextValue) => setLookupField("query", nextValue);
  const setStatuses = (nextValue) => setLookupField("statuses", nextValue);
  const setPaymentStatuses = (nextValue) => setLookupField("paymentStatuses", nextValue);
  const setBookingType = (nextValue) => setLookupField("bookingType", nextValue);
  const [bookings, setBookings] = useState([]);
  const [courts, setCourts] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState("");
  const [isCourtOpen, setIsCourtOpen] = useState(false);
  const courtFilterRef = useRef(null);
  const courtButtonRef = useRef(null);
  const [isDateOpen, setIsDateOpen] = useState(false);

  useEffect(() => {
    let cancelled = false;
    bookingApi.getStaffBookingOptions({ includeServices: false })
      .then((options) => {
        if (!cancelled) {
          setCourts(options.courts);
        }
      })
      .catch((err) => { if (!cancelled) setError(err.message); });
    return () => { cancelled = true; };
  }, []);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    bookingApi.getStaffBookingLookup({ fromDate: query.fromDate, toDate: query.toDate, statuses })
      .then((items) => {
        if (!cancelled) {
          const customerOptions = new Map();
          items.forEach((booking) => {
            const customer = booking.customer;
            if (customer?.id && !customerOptions.has(customer.id)) customerOptions.set(customer.id, customer);
          });
          setBookings(items);
          setCustomers([...customerOptions.values()]);
          setError("");
        }
      })
      .catch((err) => { if (!cancelled) setError(err.message); })
      .finally(() => { if (!cancelled) setIsLoading(false); });
    return () => { cancelled = true; };
  }, [query.fromDate, query.toDate, statuses]);

  useEffect(() => {
    if (!isCourtOpen) return;
    const closeOutside = (event) => {
      if (!courtFilterRef.current?.contains(event.target)) setIsCourtOpen(false);
    };
    document.addEventListener("pointerdown", closeOutside);
    document.addEventListener("focusin", closeOutside);
    return () => {
      document.removeEventListener("pointerdown", closeOutside);
      document.removeEventListener("focusin", closeOutside);
    };
  }, [isCourtOpen]);

  const updateFilter = (field, value) => setFilters((previous) => ({ ...previous, [field]: value }));
  const search = (event) => {
    event.preventDefault();
    if (filters.fromDate && filters.toDate && filters.fromDate > filters.toDate) {
      setError("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
      return;
    }
    setIsCourtOpen(false);
    setIsDateOpen(false);
    setError(""); setQuery({ ...filters, courtIds: [...filters.courtIds] });
  };
  const reset = () => {
    setLookupState(createInitialStaffBookingLookupState());
    setIsCourtOpen(false);
    setIsDateOpen(false);
    setError("");
  };
  const statusOptions = allStatusOptions.filter((item) => bookingType === "ALL" || item.type === bookingType);
  const matchingBookings = bookings.filter((booking) => {
    const isPinned = bookingWorkflowState(booking) !== "NORMAL";
    if (isPinned) return true;
    if (!bookingApi.filterStaffBookings([booking], query).length) return false;
    const matchesStatus = !statuses.length || statuses.includes(`${booking.type}:${booking.status}`);
    const matchesPayment = !paymentStatuses.length || paymentStatuses.length === paymentOptions.length
      || (booking.type === "SINGLE" && paymentStatuses.includes(settlementStatus(booking)));
    return matchesStatus && matchesPayment;
  });
  const visible = matchingBookings.filter((booking) => bookingType === "ALL" || booking.type === bookingType)
    .sort((first, second) => {
      const priority = (booking) => {
        const workflow = bookingWorkflowState(booking);
        return workflow === "AWAITING_CONFIRMATION" ? 0 : workflow === "AWAITING_PAYMENT" ? 1 : 2;
      };
      const priorityDifference = priority(first) - priority(second);
      if (priorityDifference) return priorityDifference;
      const firstSession = first.lookupSessions?.[0];
      const secondSession = second.lookupSessions?.[0];
      const firstDate = firstSession?.startDate ?? first.startDate;
      const secondDate = secondSession?.startDate ?? second.startDate;
      const dateDifference = firstDate.localeCompare(secondDate);
      if (dateDifference) return dateDifference;
      const firstTime = firstSession?.startTime ?? first.startTime;
      const secondTime = secondSession?.startTime ?? second.startTime;
      return firstTime.localeCompare(secondTime);
    });
  const selectedCourts = courts.filter((court) => filters.courtIds.includes(String(court.id)));
  const courtLabel = !selectedCourts.length ? "Sân: Tất cả" : selectedCourts.length === 1
    ? selectedCourts[0].name : `Sân: ${selectedCourts.length} đã chọn`;
  const toggleCourt = (id) => setFilters((previous) => ({ ...previous,
    courtIds: previous.courtIds.includes(id) ? previous.courtIds.filter((courtId) => courtId !== id)
      : [...previous.courtIds, id],
  }));

  return (
    <section className="staff-lookup-page" aria-labelledby="staff-lookup-title">
      <h1 id="staff-lookup-title" className="staff-lookup-heading">Tra cứu booking</h1>

      <form className="staff-lookup-search" role="search" aria-label="Tìm booking" onSubmit={search}>
        {[{ field: "name", label: "Tên khách hàng" }, { field: "phone", label: "Số điện thoại", placeholder: "SĐT" }, { field: "email", label: "Email" }].map((input) =>
          <CustomerSearchInput key={input.field} {...input} value={filters[input.field]} customers={customers}
            onChange={(value) => updateFilter(input.field, value)}
            onFocus={() => { setIsCourtOpen(false); setIsDateOpen(false); }} />)}
        <div className="staff-court-filter" ref={courtFilterRef} onKeyDown={(event) => {
          if (event.key === "Escape" && isCourtOpen) {
            event.stopPropagation(); setIsCourtOpen(false); courtButtonRef.current.focus();
          }
        }}>
          <button ref={courtButtonRef} className="staff-court-trigger" type="button" aria-label={`Chọn sân. ${courtLabel}`} aria-expanded={isCourtOpen} aria-controls="staff-court-options" disabled={isLoading} title={selectedCourts.length ? selectedCourts.map((court) => court.name).join(", ") : "Tất cả sân"} onClick={() => setIsCourtOpen((previous) => !previous)}>
            <span>{courtLabel}</span><ChevronDown size={17} aria-hidden="true" />
          </button>
          {isCourtOpen && <div id="staff-court-options" className="staff-court-options" role="group" aria-label="Chọn nhiều sân">
            <button type="button" className="staff-court-all" onClick={() => updateFilter("courtIds", [])}>Tất cả sân{!filters.courtIds.length && <Check size={16} aria-hidden="true" />}</button>
            <div className="staff-court-option-list">{courts.map((court) => <label className="staff-court-option" key={court.id}>
              <input type="checkbox" checked={filters.courtIds.includes(String(court.id))} onChange={() => toggleCourt(String(court.id))} /><span>{court.name}</span>
            </label>)}</div>
          </div>}
        </div>
        <DateRangePicker allowSingleDate className="staff-date-filter" startDate={filters.fromDate} endDate={filters.toDate}
          isOpen={isDateOpen} onOpen={() => { setIsCourtOpen(false); setIsDateOpen(true); }}
          onClose={() => setIsDateOpen(false)} onChange={({ startDate, endDate }) => {
            setFilters((previous) => ({ ...previous, fromDate: startDate, toDate: endDate }));
          }} />
        <button className="staff-lookup-search-button" type="submit" disabled={isLoading}><Search size={34} aria-hidden="true" /><span>{isLoading ? "Đang tìm…" : "Tìm kiếm"}</span></button>
      </form>

      <div className="staff-lookup-toolbar">
        <div className="staff-lookup-tabs" role="group" aria-label="Loại đặt sân">
          {staffBookingTypes.map((item) => <button type="button" key={item.value} className={bookingType === item.value ? "is-active" : ""} aria-pressed={bookingType === item.value}
            onClick={() => setBookingType(item.value)}>{item.label}{" "}<span className="staff-lookup-tab-count">{isLoading ? "…" : error ? "–" : matchingBookings.filter((booking) => item.value === "ALL" || booking.type === item.value).length}</span></button>)}
        </div>
        <div className="staff-lookup-selects">
          <BookingMultiSelect label="Trạng thái" accessibleLabel="Lọc trạng thái booking" options={statusOptions} values={statuses} onChange={setStatuses} />
          <BookingMultiSelect label="Kết toán" accessibleLabel="Lọc kết toán theo buổi" options={paymentOptions} values={paymentStatuses} onChange={setPaymentStatuses}
            disabled={bookingType === "RECURRING"} allLabel={bookingType === "RECURRING" ? "Từng buổi" : "Tất cả"}
            hint="Lọc kết toán của đặt sân lẻ. Với lịch cố định, xem từng buổi trong Chi tiết." />
        </div>
      </div>

      {error && <p className="staff-alert staff-alert-error" role="alert">{error}</p>}
      <div className="staff-lookup-table-frame">
        <div className="staff-lookup-table-scroll" role="region" aria-label="Bảng booking" tabIndex={0} aria-busy={isLoading}>
          <div className="staff-lookup-table-canvas">
            <table className="staff-lookup-table">
              <colgroup><col className="staff-col-code" /><col className="staff-col-customer" /><col className="staff-col-court" /><col className="staff-col-date" /><col className="staff-col-status" /><col className="staff-col-payment" /><col className="staff-col-money" /><col className="staff-col-actions" /></colgroup>
              <thead><tr><th scope="col">Mã</th><th scope="col">Khách</th><th scope="col">Sân</th><th scope="col">Ngày/Giờ</th><th scope="col">Trạng thái</th><th scope="col">Kết toán theo buổi</th><th scope="col">Tổng tiền</th><th scope="col"><span className="staff-sr-only">Thao tác</span></th></tr></thead>
              <tbody>
                {isLoading ? <tr><td colSpan={8}><div className="staff-empty" role="status"><span className="staff-loading-dot" />Đang tải danh sách booking…</div></td></tr>
                  : error ? <tr><td colSpan={8}><div className="staff-empty"><ClipboardList size={30} /><strong>Chưa thể hiển thị danh sách</strong><span>Kiểm tra bộ lọc và tìm kiếm lại.</span></div></td></tr>
                    : !visible.length ? <tr><td colSpan={8}><div className="staff-empty"><Search size={30} /><strong>Không tìm thấy booking</strong><span>Thử thay đổi thông tin tìm kiếm hoặc đặt lại bộ lọc.</span><button type="button" className="staff-button" onClick={reset}>Đặt lại bộ lọc</button></div></td></tr>
                      : visible.map((booking) => {
                        const isRecurring = booking.type === "RECURRING";
                        const workflow = bookingWorkflowState(booking);
                        const awaitingPayment = workflow === "AWAITING_PAYMENT";
                        const awaitingConfirmation = workflow === "AWAITING_CONFIRMATION";
                        const badgeStatus = workflow === "NORMAL" ? booking.status.toLowerCase() : "pending";
                        const lookupSessions = booking.lookupSessions ?? [];
                        return <tr key={booking.id}>
                        <td>{awaitingPayment ? <strong className="staff-lookup-code" title={booking.code}>{isRecurring ? `Gói ${booking.code}` : `BK…${String(booking.id).padStart(2, "0")}`}</strong>
                          : <Link className="staff-lookup-code" to={`/staff/bookings/${booking.id}`} title={booking.code} aria-label={booking.code}>{isRecurring ? `Gói ${booking.code}` : `BK…${String(booking.id).padStart(2, "0")}`}</Link>}
                          <span className={`staff-booking-kind${isRecurring ? " is-recurring" : ""}`}>{isRecurring ? "Lịch cố định" : "Đặt sân lẻ"}</span></td>
                        <td title={`${booking.customer.fullName} - ${booking.customer.phone} - ${booking.customer.email}`}><strong className="staff-lookup-customer-name">{booking.customer.fullName}</strong><span className="staff-lookup-customer-contact">{booking.customer.phone} · {booking.customer.email}</span></td>
                        <td>{booking.courtName}</td>
                        <td><span className="staff-lookup-date"><time dateTime={booking.startDate}>{formatBookingDate(booking.startDate)}</time>{isRecurring && booking.endDate !== booking.startDate && <> – <time dateTime={booking.endDate}>{formatBookingDate(booking.endDate)}</time></>}</span>
                          <span className="staff-lookup-time">{booking.startTime} – {booking.endTime}</span>{isRecurring && <>
                            <span className="staff-lookup-repeat">{formatBookingDays(booking.daysOfWeek)} · {booking.sessionCount} buổi</span>
                          </>}</td>
                        <td><span className={`staff-badge staff-badge-${badgeStatus}`}>{bookingWorkflowLabel(booking)}</span>
                          {awaitingConfirmation && booking.expireAt && <ConfirmationCountdown expireAt={booking.expireAt} />}</td>
                        <td>{isRecurring ? booking.paymentStatus === "PAID"
                          ? <span className="staff-package-payment"><strong>{booking.settledSessionCount}/{booking.sessionCount} đã kết toán</strong><small>Theo từng buổi</small></span>
                          : <span className="staff-package-payment"><strong>{booking.status === "CANCELLED" ? "–" : "Chưa thanh toán gói"}</strong>{booking.status !== "CANCELLED" && <small>Chờ xác nhận</small>}</span>
                          : settlementStatus(booking)
                            ? <span className={`staff-payment-label ${settlementStatus(booking) === "SETTLED" ? "is-paid" : ""}`}>{settlementLabel(settlementStatus(booking))}</span>
                            : <span aria-label="Chưa có kết toán">–</span>}</td>
                        <td>{formatBookingMoney(booking.amount)}{isRecurring && <small className="staff-lookup-money-note">Tiền sân gói</small>}</td>
                        <td>{awaitingPayment ? <span className="staff-lookup-detail-disabled">Chờ thanh toán</span>
                          : <Link className="staff-lookup-detail-link" to={`/staff/bookings/${booking.id}`} aria-label={`Chi tiết ${isRecurring ? "gói" : "booking"} ${booking.code}`}>Chi tiết</Link>}</td>
                      </tr>; })}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </section>
  );
}
