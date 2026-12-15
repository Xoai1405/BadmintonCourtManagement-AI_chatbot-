-- Read-only verification queries. Run against smashflow_test.
SELECT current_database() AS database_name;
SELECT role, COUNT(*) AS total_users FROM public.users GROUP BY role ORDER BY role;
SELECT status, COUNT(*) AS total_courts FROM public.courts GROUP BY status ORDER BY status;
SELECT court_type, price_normal_hour, price_peak_hour FROM public.price_configs ORDER BY court_type;
SELECT min_months, discount_percent, status FROM public.discount_configs ORDER BY min_months;
SELECT status, COUNT(*) AS total_services FROM public.services GROUP BY status ORDER BY status;
SELECT status, COUNT(*) AS total_faqs FROM public.faqs GROUP BY status ORDER BY status;
SELECT booking_status, payment_status, COUNT(*) AS total_bookings
FROM public.bookings
WHERE booking_code LIKE 'PERF-%'
GROUP BY booking_status, payment_status
ORDER BY booking_status, payment_status;
