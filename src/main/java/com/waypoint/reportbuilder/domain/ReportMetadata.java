package com.waypoint.reportbuilder.domain;

import java.util.List;
import java.util.Set;

public record ReportMetadata(List<ReportTypeMetadata> reportTypes, List<FilterMetadata> filters) {
    public record ReportTypeMetadata(ReportType id, String label, Set<BookingCategory> categories,
            List<ColumnMetadata> columns) {
    }

    public record ColumnMetadata(String id, String label, String dataType, boolean sortable, boolean sensitive,
            Set<BookingCategory> categories) {
    }

    public record FilterMetadata(String id, String dataType, String label) {
    }
}
