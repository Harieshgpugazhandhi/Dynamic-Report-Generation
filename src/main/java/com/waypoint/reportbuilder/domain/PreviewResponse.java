package com.waypoint.reportbuilder.domain;

import java.util.List;
import java.util.Map;

public record PreviewResponse(List<PreviewColumn> columns, List<Map<String, Object>> rows, int rowCount, int limit,
        boolean truncated) {
    public record PreviewColumn(String id, String label, String dataType) {
    }
}
