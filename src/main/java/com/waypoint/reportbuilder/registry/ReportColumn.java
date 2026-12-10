package com.waypoint.reportbuilder.registry;

import com.waypoint.reportbuilder.domain.BookingCategory;
import com.waypoint.reportbuilder.domain.ReportType;
import com.waypoint.reportbuilder.domain.UserRole;
import java.util.Map;
import java.util.Set;

public record ReportColumn(String id, String label, String dataType, Set<BookingCategory> categories, boolean sortable,
        boolean sensitive, Set<UserRole> allowedRoles, Map<ReportType, String> expressions) {
    public String expression(ReportType type) {
        return expressions.get(type);
    }
}
