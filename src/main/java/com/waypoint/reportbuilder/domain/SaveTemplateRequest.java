package com.waypoint.reportbuilder.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveTemplateRequest(@NotBlank @Size(max = 120) String name, @NotNull ReportFormat format,
        @NotNull @Valid ReportRequest report) {
}
