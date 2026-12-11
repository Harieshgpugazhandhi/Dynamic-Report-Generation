-- Zenith Analytics for the September finance sample and the two-account route sample.
-- Northwind's existing July and August flights stay in the last-six-months window.
INSERT INTO accounts(id, code, name, status, billing_state, created_at)
VALUES (2, 'ZENITH', 'Zenith Analytics', 'ACTIVE', 'CURRENT', '2026-01-01T00:00:00Z');
INSERT INTO departments(id, account_id, name) VALUES (3, 2, 'Research');
INSERT INTO cost_centres(id, account_id, code, name) VALUES (2, 2, 'CC-RES-01', 'Research Travel');
INSERT INTO employees(id, account_id, department_id, cost_centre_id, employee_code, full_name, email, phone, passport_number, grade, is_active, created_at) VALUES
 (3, 2, 3, 2, 'ZN-001', 'Meera Shah', 'meera.shah@zenith.test', '+91-9100000001', 'P-DEMO-2001', 'L4', TRUE, '2025-01-01T00:00:00Z'),
 (4, 2, 3, 2, 'ZN-002', 'Rohan Das', 'rohan.das@zenith.test', '+91-9100000002', 'P-DEMO-2002', 'L3', TRUE, '2025-01-01T00:00:00Z');
INSERT INTO app_users(id, account_id, employee_id, email, role, is_active) VALUES
 (4, 2, 3, 'finance@zenith.test', 'FINANCE', TRUE);

INSERT INTO trips(id, account_id, trip_code, requested_by, purpose, trip_type, status, approver_id, approved_at, start_date, end_date, created_at) VALUES
 (2001, 2, 'ZN-TRIP-2001', 3, 'September client workshop', 'DOMESTIC', 'APPROVED', 4, '2026-09-01T08:00:00Z', '2026-09-05', '2026-09-07', '2026-08-20T10:00:00Z'),
 (2002, 2, 'ZN-TRIP-2002', 4, 'September site visit', 'DOMESTIC', 'APPROVED', 3, '2026-09-10T08:00:00Z', '2026-09-18', '2026-09-19', '2026-09-01T10:00:00Z'),
 (1003, 1, 'NW-TRIP-1003', 1, 'October route sample', 'DOMESTIC', 'APPROVED', 2, '2026-10-01T08:00:00Z', '2026-10-12', '2026-10-12', '2026-10-01T10:00:00Z');
INSERT INTO trip_travellers(trip_id, employee_id, is_primary) VALUES (2001,3,TRUE),(2002,4,TRUE),(1003,1,TRUE);

-- September employee spend: Meera taxes 2520 total 17220; Rohan taxes 1980 total 13480.
INSERT INTO flight_bookings(id, trip_id, traveller_id, pnr, airline_code, airline_name, flight_number, origin, destination, departure_at, arrival_at, cabin_class, fare_type, base_fare, taxes, convenience_fee, total_amount, status, booked_at, refund_amount) VALUES
 (5003, 2001, 3, 'ZNPNR1', '6E', 'IndiGo', '6E-301', 'Mumbai', 'Delhi', '2026-09-05T02:30:00Z', '2026-09-05T04:40:00Z', 'ECONOMY', 'FLEX', 10000.00, 1800.00, 200.00, 12000.00, 'BOOKED', '2026-08-20T10:15:00Z', 0.00),
 (5004, 2002, 4, 'ZNPNR2', 'AI', 'Air India', 'AI-801', 'Delhi', 'Bengaluru', '2026-09-18T06:00:00Z', '2026-09-18T08:30:00Z', 'ECONOMY', 'SAVER', 8000.00, 1440.00, 100.00, 9540.00, 'BOOKED', '2026-09-01T10:15:00Z', 0.00),
 (5005, 2001, 3, 'ZNPNR3', '6E', 'IndiGo', '6E-302', 'Mumbai', 'Delhi', '2026-09-07T12:00:00Z', '2026-09-07T14:10:00Z', 'ECONOMY', 'FLEX', 0.00, 0.00, 0.00, 0.00, 'CANCELLED', '2026-09-06T10:15:00Z', 0.00),
 (5006, 1003, 1, 'NWPNR3', '6E', 'IndiGo', '6E-210', 'Chennai', 'Bengaluru', '2026-10-12T03:30:00Z', '2026-10-12T04:35:00Z', 'ECONOMY', 'FLEX', 4500.00, 810.00, 100.00, 5410.00, 'BOOKED', '2026-10-01T10:15:00Z', 0.00);
INSERT INTO hotel_bookings(id, trip_id, traveller_id, hotel_name, city, check_in, check_out, nights, room_type, room_count, base_amount, taxes, total_amount, status, booked_at, refund_amount) VALUES
 (6002, 2001, 3, 'Delhi Central', 'Delhi', '2026-09-05', '2026-09-07', 2, 'STANDARD', 1, 4000.00, 720.00, 4720.00, 'BOOKED', '2026-08-20T10:20:00Z', 0.00),
 (6003, 2002, 4, 'Bengaluru Stay', 'Bengaluru', '2026-09-18', '2026-09-19', 1, 'STANDARD', 1, 3000.00, 540.00, 3540.00, 'BOOKED', '2026-09-01T10:20:00Z', 0.00);
INSERT INTO cab_bookings(id, trip_id, traveller_id, city, pickup_at, vehicle_type, distance_km, total_amount, status, booked_at) VALUES
 (7002, 2001, 3, 'Delhi', '2026-09-05T05:00:00Z', 'SEDAN', 12.00, 500.00, 'COMPLETED', '2026-08-20T10:25:00Z'),
 (7003, 2002, 4, 'Bengaluru', '2026-09-18T09:00:00Z', 'SEDAN', 10.00, 400.00, 'COMPLETED', '2026-09-01T10:25:00Z');

INSERT INTO invoices(id, account_id, invoice_number, invoice_date, trip_id) VALUES
 (8003, 2, 'INV-ZN-2001', '2026-09-10', 2001),
 (8004, 2, 'INV-ZN-2002', '2026-09-20', 2002);
INSERT INTO invoice_lines(id, invoice_id, booking_category, booking_id, taxable_amount, tax_amount, total_amount) VALUES
 (9005, 8003, 'FLIGHT', 5003, 10200.00, 1800.00, 12000.00),
 (9006, 8003, 'HOTEL', 6002, 4000.00, 720.00, 4720.00),
 (9007, 8003, 'CAB', 7002, 500.00, 0.00, 500.00),
 (9008, 8004, 'FLIGHT', 5004, 8100.00, 1440.00, 9540.00),
 (9009, 8004, 'HOTEL', 6003, 3000.00, 540.00, 3540.00),
 (9010, 8004, 'CAB', 7003, 400.00, 0.00, 400.00);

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
