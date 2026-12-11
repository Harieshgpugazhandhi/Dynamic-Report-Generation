package com.waypoint.reportbuilder.domain;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

public record ScheduleResponse(UUID scheduleId, UUID templateId, LocalTime triggerTime, String timeZone,
        ReportFormat format, String currency, ReportType reportType, Instant nextRunAt, Instant lastRunAt,
        UUID lastJobId, String lastError, Instant createdAt, Instant updatedAt) {
}