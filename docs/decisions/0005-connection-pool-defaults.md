# ADR 0005: Conservative Hikari pool defaults

**Status:** Accepted

## Decision
Start with maximum pool 12, minimum idle 3, 30s connection wait, 10m idle timeout, 30m max lifetime and 5m keepalive. Cap report workers at four.

## Rationale
The pool must serve worker cursors and interactive API traffic concurrently, but must not overwhelm PostgreSQL. Four concurrent report workers plus API/poller operations fit beneath the cap. These are explicit local-demo defaults and should be tuned from measured connection budgets and DB query latency.
