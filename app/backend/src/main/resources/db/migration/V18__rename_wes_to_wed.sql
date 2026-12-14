-- Chuẩn hóa Wednesday trong days_of_week theo viết tắt WED.
UPDATE recurring_bookings
SET days_of_week = replace(days_of_week, 'WES', 'WED')
WHERE days_of_week LIKE '%WES%';
