-- Date filters in reporting_booking_rows use the IST calendar date, not the raw timestamptz.
-- Expression indexes match those filters so a date range can avoid a full booking-table scan.
CREATE INDEX ix_flight_booking_date_ist
    ON flight_bookings (((booked_at AT TIME ZONE 'Asia/Kolkata')::date));
CREATE INDEX ix_flight_travel_date_ist
    ON flight_bookings (((departure_at AT TIME ZONE 'Asia/Kolkata')::date));
CREATE INDEX ix_hotel_booking_date_ist
    ON hotel_bookings (((booked_at AT TIME ZONE 'Asia/Kolkata')::date));
CREATE INDEX ix_cab_booking_date_ist
    ON cab_bookings (((booked_at AT TIME ZONE 'Asia/Kolkata')::date));
CREATE INDEX ix_cab_travel_date_ist
    ON cab_bookings (((pickup_at AT TIME ZONE 'Asia/Kolkata')::date));
