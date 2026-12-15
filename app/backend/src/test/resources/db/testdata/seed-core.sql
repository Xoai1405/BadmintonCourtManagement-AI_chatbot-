-- SmashFlow test-only seed data.
-- Run ONLY against the local database named smashflow_test after Flyway V1-V18 succeeds.
-- These records are synthetic and must never be loaded into a shared/production database.

DO $$
BEGIN
    IF current_database() <> 'smashflow_test' THEN
        RAISE EXCEPTION 'Safety stop: expected database smashflow_test, connected to %', current_database();
    END IF;
END;
$$;

BEGIN;

-- BCrypt hash of the shared local test password: SmashFlowTest@2026
-- Generated with BCrypt cost 10. Test-only account credentials.
INSERT INTO public.users (
    id, full_name, phone_number, email, password_hash,
    role, status, created_at, email_verified, password_changed_at
)
VALUES
    (900001, 'SmashFlow Test Manager', '0909000001', 'manager.test@smashflow.local',
     '$2y$10$AmvdwGdh8O4T3ZpyiUWzgOfqPqxe5prg9rm/ikU/De.UDASAm2MkG',
     'MANAGER', 'ACTIVE', CURRENT_TIMESTAMP, TRUE, NULL),
    (900002, 'SmashFlow Test Staff', '0909000002', 'staff.test@smashflow.local',
     '$2y$10$AmvdwGdh8O4T3ZpyiUWzgOfqPqxe5prg9rm/ikU/De.UDASAm2MkG',
     'STAFF', 'ACTIVE', CURRENT_TIMESTAMP, TRUE, NULL),
    (900003, 'SmashFlow Test Customer 01', '0909000003', 'customer01.test@smashflow.local',
     '$2y$10$AmvdwGdh8O4T3ZpyiUWzgOfqPqxe5prg9rm/ikU/De.UDASAm2MkG',
     'CUSTOMER', 'ACTIVE', CURRENT_TIMESTAMP, TRUE, NULL),
    (900004, 'SmashFlow Test Customer 02', '0909000004', 'customer02.test@smashflow.local',
     '$2y$10$AmvdwGdh8O4T3ZpyiUWzgOfqPqxe5prg9rm/ikU/De.UDASAm2MkG',
     'CUSTOMER', 'ACTIVE', CURRENT_TIMESTAMP, TRUE, NULL)
ON CONFLICT (id) DO UPDATE SET
    full_name = EXCLUDED.full_name,
    phone_number = EXCLUDED.phone_number,
    email = EXCLUDED.email,
    password_hash = EXCLUDED.password_hash,
    role = EXCLUDED.role,
    status = EXCLUDED.status,
    email_verified = EXCLUDED.email_verified,
    password_changed_at = EXCLUDED.password_changed_at;

INSERT INTO public.courts (
    id, name, court_type, image_url, description, status,
    status_start_at, status_end_at, indefinite_closure, status_reason
)
VALUES
    (910001, 'TEST-Court-01', 'STANDARD_OUTDOOR', NULL, 'Synthetic test court 01', 'ACTIVE', NULL, NULL, FALSE, NULL),
    (910002, 'TEST-Court-02', 'STANDARD_OUTDOOR', NULL, 'Synthetic test court 02', 'ACTIVE', NULL, NULL, FALSE, NULL),
    (910003, 'TEST-Court-03', 'STANDARD_INDOOR',  NULL, 'Synthetic test court 03', 'ACTIVE', NULL, NULL, FALSE, NULL),
    (910004, 'TEST-Court-04', 'STANDARD_INDOOR',  NULL, 'Synthetic test court 04', 'ACTIVE', NULL, NULL, FALSE, NULL),
    (910005, 'TEST-Court-05', 'VIP_INDOOR',       NULL, 'Synthetic test court 05', 'ACTIVE', NULL, NULL, FALSE, NULL),
    (910006, 'TEST-Court-06-MAINT', 'STANDARD_OUTDOOR', NULL, 'Synthetic maintenance test court', 'MAINTENANCE',
        CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '30 days', FALSE, 'TEST maintenance window'),
    (910007, 'TEST-Court-07-CLOSED', 'VIP_INDOOR', NULL, 'Synthetic closed test court', 'CLOSED',
        CURRENT_TIMESTAMP - INTERVAL '1 day', NULL, TRUE, 'TEST indefinite closure')
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    court_type = EXCLUDED.court_type,
    image_url = EXCLUDED.image_url,
    description = EXCLUDED.description,
    status = EXCLUDED.status,
    status_start_at = EXCLUDED.status_start_at,
    status_end_at = EXCLUDED.status_end_at,
    indefinite_closure = EXCLUDED.indefinite_closure,
    status_reason = EXCLUDED.status_reason;

-- Synthetic prices for predictable test assertions; these are NOT real SmashFlow prices.
INSERT INTO public.price_configs (court_type, price_normal_hour, price_peak_hour)
VALUES
    ('STANDARD_OUTDOOR', 80000.00, 120000.00),
    ('STANDARD_INDOOR',  100000.00, 150000.00),
    ('VIP_INDOOR',       150000.00, 220000.00)
ON CONFLICT (court_type) DO UPDATE SET
    price_normal_hour = EXCLUDED.price_normal_hour,
    price_peak_hour = EXCLUDED.price_peak_hour;

INSERT INTO public.discount_configs (id, min_months, discount_percent, status)
VALUES
    (920001, 1,  5.00, 'ACTIVE'),
    (920002, 3, 10.00, 'ACTIVE'),
    (920003, 6, 15.00, 'ACTIVE'),
    (920004, 12, 20.00, 'ACTIVE')
ON CONFLICT (id) DO UPDATE SET
    min_months = EXCLUDED.min_months,
    discount_percent = EXCLUDED.discount_percent,
    status = EXCLUDED.status;

INSERT INTO public.services (id, name, category, unit_price, status, deleted_at)
VALUES
    (930001, 'TEST-Water', 'DRINK', 10000.00, 'ACTIVE', NULL),
    (930002, 'TEST-Sports-Drink', 'DRINK', 15000.00, 'ACTIVE', NULL),
    (930003, 'TEST-Racket-Rental', 'RACKET_RENTAL', 30000.00, 'ACTIVE', NULL),
    (930004, 'TEST-Towel-Out-Of-Stock', 'OTHER', 5000.00, 'OUT_OF_STOCK', NULL)
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    category = EXCLUDED.category,
    unit_price = EXCLUDED.unit_price,
    status = EXCLUDED.status,
    deleted_at = EXCLUDED.deleted_at;

-- Keep BIGSERIAL sequences ahead of explicitly seeded IDs.
SELECT setval(pg_get_serial_sequence('public.users', 'id'), (SELECT MAX(id) FROM public.users), TRUE);
SELECT setval(pg_get_serial_sequence('public.courts', 'id'), (SELECT MAX(id) FROM public.courts), TRUE);
SELECT setval(pg_get_serial_sequence('public.discount_configs', 'id'), (SELECT MAX(id) FROM public.discount_configs), TRUE);
SELECT setval(pg_get_serial_sequence('public.services', 'id'), (SELECT MAX(id) FROM public.services), TRUE);

COMMIT;
