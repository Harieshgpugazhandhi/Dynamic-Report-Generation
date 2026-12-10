# ADR 0006: Deliver manual generation before templates and schedules

**Status:** Accepted

## Decision
Implement metadata, preview, report jobs, status, cancellation and download first. Templates and schedules will later persist or snapshot `ReportRequest` and create normal report jobs through the same service.

## Consequences
- No duplicated export/validation path for future flows.
- Recent report listing and template/schedule endpoints are not included in this implementation slice.
