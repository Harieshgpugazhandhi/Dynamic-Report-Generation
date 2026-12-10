package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.domain.ReportRequest;
import java.util.Set;

public record ValidatedReportRequest(ReportRequest request, Set<Long> effectiveAccountIds) {
}
