package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.repository.ReportJobRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportCancellationService {
    private final ReportJobRepository repository;
    private final int leaseMinutes;

    public ReportCancellationService(ReportJobRepository repository,
            @Value("${app.jobs.worker-lease-minutes:30}") int leaseMinutes) {
        this.repository = repository;
        this.leaseMinutes = leaseMinutes;
    }

    // Runs on a separate DB transaction/connection while the worker holds a
    // streaming read cursor.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean isCancellationRequested(UUID jobId) {
        String status = repository.findStatusById(jobId).orElse("CANCELLED");
        if ("RUNNING".equals(status))
            repository.refreshWorkerLease(jobId, leaseMinutes);
        return !"RUNNING".equals(status);
    }
}
