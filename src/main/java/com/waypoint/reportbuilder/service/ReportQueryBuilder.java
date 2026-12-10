package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.registry.ReportColumn;
import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;

@Component
public class ReportQueryBuilder {
    private final ReportColumnRegistry registry;

    public ReportQueryBuilder(ReportColumnRegistry registry) {
        this.registry = registry;
    }

    public BuiltReportQuery build(ValidatedReportRequest validated, Integer limit) {
        ReportRequest request = validated.request();
        List<ReportColumn> columns = request.columns().stream().map(c -> registry.find(c.columnId()).orElseThrow())
                .toList();
        List<String> headers = request.columns().stream()
                .map(c -> c.header() == null ? registry.find(c.columnId()).orElseThrow().label() : c.header()).toList();
        String projection = columns.stream().map(c -> c.expression(request.reportType()) + " AS \"" + c.id() + "\"")
                .collect(Collectors.joining(", "));
        StringBuilder sql = new StringBuilder("SELECT ").append(projection)
                .append(" FROM reporting_booking_rows b WHERE ");
        MapSqlParameterSource p = new MapSqlParameterSource();

        addIn(sql, p, "b.account_id", "accountIds", validated.effectiveAccountIds());
        addIn(sql, p, "b.booking_category", "categories",
                request.bookingCategories().stream().map(Enum::name).toList());
        String dateColumn = request.filters().dateBasis() == DateBasis.BOOKING_DATE
                ? "b.booking_date"
                : "b.travel_date";
        sql.append(dateColumn).append(" >= :fromDate AND ").append(dateColumn).append(" <= :toDate AND ");
        p.addValue("fromDate", request.filters().fromDate());
        p.addValue("toDate", request.filters().toDate());
        addIn(sql, p, "b.department_id", "departmentIds", request.filters().departmentIds());
        if (request.filters().costCentreIds() != null && !request.filters().costCentreIds().isEmpty()) {
            sql.append("b.cost_centre_id IN (:costCentreIds) AND ");
            p.addValue("costCentreIds", request.filters().costCentreIds());
        }
        if (request.filters().employeeIds() != null && !request.filters().employeeIds().isEmpty()) {
            sql.append("b.employee_id IN (:employeeIds) AND ");
            p.addValue("employeeIds", request.filters().employeeIds());
        }
        addIn(sql, p, "b.booking_status", "bookingStatuses", request.filters().bookingStatuses());
        addIn(sql, p, "b.trip_status", "tripStatuses", request.filters().tripStatuses());
        addIn(sql, p, "b.trip_type", "tripTypes", request.filters().tripTypes());
        sql.setLength(sql.length() - " AND ".length());

        if (request.reportType() == ReportType.TRIP_WISE) {
            sql.append(" GROUP BY b.trip_id");
        }
        if (request.reportType() == ReportType.EMPLOYEE_WISE) {
            sql.append(" GROUP BY b.employee_id");
        }
        if (request.sort() != null && request.sort().columnId() != null) {
            // Sort uses the stable server-side column id and is validated as selected and sortable.
            sql.append(" ORDER BY \"").append(request.sort().columnId()).append("\" ")
                    .append(request.sort().direction() == null ? "ASC" : request.sort().direction().name());
        } else if (request.reportType() == ReportType.TRIP_WISE) {
            sql.append(" ORDER BY b.trip_id ASC");
        } else if (request.reportType() == ReportType.EMPLOYEE_WISE) {
            sql.append(" ORDER BY b.employee_id ASC");
        } else {
            sql.append(" ORDER BY b.booking_category ASC, b.booking_id ASC");
        }
        if (limit != null) {
            sql.append(" LIMIT :rowLimit");
            p.addValue("rowLimit", limit);
        }
        return new BuiltReportQuery(sql.toString(), p, columns, headers);
    }

    private void addIn(StringBuilder sql, MapSqlParameterSource p, String field, String name, Collection<?> values) {
        if (values != null && !values.isEmpty()) {
            sql.append(field).append(" IN (:").append(name).append(") AND ");
            p.addValue(name, values);
        }
    }
}
