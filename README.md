# Waypoint Report Builder Engine — manual report flow

A Java 21 / Spring Boot 3.4 / PostgreSQL implementation of report preview, asynchronous CSV/XLSX generation, saved templates, and daily schedules. Templates and schedules only insert a normal queued job. The same poller, cursor, and file writers produce the file.

## Run locally

Prerequisites: Docker Compose. From this directory:

```bash
docker compose up --build
```

The API is at `http://localhost:8080`. PostgreSQL listens on `localhost:5432`. Flyway creates the schema and loads a deterministic tiny demo dataset. Swagger UI: `http://localhost:8080/swagger-ui.html`; OpenAPI JSON: `http://localhost:8080/v3/api-docs`.

Stop the stack with `docker compose down`. Remove the local database volume too with `docker compose down -v`.

## Tests

```bash
./gradlew test
```

The unit tests run without Docker. `PostgreSqlIntegrationTest` uses Testcontainers and is automatically skipped when Docker is unavailable. Run it on a machine with Docker to verify migrations, entity mappings, the normalized reporting view and demo rows against real PostgreSQL.

## Demo users and token flow

Authentication is deliberately a stub, as permitted by the assignment. It issues a signed JWT for an enabled seed user based only on email. It does **not** verify a password, SSO session or client credentials. Never expose this endpoint or the checked-in local secret in production.

```bash
curl -s http://localhost:8080/oauth/token \
  -H 'Content-Type: application/json' \
  -d '{"email":"travel.admin@northwind.test"}'
```

Seed accounts:

| Email | Role | Account |
|---|---|---|
| `travel.admin@northwind.test` | `TRAVEL_ADMIN` | Northwind Systems |
| `finance@northwind.test` | `FINANCE` | Northwind Systems |
| `ops@waypoint.test` | `INTERNAL_OPS` | Waypoint (no client account) |

Pass the returned token as `Authorization: Bearer <accessToken>` to `/api/v1/**` endpoints. Client users are always scoped to their token account. Operations users must pass one or more existing `accountIds` in the request filters; this also allows operations to investigate historical data for suspended client accounts.

## Manual report flow

1. `GET /api/v1/reports/metadata` — discover report types, booking categories, columns and filters. Metadata omits contact/document columns for roles that cannot use them.
2. `POST /api/v1/reports/preview` — submit a report config; returns at most 50 rows.
3. `POST /api/v1/reports/jobs` — submit the same config plus `format` (`CSV` or `XLSX`). Returns `202 Accepted` and a job ID.
4. `GET /api/v1/reports/jobs/{jobId}` — poll status (`QUEUED`, `RUNNING`, `COMPLETED`, `FAILED`, `CANCEL_REQUESTED`, `CANCELLED`).
5. `GET /api/v1/reports/jobs/{jobId}/download` — stream the completed file before expiry.
6. `DELETE /api/v1/reports/jobs/{jobId}` — cancel queued/running work. The job/audit record is retained; this endpoint does not hard-delete a job.

There is intentionally no recent-job listing endpoint in this slice. Job ownership and status/download APIs are implemented; a paged history endpoint can be added when the UI flow is introduced.

### Example report request

```json
{
  "reportType": "BOOKING_WISE",
  "bookingCategories": ["FLIGHT", "HOTEL", "CAB"],
  "columns": [
    {"columnId": "trip_code"},
    {"columnId": "booking_category"},
    {"columnId": "employee_name", "header": "Traveller"},
    {"columnId": "booking_date"},
    {"columnId": "travel_date"},
    {"columnId": "supplier"},
    {"columnId": "total_amount"},
    {"columnId": "invoice_number"}
  ],
  "filters": {
    "dateBasis": "BOOKING_DATE",
    "fromDate": "2026-06-01",
    "toDate": "2026-08-31"
  },
  "sort": {"columnId": "booking_date", "direction": "ASC"}
}
```

Preview:

