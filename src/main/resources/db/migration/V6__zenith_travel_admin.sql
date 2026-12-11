-- Travel admin on Zenith Analytics (account 2), separate from Northwind travel admins.
INSERT INTO app_users(id, account_id, employee_id, email, role, is_active)
VALUES (6, 2, NULL, 'travel.admin@zenith.test', 'TRAVEL_ADMIN', TRUE);
SELECT setval(pg_get_serial_sequence('app_users','id'), (SELECT MAX(id) FROM app_users));