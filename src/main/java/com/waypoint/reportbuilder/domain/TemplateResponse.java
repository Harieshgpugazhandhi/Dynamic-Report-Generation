package com.waypoint.reportbuilder.domain;

import java.time.Instant;
import java.util.UUID;

public record TemplateResponse(UUID templateId, String name, ReportFormat format, ReportRequest report,
        Instant createdAt, Instant updatedAt) {
}