```bash
curl -X POST http://localhost:8080/api/v1/reports/preview \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data @samples/booking-wise-request.json
```

Queue CSV (wrap the report JSON in `report` and add `format`):

```bash
jq -n --slurpfile r samples/booking-wise-request.json '{report:$r[0],format:"CSV"}' > /tmp/job.json
curl -X POST http://localhost:8080/api/v1/reports/jobs \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data @/tmp/job.json
```

### Role/column permissions

`TRAVEL_ADMIN` and `INTERNAL_OPS` may request employee email, phone and passport number. `FINANCE` cannot. These columns are hidden from their metadata and are also rejected with `403` when explicitly sent in a request body. Metadata filtering is a usability measure, not the security boundary. Authorization is revalidated in the service layer for both preview and job execution, immediately before the query is built. JWT authentication also checks the current active user, role and account assignment against PostgreSQL, so a disabled user or changed role invalidates an older token.

The JWT filter authenticates the caller before the controller. The controller binds the request DTO. The request-security service then validates requested columns, account scope, category compatibility, dates, filters and sorting before any SQL executes. This avoids putting business/security logic in HTTP controllers and prevents bypass through another entry point (including future template/schedule entry points).

## Database relationships

- `accounts` 1—many `departments`, `cost_centres`, `employees`, `trips`, `app_users`, and `invoices`.
- `departments` / `cost_centres` 1—many `employees`; employee department/cost-centre references are nullable to preserve historical employees without them.
- `employees` 1—many `trips` as requester/approver. `trip_travellers` is the many-to-many junction between trips and employees.
- `trips` 1—many each of `flight_bookings`, `hotel_bookings`, and `cab_bookings`; each booking references one traveller employee. Flight reschedules keep the original booking and link through `rescheduled_from_id`.
- `invoices` 1—many `invoice_lines`. `invoice_lines.booking_category + booking_id` is a documented polymorphic booking reference because bookings live in three category-specific tables.
- `app_users` maps a signed-in identity to one client account or, for `INTERNAL_OPS`, no client account.
- `report_jobs` references the creating `app_users` row and stores the immutable request JSON, status, result metadata, and generated file path. File expiration does not erase the job record.

The `reporting_booking_rows` SQL view normalizes the three booking tables to one row per booking using `UNION ALL`. Invoice references are pre-aggregated before joining so invoice lines cannot multiply booking/spend rows. Trip-wise and employee-wise queries aggregate this normalized grain before projecting a row per trip/employee.

The source stores instants in UTC. The view's `booking_date` and `travel_date` are the UTC calendar day of those instants. Every report converts `booked_at` and `travel_instant` with `AT TIME ZONE` into the requested zone, and a blank zone is `Asia/Kolkata`. Hotel check-in and trip start/end are calendar dates and are not shifted. Exact money fields remain PostgreSQL `NUMERIC(14,2)`; CSV uses decimal text and XLSX writes money as text to avoid introducing binary floating-point rounding.

## Concurrency, memory and database settings

- The API thread only validates, persists a job and returns. A scheduled poller claims queued rows with `FOR UPDATE SKIP LOCKED`; multiple app instances can claim disjoint jobs.
- A bounded worker pool (2 core / 4 max threads, queue capacity 20) runs exports. Rejected tasks are safely returned to the database queue; exports never fall back to the caller thread. Workers renew DB leases while streaming, cancellation can signal active JDBC statements after the cancel transaction commits, and attempt-scoped file names plus attempt checks fence off stale workers after lease recovery.
- The export query uses a forward-only JDBC cursor with fetch size 1,000; it does not materialize 500k rows in a `List`. CSV writes row-by-row. XLSX uses Apache POI `SXSSFWorkbook` with a 100-row window and compressed temp files.
- Per-user active jobs are capped at 2. Concurrent submissions serialize on the corresponding `app_users` row before checking this cap.
- A per-user token bucket permits a burst of 60 API requests and refills 1 token/second. It is stored in Caffeine's thread-safe bounded cache. `@Cacheable` is intentionally not used: caching method results does not provide atomic quota consumption. This in-memory limiter is per application instance; multi-instance production deployments should move the bucket to Redis or a shared rate-limit service.
- Hikari defaults: max pool 12, minimum idle 3, connection timeout 30s, idle timeout 10m, max lifetime 30m, keepalive 5m. Four report workers plus API/poller activity fit below the pool cap. Tune these from measured DB connection limits and query latency, not heap size.
- App container runs with `-Xms128m -Xmx512m` and G1GC. The large-profile 500,000+ row benchmark has **not yet been run**; do not present it as measured evidence.
- Files expire after 7 days. Hourly cleanup deletes expired file bytes but retains the job/audit metadata. Cancellation is cooperative and checked between fetch batches.

