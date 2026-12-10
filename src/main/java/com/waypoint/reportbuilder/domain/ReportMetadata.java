package com.waypoint.reportbuilder.domain;

import java.util.List;
import java.util.Set;

public record ReportMetadata(List<ReportTypeMetadata> reportTypes, List<FilterMetadata> filters,
        DisplayMetadata display) {
    public record ReportTypeMetadata(ReportType id, String label, Set<BookingCategory> categories,
            List<ColumnMetadata> columns) {
    }

    public record ColumnMetadata(String id, String label, String dataType, boolean sortable, boolean sensitive,
            Set<BookingCategory> categories) {
    }

    public record FilterMetadata(String id, String dataType, String label) {
    }

    /**
     * Source rows stay UTC and INR. A report converts dates and amounts when it is built. {@code currencies} is the set
     * currently stored in {@code fx_rates}.
     */
    public record DisplayMetadata(String defaultTimeZone, String defaultCurrency, List<String> currencies) {
    }
}
