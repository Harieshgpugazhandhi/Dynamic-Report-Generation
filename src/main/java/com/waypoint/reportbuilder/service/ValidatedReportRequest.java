package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.domain.ReportRequest;
import java.math.BigDecimal;
import java.util.Set;

public record ValidatedReportRequest(ReportRequest request, Set<Long> effectiveAccountIds, String timeZone,
        String currency, BigDecimal unitsPerInr) {
    public ValidatedReportRequest(ReportRequest request, Set<Long> effectiveAccountIds) {
        this(request, effectiveAccountIds, ReportRequest.DEFAULT_TIME_ZONE, ReportRequest.DEFAULT_CURRENCY,
                BigDecimal.ONE);
    }
}
