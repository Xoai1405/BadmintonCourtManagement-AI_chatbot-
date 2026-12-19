-- Destructive reset for the LOCAL SmashFlow test database only.
-- This script preserves Flyway history, business_hour_configs and the 25 FAQs from V17.
-- After running it, run seed-core.sql again. Run seed-performance-300.sql only when needed.

DO $$
BEGIN
    IF current_database() <> 'smashflow_test' THEN
        RAISE EXCEPTION 'SAFETY STOP: reset-test-suite.sql is allowed only on smashflow_test. Connected to %', current_database();
    END IF;
END;
$$;

BEGIN;

DELETE FROM public.refresh_tokens;
DELETE FROM public.user_sessions;
DELETE FROM public.email_verification_tokens;
DELETE FROM public.password_reset_tokens;
DELETE FROM public.booking_services;
DELETE FROM public.bookings;
DELETE FROM public.recurring_bookings;
DELETE FROM public.services;
DELETE FROM public.discount_configs;
DELETE FROM public.price_configs;
DELETE FROM public.courts;
DELETE FROM public.users;

-- V17 creates FAQ IDs 1-25 on a fresh database. Preserve those migration fixtures,
-- and remove any additional FAQ rows created by a test suite.
DELETE FROM public.faqs WHERE id > 25;

-- Restart identity sequences. price_configs sequence name may still reflect the
-- intermediate V3 table name; pg_get_serial_sequence resolves the actual sequence.
SELECT setval(pg_get_serial_sequence('public.users', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.courts', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.price_configs', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.discount_configs', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.recurring_bookings', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.bookings', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.services', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.booking_services', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.email_verification_tokens', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.password_reset_tokens', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.user_sessions', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.refresh_tokens', 'id'), 1, FALSE);
SELECT setval(pg_get_serial_sequence('public.faqs', 'id'), 25, TRUE);

COMMIT;
