package com.waypoint.reportbuilder.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.Locale;
import java.util.UUID;

public record SaveScheduleRequest(@NotNull UUID templateId, @NotNull LocalTime triggerTime,
        @Size(max = 64) String timeZone, @NotNull ReportFormat format, @Size(max = 3) String currency,
        ReportType reportType) {
    public SaveScheduleRequest {
        timeZone = timeZone == null || timeZone.isBlank() ? ReportRequest.DEFAULT_TIME_ZONE : timeZone.trim();
        currency = currency == null || currency.isBlank() ? ReportRequest.DEFAULT_CURRENCY
                : currency.trim().toUpperCase(Locale.ROOT);
    }
}