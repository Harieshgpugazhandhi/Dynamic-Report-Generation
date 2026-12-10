# ADR 0004: Caffeine token bucket instead of @Cacheable

**Status:** Accepted

## Decision
Use a Caffeine cache keyed by authenticated user ID to store thread-safe token bucket state. Consume tokens atomically under a per-bucket lock. `@Cacheable` is not used because it caches return values and does not provide atomic counter/quota semantics.

## Consequences
- Bounded memory and automatic idle-user eviction.
- Fast per-process rate checks with no DB round-trip.
- Limits are per process; multi-instance deployments need a shared Redis/Bucket4j or gateway limiter.
