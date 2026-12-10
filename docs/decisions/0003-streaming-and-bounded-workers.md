# ADR 0003: Stream exports on bounded worker threads

**Status:** Accepted

## Decision
Persist a job, then let a scheduled poller claim rows with PostgreSQL `FOR UPDATE SKIP LOCKED`. Dispatch them to a bounded worker pool. Use forward-only JDBC with a fetch size and stream CSV rows. Use Apache POI `SXSSFWorkbook` for a bounded in-memory XLSX window.

## Consequences
- The request thread is not occupied by large report generation.
- Multiple app instances can safely claim different jobs from PostgreSQL.
- A bounded queue protects memory and API latency under bursts.
- The 500k-row / 512 MB requirement must still be proven with the assignment's large data profile and a measured run; this scaffold alone is not benchmark evidence.
