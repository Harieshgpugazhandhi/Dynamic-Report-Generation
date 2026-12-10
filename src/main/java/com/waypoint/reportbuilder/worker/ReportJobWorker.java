package com.waypoint.reportbuilder.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.auth.AuthService;
import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.entity.ReportJob;
import com.waypoint.reportbuilder.repository.ReportJobRepository;
import com.waypoint.reportbuilder.service.*;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ReportJobWorker {
    private final ReportJobRepository jobs;
    private final AuthService authService;
    private final ObjectMapper mapper;
    private final ReportRequestSecurityService requestSecurity;
    private final ReportQueryBuilder queryBuilder;
    private final ReportExportService exporter;
    private final int retentionDays;
    private final MeterRegistry metrics;
    private final Path storageDirectory;

    public ReportJobWorker(ReportJobRepository jobs, AuthService authService, ObjectMapper mapper,
            ReportRequestSecurityService requestSecurity, ReportQueryBuilder queryBuilder, ReportExportService exporter,
            MeterRegistry metrics, @Value("${app.reports.storage-dir:./var/reports}") String storageDirectory,
            @Value("${app.reports.file-retention-days:7}") int retentionDays) {
        this.jobs = jobs;
        this.authService = authService;
        this.mapper = mapper;
        this.requestSecurity = requestSecurity;
        this.queryBuilder = queryBuilder;
        this.exporter = exporter;
        this.retentionDays = retentionDays;
        this.metrics = metrics;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
    }

    public void process(UUID jobId) {
        long startedNanos = System.nanoTime();
        int attemptNumber = 0;
        try {
            ReportJob initial = jobs.findById(jobId).orElse(null);
            if (initial == null)
                return;
            attemptNumber = initial.getAttemptCount();
            if ("CANCEL_REQUESTED".equals(initial.getStatus())) {
                markCancelled(jobId, attemptNumber, startedNanos);
                return;
            }
            if (!"RUNNING".equals(initial.getStatus()))
                return;
            ReportRequest request = mapper.treeToValue(initial.getRequestJson(), ReportRequest.class);
            log.info("report_job_started jobId={} userId={} attempt={} reportType={} format={}", jobId,
                    initial.getCreatedByUserId(), attemptNumber, request.reportType(), initial.getFileFormat());
            AppPrincipal principal = new AppPrincipal(initial.getCreatedByUserId(), initial.getAccountId(),
                    UserRole.valueOf(initial.getCreatedByRole()), null);
            authService.assertCurrentIdentity(principal); // Also honour role/account changes made after queuing.
            var validated = requestSecurity.validate(request, principal); // Re-authorize immediately before executing
                                                                          // SQL.
            BuiltReportQuery built = queryBuilder.build(validated, null);
            ReportExportService.ExportResult output = exporter.export(jobId, attemptNumber, built,
                    ReportFormat.valueOf(initial.getFileFormat()));

            // Re-check status and attempt number: a recovered lease may already belong to a
            // newer worker.
            ReportJob current = jobs.findById(jobId).orElse(null);
            long elapsed = (System.nanoTime() - startedNanos) / 1_000_000;
            if (current == null || current.getAttemptCount() != attemptNumber) {
                Files.deleteIfExists(output.path());
                log.warn("report_worker_stale_attempt jobId={} attempt={}", jobId, attemptNumber);
                return;
            }
            if ("CANCEL_REQUESTED".equals(current.getStatus())) {
                Files.deleteIfExists(output.path());
                current.setStatus("CANCELLED");
                current.setWorkerLeaseUntil(null);
                current.setCompletedAt(Instant.now());
                current.setDurationMs(elapsed);
                jobs.save(current);
                log.info("report_job_cancelled jobId={} rowCount={} durationMs={}", jobId, output.rowCount(), elapsed);
                return;
            }
            if (!"RUNNING".equals(current.getStatus())) {
                Files.deleteIfExists(output.path());
                log.warn("report_worker_state_changed jobId={} attempt={} status={}", jobId, attemptNumber,
                        current.getStatus());
                return;
            }
            current.setStatus("COMPLETED");
            current.setFilePath(output.path().toString());
            current.setWorkerLeaseUntil(null);
            current.setRowCount(output.rowCount());
            current.setCompletedAt(Instant.now());
            current.setFileExpiresAt(Instant.now().plus(Duration.ofDays(retentionDays)));
            current.setDurationMs(elapsed);
            current.setErrorCode(null);
            current.setErrorDetail(null);
            jobs.save(current);
            Timer.builder("report.jobs.duration").tag("outcome", "completed").register(metrics)
                    .record(Duration.ofMillis(elapsed));
            DistributionSummary.builder("report.jobs.rows").tag("outcome", "completed").register(metrics)
                    .record(output.rowCount());
            log.info("report_job_completed jobId={} rowCount={} format={} durationMs={}", jobId, output.rowCount(),
                    current.getFileFormat(), elapsed);
        } catch (ReportCancelledException cancelled) {
            markCancelled(jobId, attemptNumber, startedNanos);
        } catch (Exception error) {
            markFailed(jobId, attemptNumber, startedNanos, error);
        }
    }

    private void markCancelled(UUID id, int attemptNumber, long startedNanos) {
        jobs.findById(id).ifPresent(job -> {
            if (job.getAttemptCount() != attemptNumber)
                return; // An expired lease was claimed by a newer worker.
            try {
                Files.deleteIfExists(attemptFile(id, attemptNumber, job.getFileFormat()));
            } catch (Exception ignored) {
                log.warn("report_partial_file_cleanup_failed jobId={} attempt={}", id, attemptNumber);
            }
            if ("CANCEL_REQUESTED".equals(job.getStatus())) {
                job.setStatus("CANCELLED");
                job.setWorkerLeaseUntil(null);
                job.setCompletedAt(Instant.now());
                job.setDurationMs((System.nanoTime() - startedNanos) / 1_000_000);
                jobs.save(job);
            }
        });
        Timer.builder("report.jobs.duration").tag("outcome", "cancelled").register(metrics)
                .record(Duration.ofNanos(Math.max(0, System.nanoTime() - startedNanos)));
        log.info("report_job_cancelled jobId={} attempt={}", id, attemptNumber);
    }

    private void markFailed(UUID id, int attemptNumber, long startedNanos, Exception error) {
        final boolean[] cancelled = {false};
        final boolean[] handled = {false};
        jobs.findById(id).ifPresent(job -> {
            // Each attempt has its own path. Remove this attempt's partial file after
            // recovery,
            // but never delete an artifact that the database already marks as the completed
            // result.
            Path thisAttempt = attemptFile(id, attemptNumber, job.getFileFormat());
            boolean isPublishedFile = "COMPLETED".equals(job.getStatus()) && job.getFilePath() != null
                    && thisAttempt.equals(Paths.get(job.getFilePath()).toAbsolutePath().normalize());
            if (!isPublishedFile) {
                try {
                    Files.deleteIfExists(thisAttempt);
                } catch (Exception ignored) {
                    log.warn("report_partial_file_cleanup_failed jobId={} attempt={}", id, attemptNumber);
                }
            }
            if (job.getAttemptCount() != attemptNumber
                    || !java.util.Set.of("RUNNING", "CANCEL_REQUESTED").contains(job.getStatus()))
                return; // A recovered job is now owned by another worker; do not change its state.
            handled[0] = true;
            if ("CANCEL_REQUESTED".equals(job.getStatus())) {
                job.setStatus("CANCELLED");
                cancelled[0] = true;
            } else
                job.setStatus("FAILED");
            job.setWorkerLeaseUntil(null);
            job.setCompletedAt(Instant.now());
            job.setDurationMs((System.nanoTime() - startedNanos) / 1_000_000);
            // Do not persist exception messages or SQL/parameter values; they may contain
            // data.
            job.setErrorCode(cancelled[0] ? null : "REPORT_GENERATION_FAILED");
            job.setErrorDetail(
                    cancelled[0] ? null : "Report generation failed. Check application logs using the job ID.");
            jobs.save(job);
        });
        if (!handled[0]) {
            log.warn("report_worker_stale_failure_ignored jobId={} attempt={}", id, attemptNumber);
            return;
        }
        String outcome = cancelled[0] ? "cancelled" : "failed";
        Timer.builder("report.jobs.duration").tag("outcome", outcome).register(metrics)
                .record(Duration.ofNanos(Math.max(0, System.nanoTime() - startedNanos)));
        // Exception messages/SQL details are intentionally omitted because they may
        // include report
        // values.
        if (cancelled[0])
            log.info("report_job_cancelled jobId={} duringFailureHandling=true", id);
        else {
            Throwable root = error;
            while (root.getCause() != null && root.getCause() != root)
                root = root.getCause();
            log.error("report_job_failed jobId={} attempt={} errorType={} rootCauseType={}", id, attemptNumber,
                    error.getClass().getSimpleName(), root.getClass().getSimpleName());
        }
    }

    private Path attemptFile(UUID id, int attemptNumber, String fileFormat) {
        String extension = "CSV".equals(fileFormat) ? ".csv" : ".xlsx";
        return storageDirectory.resolve(id + "-" + attemptNumber + extension).normalize();
    }
}
