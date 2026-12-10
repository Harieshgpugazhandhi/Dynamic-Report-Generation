package com.waypoint.reportbuilder.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record CreateReportJobRequest(@NotNull @Valid ReportRequest report, @NotNull ReportFormat format) {
}
