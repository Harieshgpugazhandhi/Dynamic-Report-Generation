package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.registry.ReportColumn;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

public record BuiltReportQuery(String sql, MapSqlParameterSource parameters, List<ReportColumn> columns,
        List<String> headers) {
}
