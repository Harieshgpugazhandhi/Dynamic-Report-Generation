package com.waypoint.reportbuilder.worker;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ReportJobClaimer {
    private final NamedParameterJdbcTemplate jdbc;
    private final int workerLeaseMinutes;
    private final int maxAttempts;

    public ReportJobClaimer(NamedParameterJdbcTemplate jdbc,
            @Value("${app.jobs.worker-lease-minutes:30}") int workerLeaseMinutes,
            @Value("${app.jobs.max-attempts:3}") int maxAttempts) {
        this.jdbc = jdbc;
        // A 30-minute lease tolerates ordinary JVM pauses; a streaming worker renews it
        // between fetch
        // batches.
        this.workerLeaseMinutes = workerLeaseMinutes;
        this.maxAttempts = maxAttempts;
    }

    /**
     * SKIP LOCKED lets multiple application instances safely claim different jobs.
     */
    @Transactional
    public List<UUID> claimNextBatch(int claimBatchSize) {
        // Use JDBC for PostgreSQL UPDATE ... RETURNING so returned UUIDs are handled as
        // a result set.
        return jdbc.queryForList("""
                WITH picked AS (
                    SELECT id FROM report_jobs WHERE status = 'QUEUED'
                    ORDER BY created_at ASC
                    LIMIT :batchSize
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE report_jobs j
                   SET status = 'RUNNING', started_at = COALESCE(started_at, now()),
                       worker_lease_until = now() + (:leaseMinutes * interval '1 minute'),
                       attempt_count = attempt_count + 1, version = version + 1
                  FROM picked
                 WHERE j.id = picked.id
                RETURNING j.id
                """, Map.of("batchSize", claimBatchSize, "leaseMinutes", workerLeaseMinutes), UUID.class);
    }

    /**
     * Return a claimed row to the queue when local executor shutdown/saturation rejects dispatch.
     */
    @Transactional
    public void releaseClaim(UUID jobId) {
        jdbc.update("""
                UPDATE report_jobs
                   SET status = 'QUEUED', worker_lease_until = NULL,
                       attempt_count = GREATEST(attempt_count - 1, 0), version = version + 1
                 WHERE id = :jobId AND status = 'RUNNING'
                """, Map.of("jobId", jobId));
    }

    @Transactional
    public void recoverExpiredLeases() {
        jdbc.update(
                """
                        UPDATE report_jobs
                           SET status = CASE WHEN status = 'CANCEL_REQUESTED' THEN 'CANCELLED'
                                             WHEN attempt_count >= :maxAttempts THEN 'FAILED' ELSE 'QUEUED' END,
                               completed_at = CASE WHEN status = 'CANCEL_REQUESTED' OR attempt_count >= :maxAttempts THEN now() ELSE NULL END,
                               worker_lease_until = NULL,
                               error_code = CASE WHEN status = 'CANCEL_REQUESTED' THEN error_code
                                                 WHEN attempt_count >= :maxAttempts THEN 'WORKER_LEASE_EXPIRED' ELSE error_code END,
                               error_detail = CASE WHEN status = 'CANCEL_REQUESTED' THEN error_detail
                                                   WHEN attempt_count >= :maxAttempts THEN 'Worker lease expired after retry limit' ELSE error_detail END,
                               version = version + 1
                         WHERE status IN ('RUNNING','CANCEL_REQUESTED')
                           AND worker_lease_until IS NOT NULL AND worker_lease_until < now()
                        """,
                Map.of("maxAttempts", maxAttempts));
    }
}
