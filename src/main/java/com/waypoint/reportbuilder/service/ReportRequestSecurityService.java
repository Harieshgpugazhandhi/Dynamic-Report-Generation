package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.registry.ReportColumn;
import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import java.util.*;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import com.waypoint.reportbuilder.error.RequestRejectedException;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Central security and semantic validation. Controllers only bind/validate HTTP input.
 */
@Service
public class ReportRequestSecurityService {
    private final ReportColumnRegistry registry;
    private final NamedParameterJdbcTemplate jdbc;

    public ReportRequestSecurityService(ReportColumnRegistry registry, NamedParameterJdbcTemplate jdbc) {
        this.registry = registry;
        this.jdbc = jdbc;
    }

    public ValidatedReportRequest validate(ReportRequest request, AppPrincipal principal) {
        if (request.filters().toDate().isBefore(request.filters().fromDate()))
            throw badRequest("INVALID_DATE_RANGE", "toDate must be on or after fromDate");
        if (request.filters().toDate().isAfter(request.filters().fromDate().plusYears(5)))
            throw badRequest("DATE_RANGE_TOO_LARGE", "A single report request cannot span more than five years");
        if (request.bookingCategories() == null || request.bookingCategories().isEmpty()
                || containsNull(request.bookingCategories()))
            throw badRequest("BOOKING_CATEGORY_REQUIRED", "Select at least one valid booking category");
        if (request.columns() == null || request.columns().isEmpty())
            throw badRequest("COLUMNS_REQUIRED", "Select at least one report column");

        Set<String> requestedIds = new HashSet<>();
        for (ReportRequest.ColumnSelection selection : request.columns()) {
            if (selection.columnId() == null || !requestedIds.add(selection.columnId()))
                throw badRequest("DUPLICATE_OR_EMPTY_COLUMN", "Column IDs must be non-empty and unique");
            ReportColumn column = registry.find(selection.columnId())
                    .orElseThrow(() -> badRequest("UNKNOWN_COLUMN", "Unknown report column: " + selection.columnId()));
            if (!column.allowedRoles().contains(principal.role()))
                throw forbidden("COLUMN_NOT_PERMITTED", "Role is not permitted to request column: " + column.id());
            if (Collections.disjoint(column.categories(), request.bookingCategories()))
                throw badRequest("COLUMN_CATEGORY_MISMATCH",
                        "Column " + column.id() + " is not available for the selected booking categories");
            if (selection.header() != null && selection.header().isBlank())
                throw badRequest("INVALID_COLUMN_HEADER", "A renamed column header cannot be blank");
        }
        if (request.sort() != null && request.sort().columnId() != null) {
            if (!requestedIds.contains(request.sort().columnId()))
                throw badRequest("SORT_COLUMN_NOT_SELECTED", "Sorting is allowed only on a selected column");
            ReportColumn sortColumn = registry.find(request.sort().columnId()).orElseThrow();
            if (!sortColumn.sortable())
                throw badRequest("COLUMN_NOT_SORTABLE", "Selected sort column is not sortable");
        }
        validateFilters(request.filters());
        validateIds("accountIds", request.filters().accountIds());
        validateIds("departmentIds", request.filters().departmentIds());
        validateIds("costCentreIds", request.filters().costCentreIds());
        validateIds("employeeIds", request.filters().employeeIds());

        Set<Long> effectiveAccounts;
        if (principal.role() == UserRole.INTERNAL_OPS) {
            Set<Long> requestedAccounts = request.filters().accountIds();
            if (requestedAccounts == null || requestedAccounts.isEmpty())
                throw badRequest("ACCOUNT_SCOPE_REQUIRED", "Operations users must select one or more accounts");
            Integer found = jdbc.queryForObject("SELECT count(*) FROM accounts WHERE id IN (:ids)",
                    Map.of("ids", requestedAccounts), Integer.class);
            if (found == null || found != requestedAccounts.size())
                throw badRequest("INVALID_ACCOUNT_SCOPE", "One or more selected accounts do not exist");
            effectiveAccounts = Set.copyOf(requestedAccounts);
        } else {
            if (principal.accountId() == null)
                throw forbidden("ACCOUNT_SCOPE_MISSING", "Client user has no account scope");
            Set<Long> supplied = request.filters().accountIds();
            if (supplied != null
                    && (!supplied.isEmpty() && (supplied.size() != 1 || !supplied.contains(principal.accountId()))))
                throw forbidden("ACCOUNT_SCOPE_FORBIDDEN", "Client users may only report on their own account");
            effectiveAccounts = Set.of(principal.accountId());
        }
        // Validate that dimension IDs actually belong to the requested tenant scope
        // instead of
        // silently turning a mistyped/cross-account ID into an empty report.
        validateScopedIds("departments", request.filters().departmentIds(), effectiveAccounts);
        validateScopedIds("cost_centres", request.filters().costCentreIds(), effectiveAccounts);
        validateScopedIds("employees", request.filters().employeeIds(), effectiveAccounts);
        String timeZone = requireTimeZone(request.timeZone());
        BigDecimal unitsPerInr = exchangeRate(request.currency());
        return new ValidatedReportRequest(request, effectiveAccounts, timeZone, request.currency(), unitsPerInr);
    }

