# ADR 0002: Revalidate authorization after DTO binding and before SQL

**Status:** Accepted

## Decision
The JWT filter authenticates the caller before the controller and checks that the database user is still active with the same role and account scope. The controller binds and Bean-Validates the request DTO. A shared `ReportRequestSecurityService` then resolves requested columns from the server-side registry, checks role permissions, category compatibility, tenant/account scope, filter values and sortability before a query can be built. The same service is invoked again by the async worker, which also rechecks that the persisted creator identity is still current.

## Consequences
- Metadata can hide unavailable columns for a better UI, but it is not trusted as an authorization boundary.
- Explicitly submitted sensitive fields return 403 even when a client skips metadata.
- Security rules are reusable by future template/schedule endpoints.
