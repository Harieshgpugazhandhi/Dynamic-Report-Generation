package com.waypoint.reportbuilder.domain;

import java.time.Instant;
import java.util.UUID;

public record JobResponse(UUID jobId, ReportJobStatus status, Instant createdAt, Instant startedAt, Instant completedAt,
        Long rowCount, Instant downloadExpiresAt, String errorCode) {
}
