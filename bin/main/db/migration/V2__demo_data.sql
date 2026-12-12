-- Deterministic tiny demonstration dataset. The full assignment small/large profiles are still a separate data-generator task.
INSERT INTO accounts(id, code, name, status, billing_state, created_at)
VALUES (1, 'NORTHWIND', 'Northwind Systems', 'ACTIVE', 'CURRENT', '2026-01-01T00:00:00Z');
INSERT INTO departments(id, account_id, name) VALUES
 (1, 1, 'Sales'), (2, 1, 'Finance');
INSERT INTO cost_centres(id, account_id, code, name) VALUES (1, 1, 'CC-SALES-01', 'Sales Operations');
INSERT INTO employees(id, account_id, department_id, cost_centre_id, employee_code, full_name, email, phone, passport_number, grade, is_active, created_at) VALUES
 (1, 1, 1, 1, 'NW-001', 'Asha Rao', 'asha.rao@northwind.test', '+91-9000000001', 'P-DEMO-1001', 'L3', TRUE, '2025-01-01T00:00:00Z'),
 (2, 1, 2, NULL, 'NW-002', 'Kiran Iyer', 'kiran.iyer@northwind.test', '+91-9000000002', NULL, 'L4', TRUE, '2025-01-01T00:00:00Z');
INSERT INTO app_users(id, account_id, employee_id, email, role, is_active) VALUES
 (1, 1, 1, 'travel.admin@northwind.test', 'TRAVEL_ADMIN', TRUE),
 (2, 1, 2, 'finance@northwind.test', 'FINANCE', TRUE),
 (3, NULL, NULL, 'ops@waypoint.test', 'INTERNAL_OPS', TRUE);
INSERT INTO trips(id, account_id, trip_code, requested_by, purpose, trip_type, status, approver_id, approved_at, start_date, end_date, created_at) VALUES
 (1001, 1, 'NW-TRIP-1001', 1, 'Quarterly customer visit', 'DOMESTIC', 'APPROVED', 2, '2026-07-01T08:00:00Z', '2026-07-10', '2026-07-12', '2026-06-20T10:00:00Z'),
 (1002, 1, 'NW-TRIP-1002', 1, 'Partner meeting', 'DOMESTIC', 'COMPLETED', 2, '2026-08-05T08:00:00Z', '2026-08-20', '2026-08-21', '2026-08-01T10:00:00Z');
INSERT INTO trip_travellers(trip_id, employee_id, is_primary) VALUES (1001,1,TRUE),(1001,2,FALSE),(1002,1,TRUE);
INSERT INTO flight_bookings(id, trip_id, traveller_id, pnr, airline_code, airline_name, flight_number, origin, destination, departure_at, arrival_at, cabin_class, fare_type, base_fare, taxes, convenience_fee, total_amount, status, booked_at, refund_amount) VALUES
 (5001, 1001, 1, 'NWPNR1', '6E', 'IndiGo', '6E-201', 'Chennai', 'Bengaluru', '2026-07-10T03:30:00Z', '2026-07-10T04:35:00Z', 'ECONOMY', 'FLEX', 5200.00, 936.00, 150.00, 6286.00, 'BOOKED', '2026-06-20T10:15:00Z', 0.00),
 (5002, 1002, 1, 'NWPNR2', 'AI', 'Air India', 'AI-501', 'Bengaluru', 'Mumbai', '2026-08-20T05:00:00Z', '2026-08-20T06:45:00Z', 'ECONOMY', 'SAVER', 6100.00, 1098.00, 100.00, 7298.00, 'CANCELLED', '2026-08-01T10:15:00Z', 4200.00);
INSERT INTO hotel_bookings(id, trip_id, traveller_id, hotel_name, city, check_in, check_out, nights, room_type, room_count, base_amount, taxes, total_amount, status, booked_at, refund_amount) VALUES
 (6001, 1001, 1, 'Central Business Hotel', 'Bengaluru', '2026-07-10', '2026-07-12', 2, 'DELUXE', 1, 8000.00, 1440.00, 9440.00, 'BOOKED', '2026-06-20T10:20:00Z', 0.00);
INSERT INTO cab_bookings(id, trip_id, traveller_id, city, pickup_at, vehicle_type, distance_km, total_amount, status, booked_at) VALUES
 (7001, 1001, 1, 'Bengaluru', '2026-07-10T05:00:00Z', 'SEDAN', 18.50, 650.00, 'COMPLETED', '2026-06-20T10:25:00Z');
INSERT INTO invoices(id, account_id, invoice_number, invoice_date, trip_id) VALUES
 (8001, 1, 'INV-NW-1001', '2026-07-15', 1001), (8002, 1, 'INV-NW-1002', '2026-08-25', 1002);
INSERT INTO invoice_lines(id, invoice_id, booking_category, booking_id, taxable_amount, tax_amount, total_amount) VALUES
 (9001, 8001, 'FLIGHT', 5001, 5350.00, 936.00, 6286.00),
 (9002, 8001, 'HOTEL', 6001, 8000.00, 1440.00, 9440.00),
 (9003, 8001, 'CAB', 7001, 650.00, 0.00, 650.00),
 (9004, 8002, 'FLIGHT', 5002, 6200.00, 1098.00, 7298.00);
SELECT setval(pg_get_serial_sequence('accounts','id'), (SELECT MAX(id) FROM accounts));
SELECT setval(pg_get_serial_sequence('departments','id'), (SELECT MAX(id) FROM departments));
SELECT setval(pg_get_serial_sequence('cost_centres','id'), (SELECT MAX(id) FROM cost_centres));
SELECT setval(pg_get_serial_sequence('employees','id'), (SELECT MAX(id) FROM employees));
SELECT setval(pg_get_serial_sequence('app_users','id'), (SELECT MAX(id) FROM app_users));
SELECT setval(pg_get_serial_sequence('trips','id'), (SELECT MAX(id) FROM trips));
SELECT setval(pg_get_serial_sequence('flight_bookings','id'), (SELECT MAX(id) FROM flight_bookings));
SELECT setval(pg_get_serial_sequence('hotel_bookings','id'), (SELECT MAX(id) FROM hotel_bookings));
SELECT setval(pg_get_serial_sequence('cab_bookings','id'), (SELECT MAX(id) FROM cab_bookings));
SELECT setval(pg_get_serial_sequence('invoices','id'), (SELECT MAX(id) FROM invoices));
SELECT setval(pg_get_serial_sequence('invoice_lines','id'), (SELECT MAX(id) FROM invoice_lines));
