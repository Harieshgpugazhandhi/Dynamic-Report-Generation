-- Source amounts stay NUMERIC INR. Source instants stay timestamptz (UTC).
-- These columns let a report convert dates into the caller's zone.
-- Hotel check-in has no time, so travel_instant is null and the calendar date is kept.
-- units_per_inr is a demo rate (target currency for 1 INR), not a live market feed.
-- Replace rows in fx_rates to change a rate without a code change.

CREATE TABLE fx_rates (
    currency CHAR(3) PRIMARY KEY,
    units_per_inr NUMERIC(18, 8) NOT NULL CHECK (units_per_inr > 0),
    as_of DATE NOT NULL
);

INSERT INTO fx_rates (currency, units_per_inr, as_of) VALUES
    ('INR', 1.00000000, DATE '2026-12-01'),
    ('AUD', 0.01750000, DATE '2026-12-01'),
    ('USD', 0.01120000, DATE '2026-12-01'),
    ('EUR', 0.01040000, DATE '2026-12-01'),
    ('GBP', 0.00860000, DATE '2026-12-01'),
    ('SGD', 0.01480000, DATE '2026-12-01');

CREATE OR REPLACE VIEW reporting_booking_rows AS
WITH invoice_refs AS (
    SELECT i.account_id, i.trip_id, il.booking_category, il.booking_id,
           string_agg(DISTINCT i.invoice_number, ', ' ORDER BY i.invoice_number) AS invoice_number
    FROM invoice_lines il
    JOIN invoices i ON i.id = il.invoice_id
    GROUP BY i.account_id, i.trip_id, il.booking_category, il.booking_id
), trip_traveller_refs AS (
    SELECT tt.trip_id,
           string_agg(DISTINCT e.full_name, ', ' ORDER BY e.full_name) AS trip_travellers
    FROM trip_travellers tt
    JOIN trips t ON t.id = tt.trip_id
    JOIN employees e ON e.id = tt.employee_id AND e.account_id = t.account_id
    GROUP BY tt.trip_id
)
SELECT t.account_id, a.code AS account_code, a.name AS account_name,
       f.id AS booking_id, t.id AS trip_id, e.id AS employee_id, e.department_id, e.cost_centre_id,
       'FLIGHT'::varchar AS booking_category, (f.booked_at AT TIME ZONE 'Asia/Kolkata')::date AS booking_date,
       (f.departure_at AT TIME ZONE 'Asia/Kolkata')::date AS travel_date, f.status AS booking_status,
       t.status AS trip_status, t.trip_type, t.start_date AS trip_start_date, t.end_date AS trip_end_date,
       t.trip_code, e.employee_code, e.full_name AS employee_name,
       e.email AS employee_email, e.phone AS employee_phone, e.passport_number AS employee_passport,
       d.name AS department_name, cc.code AS cost_centre_code, cc.name AS cost_centre_name,
       t.purpose, ttr.trip_travellers, f.origin, f.destination, NULL::varchar AS city, f.airline_name AS supplier,
       f.pnr AS reference_number, f.flight_number, f.cabin_class, f.fare_type,
       NULL::varchar AS room_type, NULL::integer AS room_count,
       0::integer AS hotel_nights, 0::numeric AS distance_km,
       (f.base_fare + f.convenience_fee) AS base_amount, f.base_fare, f.convenience_fee, f.taxes,
       f.total_amount, f.refund_amount, ir.invoice_number,
       f.booked_at, f.departure_at AS travel_instant
FROM flight_bookings f JOIN trips t ON t.id=f.trip_id JOIN accounts a ON a.id=t.account_id JOIN employees e ON e.id=f.traveller_id AND e.account_id=t.account_id
LEFT JOIN departments d ON d.id=e.department_id AND d.account_id=t.account_id LEFT JOIN cost_centres cc ON cc.id=e.cost_centre_id AND cc.account_id=t.account_id
LEFT JOIN trip_traveller_refs ttr ON ttr.trip_id=t.id
LEFT JOIN invoice_refs ir ON ir.account_id=t.account_id AND ir.trip_id=t.id AND ir.booking_category='FLIGHT' AND ir.booking_id=f.id
UNION ALL
SELECT t.account_id, a.code, a.name, h.id, t.id, e.id, e.department_id, e.cost_centre_id, 'HOTEL'::varchar, (h.booked_at AT TIME ZONE 'Asia/Kolkata')::date,
       h.check_in, h.status, t.status, t.trip_type, t.start_date, t.end_date, t.trip_code, e.employee_code, e.full_name,
       e.email, e.phone, e.passport_number, d.name, cc.code, cc.name, t.purpose, ttr.trip_travellers,
       NULL::varchar, NULL::varchar, h.city, h.hotel_name, NULL::varchar, NULL::varchar,
       NULL::varchar, NULL::varchar, h.room_type, h.room_count, COALESCE(h.nights,0), 0::numeric,
       h.base_amount, 0::numeric, 0::numeric, h.taxes, h.total_amount, h.refund_amount, ir.invoice_number,
       h.booked_at, NULL::timestamptz
FROM hotel_bookings h JOIN trips t ON t.id=h.trip_id JOIN accounts a ON a.id=t.account_id JOIN employees e ON e.id=h.traveller_id AND e.account_id=t.account_id
LEFT JOIN departments d ON d.id=e.department_id AND d.account_id=t.account_id LEFT JOIN cost_centres cc ON cc.id=e.cost_centre_id AND cc.account_id=t.account_id
LEFT JOIN trip_traveller_refs ttr ON ttr.trip_id=t.id
LEFT JOIN invoice_refs ir ON ir.account_id=t.account_id AND ir.trip_id=t.id AND ir.booking_category='HOTEL' AND ir.booking_id=h.id
UNION ALL
SELECT t.account_id, a.code, a.name, c.id, t.id, e.id, e.department_id, e.cost_centre_id, 'CAB'::varchar, (c.booked_at AT TIME ZONE 'Asia/Kolkata')::date,
       (c.pickup_at AT TIME ZONE 'Asia/Kolkata')::date, c.status, t.status, t.trip_type, t.start_date, t.end_date, t.trip_code,
       e.employee_code, e.full_name, e.email, e.phone, e.passport_number, d.name, cc.code, cc.name,
       t.purpose, ttr.trip_travellers, NULL::varchar, NULL::varchar, c.city, c.vehicle_type, NULL::varchar, NULL::varchar,
       NULL::varchar, NULL::varchar, NULL::varchar, NULL::integer, 0::integer, c.distance_km,
       c.total_amount, 0::numeric, 0::numeric, 0::numeric, c.total_amount, 0::numeric, ir.invoice_number,
       c.booked_at, c.pickup_at
FROM cab_bookings c JOIN trips t ON t.id=c.trip_id JOIN accounts a ON a.id=t.account_id JOIN employees e ON e.id=c.traveller_id AND e.account_id=t.account_id
LEFT JOIN departments d ON d.id=e.department_id AND d.account_id=t.account_id LEFT JOIN cost_centres cc ON cc.id=e.cost_centre_id AND cc.account_id=t.account_id
LEFT JOIN trip_traveller_refs ttr ON ttr.trip_id=t.id
LEFT JOIN invoice_refs ir ON ir.account_id=t.account_id AND ir.trip_id=t.id AND ir.booking_category='CAB' AND ir.booking_id=c.id;
