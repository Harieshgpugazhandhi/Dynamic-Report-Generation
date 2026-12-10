package com.waypoint.reportbuilder.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record PreviewResponse(List<PreviewColumn> columns, List<Map<String, Object>> rows, int rowCount, int limit,
        boolean truncated, String timeZone, String currency, BigDecimal unitsPerInr) {
    public record PreviewColumn(String id, String label, String dataType) {
    }
}