    public List<String> supportedCurrencies() {
        return jdbc.query("SELECT currency FROM fx_rates ORDER BY currency",
                (rs, row) -> rs.getString("currency").trim());
    }

    private void validateFilters(ReportRequest.ReportFilters filters) {
        Set<String> booking = Set.of("BOOKED", "CANCELLED", "RESCHEDULED", "REFUNDED", "COMPLETED");
        Set<String> trip = Set.of("DRAFT", "PENDING_APPROVAL", "APPROVED", "REJECTED", "COMPLETED", "CANCELLED");
        Set<String> types = Set.of("DOMESTIC", "INTERNATIONAL");
        if (containsNull(filters.bookingStatuses())
                || (filters.bookingStatuses() != null && !booking.containsAll(filters.bookingStatuses())))
            throw badRequest("INVALID_BOOKING_STATUS", "One or more booking statuses are not supported");
        if (containsNull(filters.tripStatuses())
                || (filters.tripStatuses() != null && !trip.containsAll(filters.tripStatuses())))
            throw badRequest("INVALID_TRIP_STATUS", "One or more trip statuses are not supported");
        if (containsNull(filters.tripTypes())
                || (filters.tripTypes() != null && !types.containsAll(filters.tripTypes())))
            throw badRequest("INVALID_TRIP_TYPE", "One or more trip types are not supported");
    }

    private void validateIds(String field, Set<Long> values) {
        if (values != null && values.stream().anyMatch(id -> id == null || id <= 0))
            throw badRequest("INVALID_FILTER_IDS", field + " must contain positive numeric IDs only");
    }

    private void validateScopedIds(String trustedTable, Set<Long> ids, Set<Long> accountIds) {
        if (ids == null || ids.isEmpty())
            return;
        // The table name is selected only by this server-side method's fixed call
        // sites; values stay
        // bound.
        Integer matches = jdbc.queryForObject(
                "SELECT count(*) FROM " + trustedTable + " WHERE id IN (:ids) AND account_id IN (:accountIds)",
                Map.of("ids", ids, "accountIds", accountIds), Integer.class);
        if (matches == null || matches != ids.size())
            throw badRequest("FILTER_ID_OUT_OF_SCOPE",
                    "One or more department, cost centre or employee filters are not in the selected account scope");
    }

    private String requireTimeZone(String zoneId) {
        String canonical;
        try {
            canonical = ZoneId.of(zoneId).getId();
        } catch (DateTimeException invalid) {
            throw badRequest("INVALID_TIME_ZONE", "timeZone must be an IANA zone id such as Asia/Kolkata");
        }
        // Java and PostgreSQL ship separate zone catalogs. Accept only a name AT TIME ZONE can apply.
        List<String> known = jdbc.query("SELECT name FROM pg_timezone_names WHERE name = :zone",
                Map.of("zone", canonical), (rs, row) -> rs.getString("name"));
        if (known.isEmpty())
            throw badRequest("INVALID_TIME_ZONE", "timeZone is not recognized by PostgreSQL");
        return canonical;
    }

    /** Validates ISO code and fx_rates presence; returns normalized uppercase currency. */
    public String requireCurrency(String currency) {
        if (currency == null || currency.isBlank())
            return ReportRequest.DEFAULT_CURRENCY;
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        exchangeRate(normalized);
        return normalized;
    }

    private BigDecimal exchangeRate(String currency) {
        if (!currency.matches("[A-Z]{3}"))
            throw badRequest("INVALID_CURRENCY", "currency must be a 3-letter ISO 4217 code");
        List<BigDecimal> rates = jdbc.query("SELECT units_per_inr FROM fx_rates WHERE currency = :currency",
                Map.of("currency", currency), (rs, row) -> rs.getBigDecimal("units_per_inr"));
        if (rates.isEmpty())
            throw badRequest("UNKNOWN_CURRENCY", "No exchange rate is configured for " + currency);
        return rates.get(0);
    }

    private boolean containsNull(Set<?> values) {
        return values != null && values.stream().anyMatch(Objects::isNull);
    }

    private RequestRejectedException badRequest(String code, String message) {
        return new RequestRejectedException(HttpStatus.BAD_REQUEST, code, message);
    }

    private RequestRejectedException forbidden(String code, String message) {
        return new RequestRejectedException(HttpStatus.FORBIDDEN, code, message);
    }
}
