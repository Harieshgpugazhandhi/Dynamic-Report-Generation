package com.waypoint.reportbuilder.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.export.ReportFileWriter;
import com.waypoint.reportbuilder.export.ReportWriters;
import com.waypoint.reportbuilder.entity.AppUser;
import com.waypoint.reportbuilder.entity.ReportJob;
import com.waypoint.reportbuilder.repository.AppUserRepository;
import com.waypoint.reportbuilder.repository.ReportJobRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class ReportJobService {
    private static final List<String> ACTIVE = List.of("QUEUED", "RUNNING", "CANCEL_REQUESTED");
    private final ReportJobRepository jobs;
    private final AppUserRepository users;
    private final ActiveReportStatementRegistry activeStatements;
    private final ReportRequestSecurityService requestSecurity;
    private final ObjectMapper mapper;
    private final int maxActiveJobs;
    private final int retentionDays;
    private final Path storageDirectory;
    private final ReportWriters writers;

    public ReportJobService(ReportJobRepository jobs, AppUserRepository users,
            ActiveReportStatementRegistry activeStatements, ReportRequestSecurityService requestSecurity,
            ObjectMapper mapper, ReportWriters writers,
            @Value("${app.jobs.max-active-jobs-per-user:2}") int maxActiveJobs,
            @Value("${app.reports.file-retention-days:7}") int retentionDays,
            @Value("${app.reports.storage-dir:./var/reports}") String storageDirectory) {
        this.jobs = jobs;
        this.users = users;
        this.activeStatements = activeStatements;
        this.requestSecurity = requestSecurity;
        this.mapper = mapper;
        this.writers = writers;
        this.maxActiveJobs = maxActiveJobs;
        this.retentionDays = retentionDays;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
    }

    @Transactional
    public JobResponse create(CreateReportJobRequest create, AppPrincipal principal) {
        requestSecurity.validate(create.report(), principal);
        // Serialize concurrent submissions for the same app_user row before checking
        // active job count.
        AppUser lockedUser = users.lockById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is no longer active"));
        Long currentAccountId = lockedUser.getAccount() == null ? null : lockedUser.getAccount().getId();
        boolean accountSuspended = lockedUser.getAccount() != null
                && !"ACTIVE".equals(lockedUser.getAccount().getStatus());
        if (!lockedUser.isActive() || accountSuspended || !lockedUser.getRole().equals(principal.role().name())
                || !java.util.Objects.equals(currentAccountId, principal.accountId()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "User identity or account scope is no longer active");
        long active = jobs.countByCreatedByUserIdAndStatusIn(principal.userId(), ACTIVE);
        if (active >= maxActiveJobs)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Maximum concurrent report jobs reached for this user");
        ReportJob job = new ReportJob();
        job.setId(UUID.randomUUID());
        job.setCreatedByUserId(principal.userId());
        job.setCreatedByRole(principal.role().name());
        job.setAccountId(principal.accountId());
        job.setRequestJson(mapper.valueToTree(create.report()));
        job.setStatus(ReportJobStatus.QUEUED.name());
        job.setFileFormat(create.format().name());
        job.setCreatedAt(Instant.now());
        jobs.save(job);
        log.info("report_job_created jobId={} userId={} reportType={} format={}", job.getId(), principal.userId(),
                create.report().reportType(), create.format());
        return response(job);
    }

    @Transactional(readOnly = true)
    public JobResponse status(UUID jobId, AppPrincipal principal) {
        return response(ownedJob(jobId, principal));
    }

    @Transactional
    public JobResponse cancel(UUID jobId, AppPrincipal principal) {
        ReportJob job = jobs.lockByIdAndCreatedByUserId(jobId, principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report job was not found"));
        String status = job.getStatus();
        // DELETE is idempotent for an already-cancelled job; keep its audit row and
        // return its state.
        if ("CANCELLED".equals(status))
            return response(job);
        if ("QUEUED".equals(status)) {
            job.setStatus("CANCELLED");
            job.setCompletedAt(Instant.now());
        } else if ("RUNNING".equals(status)) {
            job.setStatus("CANCEL_REQUESTED");
            signalWorkerAfterCommit(jobId);
        } else if ("CANCEL_REQUESTED".equals(status)) {
            signalWorkerAfterCommit(jobId);
        } else {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only queued or running jobs can be cancelled");
        }
        jobs.save(job);
        log.info("report_job_cancel_requested jobId={} userId={} status={}", jobId, principal.userId(),
                job.getStatus());
        return response(job);
    }

    @Transactional(readOnly = true)
    public DownloadFile download(UUID jobId, AppPrincipal principal) {
        ReportJob job = ownedJob(jobId, principal);
        if (!"COMPLETED".equals(job.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Report is not ready for download");
        if (job.getFileExpiresAt() == null || !Instant.now().isBefore(job.getFileExpiresAt()))
            throw new ResponseStatusException(HttpStatus.GONE, "Report download has expired");
        if (job.getFilePath() == null)
            throw new ResponseStatusException(HttpStatus.GONE, "Report file is no longer available");
        Path path = Paths.get(job.getFilePath()).toAbsolutePath().normalize();
        try {
            Path realStorageRoot = storageDirectory.toRealPath();
            if (!path.startsWith(storageDirectory) || !Files.isRegularFile(path))
                throw new ResponseStatusException(HttpStatus.GONE, "Report file is no longer available");
            path = path.toRealPath();
            if (!path.startsWith(realStorageRoot))
                throw new ResponseStatusException(HttpStatus.GONE, "Report file is no longer available");
        } catch (java.io.IOException unavailable) {
            throw new ResponseStatusException(HttpStatus.GONE, "Report file is no longer available");
        }
        ReportFileWriter writer = writers.require(ReportFormat.valueOf(job.getFileFormat()));
        log.info("report_file_download jobId={} userId={} format={}", jobId, principal.userId(), job.getFileFormat());
        return new DownloadFile(path, "report-" + jobId + "." + writer.fileExtension(), writer.contentType());
    }

    private void signalWorkerAfterCommit(UUID jobId) {
        // Do not interrupt the cursor until CANCEL_REQUESTED is committed; the worker
        // must observe it
        // when handling the resulting JDBC cancellation exception.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                activeStatements.cancel(jobId);
            }
        });
    }

    private ReportJob ownedJob(UUID id, AppPrincipal principal) {
        return jobs.findByIdAndCreatedByUserId(id, principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report job was not found"));
    }

    public JobResponse response(ReportJob job) {
        return new JobResponse(job.getId(), ReportJobStatus.valueOf(job.getStatus()), job.getCreatedAt(),
                job.getStartedAt(), job.getCompletedAt(), job.getRowCount(), job.getFileExpiresAt(),
                job.getErrorCode());
    }

    public record DownloadFile(Path path, String filename, String contentType) {
    }
}
