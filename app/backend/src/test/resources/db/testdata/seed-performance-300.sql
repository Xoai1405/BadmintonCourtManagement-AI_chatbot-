-- Optional 300-booking dataset for NFR-03 / JMeter performance checks.
-- Run ONLY against smashflow_test after seed-core.sql.
-- Creates one booking per active test court per future day (5 courts x 60 days).
-- All non-cancelled bookings are CONFIRMED + PAID and future-dated so scheduled jobs
-- do not expire or mark them NO_SHOW during the performance run.

DO $$
BEGIN
    IF current_database() <> 'smashflow_test' THEN
        RAISE EXCEPTION 'Safety stop: expected database smashflow_test, connected to %', current_database();
    END IF;
    IF (SELECT COUNT(*) FROM public.courts WHERE id BETWEEN 910001 AND 910005 AND status = 'ACTIVE') <> 5 THEN
        RAISE EXCEPTION 'Expected the five active test courts from seed-core.sql. Run seed-core.sql first.';
    END IF;
    IF (SELECT COUNT(*) FROM public.users WHERE id IN (900003, 900004)) <> 2 THEN
        RAISE EXCEPTION 'Expected both test customers from seed-core.sql. Run seed-core.sql first.';
    END IF;
END;
$$;

BEGIN;

DELETE FROM public.bookings
WHERE booking_code LIKE 'PERF-%';

WITH slots AS (
    SELECT
        c.id AS court_id,
        c.court_type,
        day_offset,
        ROW_NUMBER() OVER (ORDER BY day_offset, c.id)::BIGINT AS seq_no
    FROM public.courts c
    CROSS JOIN generate_series(1, 60) AS days(day_offset)
    WHERE c.id BETWEEN 910001 AND 910005
      AND c.status = 'ACTIVE'
)
INSERT INTO public.bookings (
    id, booking_code, customer_id, created_by_staff_id, recurring_booking_id,
    court_id, booking_date, start_time, end_time,
    court_price, service_price, total_amount,
    booking_status, payment_status, payment_method,
    cancel_reason, cancelled_at, expire_at, created_at, paid_at, paid_by_staff_id
)
SELECT
    950000 + s.seq_no,
    'PERF-' || LPAD(s.seq_no::TEXT, 4, '0'),
    CASE WHEN s.seq_no % 2 = 0 THEN 900003 ELSE 900004 END,
    NULL,
    NULL,
    s.court_id,
    CURRENT_DATE + s.day_offset,
    CASE (s.seq_no % 3)
        WHEN 0 THEN TIME '18:00'
        WHEN 1 THEN TIME '08:00'
        ELSE TIME '10:00'
    END,
    CASE (s.seq_no % 3)
        WHEN 0 THEN TIME '19:00'
        WHEN 1 THEN TIME '09:00'
        ELSE TIME '11:00'
    END,
    CASE s.court_type
        WHEN 'STANDARD_OUTDOOR' THEN 80000.00
        WHEN 'STANDARD_INDOOR' THEN 100000.00
        ELSE 150000.00
    END,
    0.00,
    CASE s.court_type
        WHEN 'STANDARD_OUTDOOR' THEN 80000.00
        WHEN 'STANDARD_INDOOR' THEN 100000.00
        ELSE 150000.00
    END,
    CASE WHEN s.seq_no % 10 = 0 THEN 'CANCELLED' ELSE 'CONFIRMED' END,
    CASE WHEN s.seq_no % 10 = 0 AND s.seq_no % 20 <> 0 THEN 'UNPAID' ELSE 'PAID' END,
    CASE WHEN s.seq_no % 10 = 0 AND s.seq_no % 20 <> 0 THEN NULL ELSE 'BANK_TRANSFER' END,
    CASE WHEN s.seq_no % 10 = 0 THEN 'Synthetic performance dataset cancellation' ELSE NULL END,
    CASE WHEN s.seq_no % 10 = 0 THEN CURRENT_TIMESTAMP - INTERVAL '12 hours' ELSE NULL END,
    NULL,
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    CASE WHEN s.seq_no % 10 = 0 AND s.seq_no % 20 <> 0 THEN NULL ELSE CURRENT_TIMESTAMP - INTERVAL '1 day' END,
    NULL
FROM slots s;

SELECT setval(pg_get_serial_sequence('public.bookings', 'id'), (SELECT MAX(id) FROM public.bookings), TRUE);

COMMIT;

-- Expected inserted performance records: 300 (270 CONFIRMED, 30 CANCELLED).
