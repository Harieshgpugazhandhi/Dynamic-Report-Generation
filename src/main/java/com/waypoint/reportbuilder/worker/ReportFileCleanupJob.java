package com.waypoint.reportbuilder.worker;

import com.waypoint.reportbuilder.entity.ReportJob;
import com.waypoint.reportbuilder.repository.ReportJobRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Slf4j
public class ReportFileCleanupJob {
    private final ReportJobRepository jobs;
    private final Path storageDirectory;

    public ReportFileCleanupJob(ReportJobRepository jobs,
            @Value("${app.reports.storage-dir:./var/reports}") String storageDirectory) {
        this.jobs = jobs;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
    }

    @Scheduled(cron = "${app.reports.cleanup-cron:0 15 * * * *}") // Hourly cleanup; job/audit rows are
    // intentionally retained.
    @Transactional
    public void deleteExpiredFiles() {
        for (ReportJob job : jobs.findTop200ByStatusAndFileExpiresAtBeforeAndFilePathIsNotNull("COMPLETED",
                Instant.now())) {
            try {
                Path expiredFile = Path.of(job.getFilePath()).toAbsolutePath().normalize();
                // Never let a corrupt database path cause cleanup to delete outside the report
                // directory.
                if (!expiredFile.startsWith(storageDirectory)) {
                    log.error("report_file_cleanup_path_rejected jobId={}", job.getId());
                    continue;
                }
                Files.deleteIfExists(expiredFile);
                job.setFilePath(null);
                jobs.save(job);
                log.info("report_file_expired jobId={}", job.getId());
            } catch (Exception ex) {
                log.warn("report_file_cleanup_failed jobId={} errorType={}", job.getId(),
                        ex.getClass().getSimpleName());
            }
        }
    }
}
