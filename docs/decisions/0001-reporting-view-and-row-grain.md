# ADR 0001: Normalize bookings through a PostgreSQL reporting view

**Status:** Accepted

## Decision
Create `reporting_booking_rows` with `UNION ALL` across flights, hotels and cabs. Its grain is one row per booking. Pre-aggregate invoice numbers by `(booking_category, booking_id)` before joining so one booking cannot fan out because it has multiple invoice lines. Build trip-wise and employee-wise projections by grouping this normalized view by `trip_id` / `employee_id`.

## Consequences
- One filter/query pipeline handles any combination of booking categories.
- Financial totals are computed from booking rows once, before any many-to-many traveller or invoice joins.
- Trips/employees without bookings are not present in this view; a separate definition is needed if those become a requirement.
- Category-specific fields are nullable outside their category.