## How to add a column

1. Add a safely derived field to `reporting_booking_rows` in a new Flyway migration (do not edit an already-applied migration once shared).
2. Add a `ReportColumn` entry to `ReportColumnRegistry`, including a trusted SQL expression for each report grain, data type, category set, sortable flag and role allowlist.
3. Add a registry/security/query-builder test. If the value is sensitive, test that unauthorized roles neither see it in metadata nor can request it directly.

Never accept a SQL expression, table name, order direction or arbitrary filter key from the client. Client `columnId` values resolve only through the registry; filter values are bound parameters.

## How to add a report type

1. Add a `ReportType` enum value.
2. Add its grain/group key and safe per-column expressions to the registry.
3. Extend query building/validation for any type-specific constraints, and document whether one row represents a trip, employee, booking or another entity.
4. Add integration tests proving row grain, category combinations and spend reconciliation. Add the new type to metadata automatically through the registry.

## Assumptions and known limitations

- Manual preview, submission, status, cancellation, download, saved templates, and daily schedules are implemented. Recent-job listing, grouping beyond the three report types, and dedicated summary report types are not.
- The checked-in Flyway demo data is deliberately tiny (one account, two employees, two trips, and four bookings) to keep local setup fast. It is not the assignment's required five-account small profile or 500k-flight large profile; a reproducible profile generator is the next data task.
- `reporting_booking_rows` excludes trips/employees with no bookings. For a report requiring zero-booking trips/employees, add a separate grain-aware query definition.
- Trip-wise employee/category/detail columns are aggregated as comma-separated distinct values; financial values are summed once per normalized booking row.
- Rate limiting is process-local. The PostgreSQL queue claim is multi-instance-safe, but file output is local to each app instance. For multi-instance production deployment use shared object storage (e.g. S3) and a distributed limiter.
- The token issuer is a demo-only email-to-JWT stub. There is no password authentication or real OAuth grant.
- XLSX streams rows but Excel's sheet row cap is 1,048,576; split large exports into multiple sheets or use CSV for larger than that.

## What I would do with one more week

Build deterministic `small` and `large` data profiles and verify the 500k+ booking export under `-Xmx512m`; add a load test with concurrent exports while health/metadata/preview endpoints remain responsive; complete recent-job pagination and audit views; add reconciled department/cost-centre/route summaries and aggregation syntax; then move report files and rate-limit state to shared infrastructure. Templates and daily schedules already create the same queued job.

## Project layout

- `entity/`, `repository/`: persistence model and job/user repositories.
- `registry/`: metadata-driven report column contract and trusted SQL expressions.
- `service/`: request security, query building, preview, rate limiter, job lifecycle and export.
- `worker/`: PostgreSQL job claiming, bounded dispatch, worker execution and expiry cleanup.
- `auth/`, `config/`, `api/`: stub JWT, HTTP/security/OpenAPI configuration and controllers.
- `src/main/resources/db/migration/`: versioned schema, reporting view and demo data.
- `docs/decisions/`: short architecture decision records.
- `docs/ai-usage.md`: AI/tool usage record and items to personalize before submission.
- `samples/`: request/output fixtures for the seed dataset.
