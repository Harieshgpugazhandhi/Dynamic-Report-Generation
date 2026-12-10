# ADR 0007: Lease recovery and attempt-fenced report output

**Status:** Accepted

## Decision

Workers claim jobs using PostgreSQL `FOR UPDATE SKIP LOCKED`, increment an attempt number and receive a renewable lease. The worker refreshes the lease while streaming. A recovery task requeues jobs whose lease expired, and fails them after the configured retry threshold. Each attempt writes to a unique output path (`job-id-attempt.ext`); completion/failure handlers check the attempt number and current state before updating the job.

## Consequences

- Multiple application instances can claim different jobs without a global in-memory queue lock.
- A worker that resumes after its lease expired cannot overwrite a newer worker's artifact or terminal status.
- Local output files remain instance-local. Multi-instance deployment still needs shared object storage and a cleanup strategy for artifacts left by a process killed during its final retry.
