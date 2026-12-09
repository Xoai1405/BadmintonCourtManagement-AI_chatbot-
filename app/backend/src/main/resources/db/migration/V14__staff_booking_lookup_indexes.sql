-- Reconstructed V14 migration.
-- Purpose: Improve staff lookup performance for single bookings.
-- Original migration file was lost.

CREATE INDEX IF NOT EXISTS idx_bookings_single_lookup
ON public.bookings (
    booking_date DESC,
    start_time DESC
)
WHERE recurring_booking_id IS NULL;