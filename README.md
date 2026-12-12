# Waypoint Report Builder Engine

Java 21 / Spring Boot 3.4 / PostgreSQL service for dynamic travel reports: metadata, preview, async CSV/XLSX export, saved templates, and daily schedules. Templates and schedules enqueue the same `report_jobs` pipeline used by manual submission.

## Run locally

Prerequisites: Docker Compose.

```bash
docker compose up --build
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI: `http://localhost:8080/v3/api-docs`

Stop: `docker compose down` (add `-v` to drop the database volume).

## Tests

```bash
./gradlew test
```

Unit tests run without Docker. `PostgreSqlIntegrationTest` uses Testcontainers and is skipped when Docker is unavailable.

## Authentication (demo)

Issues a JWT from email only (assignment stub — no password). Do not use this pattern in production.

```bash
curl -s http://localhost:8080/oauth/token \
  -H 'Content-Type: application/json' \
  -d '{"email":"travel.admin@northwind.test"}'
```

| Email | Role | Account |
|---|---|---|
| `travel.admin@northwind.test` | `TRAVEL_ADMIN` | Northwind Systems |
| `finance@northwind.test` | `FINANCE` | Northwind Systems |
| `ops@waypoint.test` | `INTERNAL_OPS` | Waypoint (no client account) |

Use `Authorization: Bearer <accessToken>` on `/api/v1/**`. Client roles are scoped to their account. `INTERNAL_OPS` must include `accountIds` in filters.

## Manual report APIs

| Step | Endpoint | Purpose |
|------|----------|---------|
| 1 | `GET /api/v1/reports/metadata` | Report types, columns, filters (role-aware) |
| 2 | `POST /api/v1/reports/preview` | Validate config; sample rows |
| 3 | `POST /api/v1/reports/jobs` | Queue export (`format`: `CSV` or `XLSX`) |
| 4 | `GET /api/v1/reports/jobs/{jobId}` | Poll status |
| 5 | `GET /api/v1/reports/jobs/{jobId}/download` | Download file |
| 6 | `DELETE /api/v1/reports/jobs/{jobId}` | Cancel queued/running job |

Job statuses: `QUEUED`, `RUNNING`, `COMPLETED`, `FAILED`, `CANCEL_REQUESTED`, `CANCELLED`.

## Templates

Org-scoped saved report definitions. Create/list/update/delete under `/api/v1/reports/templates`. Run with `POST /api/v1/reports/templates/{id}/run` (uses the template’s saved `format` and report config). Returns a `jobId` in the response for status/download. Creates a job owned by the caller.

## Schedules

Org-scoped daily runs for a `templateId`: `/api/v1/reports/schedules`. A poller fires due schedules, merges schedule fields (`format`, `currency`, optional `reportType`) into that template, and enqueues one job. Use `GET /api/v1/reports/schedules/{id}` to read `lastJobId` after a run.

## Example report request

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

**Preview** (same JSON body, up to 50 rows in the response):

```bash
curl -X POST http://localhost:8080/api/v1/reports/preview \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data @samples/booking-wise-request.json
```

**Export (CSV or XLSX)** — wrap that report in `{ "report": { ... }, "format": "CSV" }` or `"XLSX"` and `POST /api/v1/reports/jobs` (or run a saved template). The response includes a **`jobId`**.

1. Poll **`GET /api/v1/reports/jobs/{jobId}`** until `status` is `COMPLETED` (check `rowCount` and `downloadExpiresAt` on the same payload).
2. Download with **`GET /api/v1/reports/jobs/{jobId}/download`** (same Bearer token; only the user who created the job can access it).

```bash
curl -L -o report.csv \
  -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/api/v1/reports/jobs/<jobId>/download
```

The download URL is an authenticated API route, not a public link. The response is streamed as an attachment named `report-<jobId>.csv` or `.xlsx`.

**Where files are stored:** the worker writes under **`app.reports.storage-dir`** (default `./var/reports`, env `REPORT_STORAGE_DIR`). Each file is **`{jobId}-{attempt}.csv`** or **`.xlsx`**. With Docker Compose, the app container uses **`/app/var/reports`** on the `report_files` volume so exports survive restarts. File bytes are removed after **`file-retention-days`** (default 7); the job row and metadata remain, and download returns **410 Gone** after expiry.

## Role and column permissions

`TRAVEL_ADMIN` and `INTERNAL_OPS` may use employee email, phone, and passport columns. `FINANCE` cannot; those columns are omitted from metadata and rejected with `403` if requested explicitly. Authorization is enforced in the service layer before SQL runs (preview, jobs, template run, and schedule fire).