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

## End-to-end flow

All paths validate the report config, enforce role/column rules, then either return preview rows or enqueue a job. A background poller claims jobs, streams results to a file, and exposes status + download.

```mermaid
flowchart TB
    subgraph auth [Auth]
        T[POST /oauth/token]
    end

    subgraph discover [Discover]
        M[GET /api/v1/reports/metadata]
    end

    subgraph manual [Manual report]
        P[POST /api/v1/reports/preview\nup to 50 rows]
        J[POST /api/v1/reports/jobs\nCSV or XLSX → job id]
    end

    subgraph template [Templates]
        TC[CRUD /api/v1/reports/templates]
        TR[POST /api/v1/reports/templates/{id}/run\noptional format override]
    end

    subgraph schedule [Schedules]
        SC[CRUD /api/v1/reports/schedules]
        SP[Poller fires due schedules\nat triggerTime + timeZone]
    end

    subgraph pipeline [Shared export pipeline]
        Q[(report_jobs QUEUED)]
        W[Worker: cursor export → file]
        S[GET /jobs/{id} status]
        D[GET /jobs/{id}/download]
        X[DELETE /jobs/{id} cancel]
    end

    T --> M
    M --> P
    M --> J
    M --> TC
    TC --> TR
    TC --> SC
    SC --> SP
    TR --> Q
    SP --> Q
    J --> Q
    Q --> W
    W --> S
    S --> D
    S --> X
```

### Manual APIs

| Step | Endpoint | Purpose |
|------|----------|---------|
| 1 | `GET /api/v1/reports/metadata` | Report types, columns, filters (role-aware) |
| 2 | `POST /api/v1/reports/preview` | Validate config; sample rows |
| 3 | `POST /api/v1/reports/jobs` | Queue export (`format`: `CSV` or `XLSX`) |
| 4 | `GET /api/v1/reports/jobs/{jobId}` | Poll status |
| 5 | `GET /api/v1/reports/jobs/{jobId}/download` | Download file |
| 6 | `DELETE /api/v1/reports/jobs/{jobId}` | Cancel queued/running job |

Job statuses: `QUEUED`, `RUNNING`, `COMPLETED`, `FAILED`, `CANCEL_REQUESTED`, `CANCELLED`.

### Templates

Org-scoped saved report definitions. Create/list/update/delete under `/api/v1/reports/templates`. Run with `POST /api/v1/reports/templates/{id}/run` (body may set `format`, `currency`, `reportType` overrides). Creates a job owned by the caller.

### Schedules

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

Preview:

```bash
curl -X POST http://localhost:8080/api/v1/reports/preview \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data @samples/booking-wise-request.json
```

Queue CSV:

```bash
jq -n --slurpfile r samples/booking-wise-request.json '{report:$r[0],format:"CSV"}' > /tmp/job.json
curl -X POST http://localhost:8080/api/v1/reports/jobs \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data @/tmp/job.json
```

## Role and column permissions

`TRAVEL_ADMIN` and `INTERNAL_OPS` may use employee email, phone, and passport columns. `FINANCE` cannot; those columns are omitted from metadata and rejected with `403` if requested explicitly. Authorization is enforced in the service layer before SQL runs (preview, jobs, template run, and schedule fire).