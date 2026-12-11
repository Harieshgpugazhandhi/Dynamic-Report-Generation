-- Second travel admin on Northwind, so a colleague can be checked against another user's report job.
INSERT INTO app_users(id, account_id, employee_id, email, role, is_active)
VALUES (5, 1, NULL, 'travel.admin2@northwind.test', 'TRAVEL_ADMIN', TRUE);
SELECT setval(pg_get_serial_sequence('app_users','id'), (SELECT MAX(id) FROM app_users));
