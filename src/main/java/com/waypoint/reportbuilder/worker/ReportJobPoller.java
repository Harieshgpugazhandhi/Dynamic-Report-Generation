package com.waypoint.reportbuilder.worker;

import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ReportJobPoller {
    private final ReportJobClaimer claimer;
    private final ThreadPoolTaskExecutor executor;
    private final ReportJobWorker worker;
    private final int configuredBatchSize;

    public ReportJobPoller(ReportJobClaimer claimer, @Qualifier("reportWorkerExecutor") ThreadPoolTaskExecutor executor,
            ReportJobWorker worker, @Value("${app.jobs.claim-batch-size:4}") int configuredBatchSize) {
        this.claimer = claimer;
        this.executor = executor;
        this.worker = worker;
        this.configuredBatchSize = configuredBatchSize;
    }

    @Scheduled(fixedDelayString = "${app.jobs.poll-interval-ms:1000}")
    public void dispatchQueuedJobs() {
        var pool = executor.getThreadPoolExecutor();
        int available = Math.max(0, pool.getMaximumPoolSize() - pool.getActiveCount())
                + pool.getQueue().remainingCapacity();
        int batchSize = Math.min(configuredBatchSize, available);
        if (batchSize <= 0)
            return;
        for (UUID id : claimer.claimNextBatch(batchSize)) {
            try {
                executor.execute(() -> worker.process(id));
            } catch (TaskRejectedException rejected) {
                log.warn("report_worker_dispatch_rejected jobId={} errorType={}", id,
                        rejected.getClass().getSimpleName());
                claimer.releaseClaim(id);
            }
        }
    }

    @Scheduled(fixedDelayString = "${app.jobs.recovery-interval-ms:30000}")
    public void recoverExpiredJobs() {
        claimer.recoverExpiredLeases();
    }
}
