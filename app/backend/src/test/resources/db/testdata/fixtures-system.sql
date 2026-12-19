-- =====================================================================
-- SmashFlow System Test – fixture bổ sung cho collection 9 module
-- Chạy SAU seed-core.sql, NGAY TRƯỚC khi chạy Newman.
-- Chỉ dùng cho các trạng thái API không tạo được (quá khứ / tổ hợp không hợp lệ).
-- Thời gian tính theo Asia/Ho_Chi_Minh. Chạy trong khoảng 01:00–23:30.
-- =====================================================================
DO $$
BEGIN
    IF current_database() <> 'smashflow_test' THEN
        RAISE EXCEPTION 'Safety stop: expected database smashflow_test, connected to %', current_database();
    END IF;
    IF (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time NOT BETWEEN TIME '01:00' AND TIME '23:30' THEN
        RAISE EXCEPTION 'Chỉ nạp fixture trong khoảng 01:00–23:30 (giờ Việt Nam). Bây giờ là %. Một số booking được tính theo giờ hiện tại sẽ vượt qua nửa đêm.',
            to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh', 'HH24:MI');
    END IF;
END;
$$;

BEGIN;

CREATE TEMP TABLE _fx_now ON COMMIT DROP AS
SELECT (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')                          AS ts,
       (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date                    AS d0,
       date_trunc('minute', now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time AS t0;

-- ---------------------------------------------------------------------
-- Booking lẻ (ID 950001–950099)
-- ---------------------------------------------------------------------
INSERT INTO public.bookings (id, booking_code, customer_id, created_by_staff_id, court_id,
    booking_date, start_time, end_time, court_price, service_price, total_amount,
    booking_status, payment_status, payment_method, cancel_reason, cancelled_at,
    expire_at, created_at, paid_at, paid_by_staff_id)
SELECT v.* FROM _fx_now n, LATERAL (VALUES
 -- OP-03a / CN-07: CONFIRMED, đã bắt đầu 10 phút (chưa đủ 30 phút để NO_SHOW)
 (950001, 'FX-NS-EARLY', 900003, 900002, 910001, n.d0, n.t0 - interval '10 min', n.t0 + interval '20 min',
  100000.00, 0.00, 100000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 -- OP-03b: CONFIRMED, đã bắt đầu 45 phút (đủ điều kiện NO_SHOW)
 (950002, 'FX-NS-LATE', 900003, 900002, 910002, n.d0, n.t0 - interval '45 min', n.t0 + interval '15 min',
  80000.00, 0.00, 80000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 -- OP-03c: CHECKED_IN, đã bắt đầu 45 phút (NO_SHOW không được ghi đè)
 (950003, 'FX-NS-CHECKIN', 900003, 900002, 910003, n.d0, n.t0 - interval '45 min', n.t0 + interval '15 min',
  100000.00, 0.00, 100000.00, 'CHECKED_IN', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 -- CRT-08: NO_SHOW/SETTLED trên COURT-01 ngày D+6 08:00–08:30
 (950004, 'FX-CRT08-NS', 900003, 900002, 910001, n.d0 + 6, '08:00', '08:30',
  40000.00, 0.00, 40000.00, 'NO_SHOW', 'SETTLED', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 -- OP-17: CHECKED_IN/UNPAID (tổ hợp không hợp lệ, chỉ để kiểm tra từ chối settle)
 (950005, 'FX-OP17-CI-UNPAID', 900003, 900002, 910005, n.d0 + 12, '07:00', '08:00',
  150000.00, 0.00, 150000.00, 'CHECKED_IN', 'UNPAID', NULL, NULL, NULL, NULL, n.ts, NULL, NULL),
 -- OP-18: CONFIRMED/SETTLED (tổ hợp không hợp lệ, chỉ để kiểm tra từ chối complete)
 (950006, 'FX-OP18-CF-SETTLED', 900003, 900002, 910005, n.d0 + 12, '08:00', '09:00',
  150000.00, 0.00, 150000.00, 'CONFIRMED', 'SETTLED', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 -- BK-11 / BK-12 / BK-15: PENDING/UNPAID đã quá expireAt (Scheduler 5 giây sẽ hủy)
 (950007, 'FX-BK-EXPIRED', 900003, NULL, 910002, n.d0 + 12, '06:00', '07:00',
  80000.00, 0.00, 80000.00, 'PENDING', 'UNPAID', NULL, NULL, NULL, n.ts - interval '1 min', n.ts - interval '11 min', NULL, NULL),
 -- BK-16: PENDING/PAID đã quá expireAt (hạn 30 phút sau khi báo chuyển khoản)
 (950008, 'FX-BK16-PAID-EXP', 900003, NULL, 910002, n.d0 + 12, '07:00', '08:00',
  80000.00, 0.00, 80000.00, 'PENDING', 'PAID', 'BANK_TRANSFER', NULL, NULL, n.ts - interval '1 min', n.ts - interval '41 min', n.ts - interval '31 min', NULL),
 -- OP-12: CONFIRMED chưa check-in, đã kết thúc hơn 1 giờ (job NO_SHOW 5 phút)
 (950009, 'FX-OP12-ENDED', 900003, 900002, 910004, n.d0 - 1, '08:00', '09:00',
  100000.00, 0.00, 100000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 -- OP-13: CHECKED_IN và CANCELLED đã kết thúc hơn 1 giờ (job không được ghi đè)
 (950010, 'FX-OP13-CI', 900003, 900002, 910004, n.d0 - 1, '10:00', '11:00',
  100000.00, 0.00, 100000.00, 'CHECKED_IN', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 (950011, 'FX-OP13-CANCEL', 900003, 900002, 910004, n.d0 - 1, '12:00', '13:00',
  100000.00, 0.00, 100000.00, 'CANCELLED', 'PAID', 'CASH', 'Fixture hủy', n.ts, NULL, n.ts, n.ts, 900002),
 -- AD-04: 5 booking báo cáo tháng 01/2027 trên COURT-02
 (950021, 'RPT-01', 900003, 900002, 910002, DATE '2027-01-04', '08:00', '09:00',
  200000.00, 20000.00, 220000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 (950022, 'RPT-02', 900003, 900002, 910002, DATE '2027-01-05', '08:00', '09:00',
  150000.00, 40000.00, 190000.00, 'COMPLETED', 'SETTLED', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 (950023, 'RPT-03', 900003, 900002, 910002, DATE '2027-01-06', '08:00', '09:00',
  100000.00, 30000.00, 130000.00, 'CANCELLED', 'PAID', 'CASH', 'Fixture báo cáo', n.ts, NULL, n.ts, n.ts, 900002),
 (950024, 'RPT-04', 900003, 900002, 910002, DATE '2027-01-07', '08:00', '09:00',
  100000.00, 10000.00, 110000.00, 'CHECKED_IN', 'PAID', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002),
 (950025, 'RPT-05', 900003, 900002, 910002, DATE '2027-01-08', '08:00', '09:00',
  100000.00, 0.00, 100000.00, 'NO_SHOW', 'SETTLED', 'CASH', NULL, NULL, NULL, n.ts, n.ts, 900002)
) AS v(id, booking_code, customer_id, created_by_staff_id, court_id, booking_date, start_time, end_time,
       court_price, service_price, total_amount, booking_status, payment_status, payment_method,
       cancel_reason, cancelled_at, expire_at, created_at, paid_at, paid_by_staff_id);

-- ---------------------------------------------------------------------
-- Gói cố định (ID 960001–960099) và buổi con (ID 951001+)
-- ---------------------------------------------------------------------
INSERT INTO public.recurring_bookings (id, customer_id, created_by_staff_id, court_id, start_date, end_date,
    days_of_week, start_time, end_time, discount_rate, total_amount, status, created_at)
SELECT v.* FROM _fx_now n, LATERAL (VALUES
 -- CN-15: gói của CUS-01, mọi buổi UNPAID, 1 buổi vừa bắt đầu (còn ít hơn 1 giờ)
 (960001::bigint, 900003::bigint, NULL::bigint, 910004::bigint, n.d0, n.d0 + 5,
  'MON,TUE,WED,THU,FRI,SAT,SUN', '06:00'::time, '07:00'::time, 0.00, 200000.00, 'ACTIVE', n.ts),
 -- CN-09: gói 13 buổi: 3 COMPLETED, 1 NO_SHOW, 9 CONFIRMED (COURT-05 06:00–07:00)
 (960002, 900003, 900002, 910005, n.d0 - 4, n.d0 + 9,
  'MON,TUE,WED,THU,FRI,SAT,SUN', '06:00', '07:00', 0.00, 1950000.00, 'ACTIVE', n.ts),
 -- CN-16: gói hỗn hợp PENDING, CONFIRMED, CHECKED_IN, COMPLETED, NO_SHOW, CANCELLED (COURT-04 06:00–07:00)
 (960003, 900003, 900002, 910004, n.d0 - 3, n.d0 + 4,
  'MON,TUE,WED,THU,FRI,SAT,SUN', '06:00', '07:00', 0.00, 600000.00, 'ACTIVE', n.ts),
 -- RC-07: gói có 1 buổi PENDING đã quá hạn + buổi CHECKED_IN + COMPLETED (COURT-03 06:00–07:00)
 (960004, 900003, NULL, 910003, n.d0 - 2, n.d0 + 6,
  'MON,TUE,WED,THU,FRI,SAT,SUN', '06:00', '07:00', 0.00, 300000.00, 'ACTIVE', n.ts)
) AS v(id, customer_id, created_by_staff_id, court_id, start_date, end_date, days_of_week,
       start_time, end_time, discount_rate, total_amount, status, created_at);

INSERT INTO public.bookings (id, booking_code, customer_id, created_by_staff_id, recurring_booking_id, court_id,
    booking_date, start_time, end_time, court_price, service_price, total_amount,
    booking_status, payment_status, payment_method, expire_at, created_at, paid_at, paid_by_staff_id)
SELECT v.* FROM _fx_now n, LATERAL (VALUES
 -- CN-15
 (951001::bigint, 'FX-CN15-NEAR', 900003::bigint, NULL::bigint, 960001::bigint, 910004::bigint, n.d0,
  (n.t0 - interval '10 min')::time, (n.t0 + interval '20 min')::time, 100000.00, 0.00, 100000.00,
  'PENDING', 'UNPAID', NULL, n.ts + interval '1 day', n.ts, NULL::timestamp, NULL::bigint),
 (951002, 'FX-CN15-FAR', 900003, NULL, 960001, 910004, n.d0 + 5, '06:00', '07:00', 100000.00, 0.00, 100000.00,
  'PENDING', 'UNPAID', NULL, n.ts + interval '1 day', n.ts, NULL, NULL),
 -- CN-09
 (951011, 'FX-CN09-C1', 900003, 900002, 960002, 910005, n.d0 - 4, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'COMPLETED', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002),
 (951012, 'FX-CN09-C2', 900003, 900002, 960002, 910005, n.d0 - 3, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'COMPLETED', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002),
 (951013, 'FX-CN09-C3', 900003, 900002, 960002, 910005, n.d0 - 2, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'COMPLETED', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002),
 (951014, 'FX-CN09-NS', 900003, 900002, 960002, 910005, n.d0 - 1, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'NO_SHOW', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002),
 (951015, 'FX-CN09-F1', 900003, 900002, 960002, 910005, n.d0 + 1, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951016, 'FX-CN09-F2', 900003, 900002, 960002, 910005, n.d0 + 2, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951017, 'FX-CN09-F3', 900003, 900002, 960002, 910005, n.d0 + 3, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951018, 'FX-CN09-F4', 900003, 900002, 960002, 910005, n.d0 + 4, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951019, 'FX-CN09-F5', 900003, 900002, 960002, 910005, n.d0 + 5, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951020, 'FX-CN09-F6', 900003, 900002, 960002, 910005, n.d0 + 6, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951021, 'FX-CN09-F7', 900003, 900002, 960002, 910005, n.d0 + 7, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951022, 'FX-CN09-F8', 900003, 900002, 960002, 910005, n.d0 + 8, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951023, 'FX-CN09-F9', 900003, 900002, 960002, 910005, n.d0 + 9, '06:00', '07:00', 150000.00, 0.00, 150000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 -- CN-16
 (951031, 'FX-CN16-PEND', 900003, NULL, 960003, 910004, n.d0 + 1, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'PENDING', 'UNPAID', NULL, n.ts + interval '1 day', n.ts, NULL, NULL),
 (951032, 'FX-CN16-CONF', 900003, 900002, 960003, 910004, n.d0 + 2, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'CONFIRMED', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951033, 'FX-CN16-CHKIN', 900003, 900002, 960003, 910004, n.d0 + 3, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'CHECKED_IN', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951034, 'FX-CN16-COMPL', 900003, 900002, 960003, 910004, n.d0 - 3, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'COMPLETED', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002),
 (951035, 'FX-CN16-NOSHOW', 900003, 900002, 960003, 910004, n.d0 - 2, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'NO_SHOW', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002),
 (951036, 'FX-CN16-CANCEL', 900003, 900002, 960003, 910004, n.d0 + 4, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'CANCELLED', 'UNPAID', NULL, NULL, n.ts, NULL, NULL),
 -- RC-07
 (951041, 'FX-RC07-PEND', 900003, NULL, 960004, 910003, n.d0 + 5, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'PENDING', 'UNPAID', NULL, n.ts - interval '1 min', n.ts - interval '11 min', NULL, NULL),
 (951042, 'FX-RC07-PEND2', 900003, NULL, 960004, 910003, n.d0 + 6, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'PENDING', 'UNPAID', NULL, n.ts - interval '1 min', n.ts - interval '11 min', NULL, NULL),
 (951043, 'FX-RC07-CHKIN', 900003, NULL, 960004, 910003, n.d0 + 1, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'CHECKED_IN', 'PAID', 'CASH', NULL, n.ts, n.ts, 900002),
 (951044, 'FX-RC07-COMPL', 900003, NULL, 960004, 910003, n.d0 - 2, '06:00', '07:00', 100000.00, 0.00, 100000.00, 'COMPLETED', 'SETTLED', 'CASH', NULL, n.ts, n.ts, 900002)
) AS v(id, booking_code, customer_id, created_by_staff_id, recurring_booking_id, court_id, booking_date,
       start_time, end_time, court_price, service_price, total_amount, booking_status, payment_status,
       payment_method, expire_at, created_at, paid_at, paid_by_staff_id);

UPDATE public.bookings SET cancel_reason = 'Fixture hủy', cancelled_at = (SELECT ts FROM _fx_now)
WHERE id = 951036;

SELECT setval(pg_get_serial_sequence('public.bookings', 'id'), GREATEST((SELECT MAX(id) FROM public.bookings), 960000), TRUE);
SELECT setval(pg_get_serial_sequence('public.recurring_bookings', 'id'), GREATEST((SELECT MAX(id) FROM public.recurring_bookings), 970000), TRUE);

COMMIT;

SELECT booking_code, court_id, booking_date, start_time, end_time, booking_status, payment_status
FROM public.bookings WHERE id >= 950001 AND id < 960000 ORDER BY id;