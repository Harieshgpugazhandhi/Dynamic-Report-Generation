package com.waypoint.reportbuilder.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public record ReportRequest(@NotNull ReportType reportType, @NotEmpty Set<BookingCategory> bookingCategories,
        @NotEmpty @Size(max = 60) List<@Valid ColumnSelection> columns, @NotNull @Valid ReportFilters filters,
        @Valid SortSelection sort, @Size(max = 64) String timeZone, @Size(max = 3) String currency) {
    public static final String DEFAULT_TIME_ZONE = "Asia/Kolkata";
    public static final String DEFAULT_CURRENCY = "INR";

    public ReportRequest {
        timeZone = timeZone == null || timeZone.isBlank() ? DEFAULT_TIME_ZONE : timeZone.trim();
        currency = currency == null || currency.isBlank() ? DEFAULT_CURRENCY : currency.trim().toUpperCase(Locale.ROOT);
    }

    public record ColumnSelection(@NotBlank String columnId, @Size(max = 80) String header) {
    }

    public record ReportFilters(@NotNull DateBasis dateBasis, @NotNull LocalDate fromDate, @NotNull LocalDate toDate,
            @Size(max = 200) Set<Long> accountIds, @Size(max = 200) Set<Long> departmentIds,
            @Size(max = 200) Set<Long> costCentreIds, @Size(max = 500) Set<Long> employeeIds,
            @Size(max = 20) Set<String> bookingStatuses, @Size(max = 20) Set<String> tripStatuses,
            @Size(max = 5) Set<String> tripTypes) {
    }

    public record SortSelection(String columnId, SortDirection direction) {
    }

    public enum SortDirection {
        ASC, DESC
    }
}
