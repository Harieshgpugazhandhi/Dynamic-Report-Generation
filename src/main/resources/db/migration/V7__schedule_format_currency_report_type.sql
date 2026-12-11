ALTER TABLE report_schedules
    ADD COLUMN file_format VARCHAR(10) NOT NULL DEFAULT 'CSV',
    ADD COLUMN currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    ADD COLUMN report_type VARCHAR(30);
ALTER TABLE report_schedules
    ADD CONSTRAINT ck_report_schedules_format CHECK (file_format IN ('CSV', 'XLSX')),
    ADD CONSTRAINT ck_report_schedules_report_type CHECK (report_type IS NULL OR report_type IN (
        'TRIP_WISE', 'EMPLOYEE_WISE', 'BOOKING_WISE'));