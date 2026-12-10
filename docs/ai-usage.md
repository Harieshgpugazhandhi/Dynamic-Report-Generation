# AI and tool usage record

This project scaffold was developed with ChatGPT (GPT-6) as an AI coding assistant in the conversation with the developer. No MCP server, external coding agent or paid service was configured in this work session. The developer should update this file to reflect any additional tools or edits made locally before submitting the assignment.

## Tools and setup

- ChatGPT was used for architecture discussion, code scaffolding, SQL/query review, documentation drafts and test scaffolding.
- No connected GitHub, database or filesystem MCP server was used. Files were generated in the local project workspace.
- Spring Boot, PostgreSQL, Flyway, Caffeine, Apache POI, springdoc and Testcontainers are declared open-source dependencies.

## Prompts that materially shaped the implementation

1. Implement only the manual report flow first, leaving templates and schedules for a later slice.
2. Create the database entities and relationships, controllers, services, repositories, report column registry, JWT stub token API and per-user rate limiting.
3. Validate sensitive columns against caller role and token-derived account scope; decide where this validation belongs.
4. Design asynchronous report execution for large result sets with concurrency, a 512 MB heap target, connection-pool settings and cancellation.
5. Add detailed privacy-safe logs, Swagger/OpenAPI, automated tests, PostgreSQL integration tests, README, decision records, AI-usage documentation and CSV/XLSX samples.

## Candidate-design weaknesses caught during review

1. `@Cacheable` was not accepted as a rate limiter. It caches method return values; it does not atomically consume quota. It was replaced by a Caffeine-backed token bucket with synchronized consumption.
2. Hiding sensitive columns only in metadata would be bypassable by a caller sending column IDs directly. The same permission check is now executed in the service layer for both preview and job execution.
3. HTTP security context is request-thread scoped and is not automatically available on worker threads. The job persists the creator ID, role, account scope and immutable request snapshot; the worker reconstructs and revalidates this context instead of relying on inherited thread state.
4. A worker lease can expire while a slow export is still unwinding. Attempt-scoped output files and database attempt checks prevent an older worker from overwriting a newer result; rejected local dispatches are returned to the queue without consuming a retry. Cancellation also signals tracked JDBC statements after the cancellation status commits.

The developer should add any additional bugs, omissions or incorrect suggestions encountered during local build/test and document how each was identified and corrected.

## Code deliberately requiring developer review

The generated implementation was reviewed against the assignment for the normalized reporting view's row grain, invoice fan-out, tenant-qualified joins, the role matrix, request validation before SQL construction, bounded queue/lease recovery, attempt-fenced files, active-statement cancellation, and download path containment. Those are the highest-risk areas because a subtle error can cause incorrect financial totals, cross-account disclosure or concurrent job corruption. The developer must personally review and be prepared to explain every entity relationship, SQL expression, transaction boundary, worker behavior, fetch-size behavior, Hikari sizing and test. In particular, execute the Testcontainers integration suite and the 500k-row large-profile benchmark before claiming those requirements are verified. Record any manual edits and why they were necessary after doing them locally.

## Time split

Fill in the actual time split before submission; do not report a fabricated estimate:

- Prompting / architecture: `<developer to fill>`
- Reviewing generated code: `<developer to fill>`
- Debugging / testing: `<developer to fill>`
- Writing code manually: `<developer to fill>`
