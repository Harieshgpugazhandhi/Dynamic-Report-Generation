-- September travel on Northwind so finance@northwind.test can run the same employee-wise
-- September report as assignment sample #2. Zenith rows remain on finance@zenith.test.
INSERT INTO trips(id, account_id, trip_code, requested_by, purpose, trip_type, status, approver_id, approved_at, start_date, end_date, created_at) VALUES
 (1004, 1, 'NW-TRIP-1004', 1, 'September review', 'DOMESTIC', 'APPROVED', 2, '2026-09-01T08:00:00Z', '2026-09-15', '2026-09-16', '2026-08-25T10:00:00Z');
INSERT INTO trip_travellers(trip_id, employee_id, is_primary) VALUES (1004, 1, TRUE), (1004, 2, FALSE);

INSERT INTO flight_bookings(id, trip_id, traveller_id, pnr, airline_code, airline_name, flight_number, origin, destination, departure_at, arrival_at, cabin_class, fare_type, base_fare, taxes, convenience_fee, total_amount, status, booked_at, refund_amount) VALUES
 (5007, 1004, 1, 'NWPNR4', '6E', 'IndiGo', '6E-401', 'Chennai', 'Hyderabad', '2026-09-15T03:00:00Z', '2026-09-15T04:15:00Z', 'ECONOMY', 'FLEX', 5500.00, 990.00, 150.00, 6640.00, 'BOOKED', '2026-08-25T10:15:00Z', 0.00),
 (5008, 1004, 2, 'NWPNR5', '6E', 'IndiGo', '6E-402', 'Chennai', 'Hyderabad', '2026-09-15T03:00:00Z', '2026-09-15T04:15:00Z', 'ECONOMY', 'FLEX', 5500.00, 990.00, 150.00, 6640.00, 'BOOKED', '2026-08-25T10:16:00Z', 0.00);
INSERT INTO hotel_bookings(id, trip_id, traveller_id, hotel_name, city, check_in, check_out, nights, room_type, room_count, base_amount, taxes, total_amount, status, booked_at, refund_amount) VALUES
 (6004, 1004, 1, 'Hyderabad Central', 'Hyderabad', '2026-09-15', '2026-09-16', 1, 'STANDARD', 1, 3500.00, 630.00, 4130.00, 'BOOKED', '2026-08-25T10:20:00Z', 0.00),
 (6005, 1004, 2, 'Hyderabad Central', 'Hyderabad', '2026-09-15', '2026-09-16', 1, 'STANDARD', 1, 3500.00, 630.00, 4130.00, 'BOOKED', '2026-08-25T10:21:00Z', 0.00);
INSERT INTO cab_bookings(id, trip_id, traveller_id, city, pickup_at, vehicle_type, distance_km, total_amount, status, booked_at) VALUES
 (7004, 1004, 1, 'Hyderabad', '2026-09-15T05:00:00Z', 'SEDAN', 15.00, 450.00, 'COMPLETED', '2026-08-25T10:25:00Z'),
 (7005, 1004, 2, 'Hyderabad', '2026-09-15T05:00:00Z', 'SEDAN', 15.00, 450.00, 'COMPLETED', '2026-08-25T10:26:00Z');

INSERT INTO invoices(id, account_id, invoice_number, invoice_date, trip_id) VALUES
 (8005, 1, 'INV-NW-1004', '2026-09-18', 1004);
INSERT INTO invoice_lines(id, invoice_id, booking_category, booking_id, taxable_amount, tax_amount, total_amount) VALUES
 (9011, 8005, 'FLIGHT', 5007, 5650.00, 990.00, 6640.00),
 (9012, 8005, 'FLIGHT', 5008, 5650.00, 990.00, 6640.00),
 (9013, 8005, 'HOTEL', 6004, 3500.00, 630.00, 4130.00),
 (9014, 8005, 'HOTEL', 6005, 3500.00, 630.00, 4130.00),
 (9015, 8005, 'CAB', 7004, 450.00, 0.00, 450.00),
 (9016, 8005, 'CAB', 7005, 450.00, 0.00, 450.00);

SELECT setval(pg_get_serial_sequence('trips','id'), (SELECT MAX(id) FROM trips));
SELECT setval(pg_get_serial_sequence('flight_bookings','id'), (SELECT MAX(id) FROM flight_bookings));
SELECT setval(pg_get_serial_sequence('hotel_bookings','id'), (SELECT MAX(id) FROM hotel_bookings));
SELECT setval(pg_get_serial_sequence('cab_bookings','id'), (SELECT MAX(id) FROM cab_bookings));
SELECT setval(pg_get_serial_sequence('invoices','id'), (SELECT MAX(id) FROM invoices));
SELECT setval(pg_get_serial_sequence('invoice_lines','id'), (SELECT MAX(id) FROM invoice_lines));