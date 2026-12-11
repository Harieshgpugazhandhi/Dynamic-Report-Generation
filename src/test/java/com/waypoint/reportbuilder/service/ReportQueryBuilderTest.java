package com.waypoint.reportbuilder.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReportQueryBuilderTest {
    @Test
    void builderUsesOnlyRegistryExpressionsAndBoundValues() {
        ReportRequest request = new ReportRequest(ReportType.TRIP_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL),
                List.of(new ReportRequest.ColumnSelection("trip_code", null),
                        new ReportRequest.ColumnSelection("total_amount", "Trip spend")),
                new ReportRequest.ReportFilters(DateBasis.TRAVEL_DATE, LocalDate.parse("2026-01-01"),
                        LocalDate.parse("2026-01-31"), null, Set.of(1L), null, null, null, null, null),
                new ReportRequest.SortSelection("total_amount", ReportRequest.SortDirection.DESC), null, null);
        var built = new ReportQueryBuilder(new ReportColumnRegistry())
                .build(new ValidatedReportRequest(request, Set.of(1L)), 51);
        assertThat(built.sql()).contains("GROUP BY b.trip_id", "ORDER BY \"total_amount\" DESC", "LIMIT :rowLimit");
        assertThat(built.sql()).contains("SUM(b.total_amount) AS \"total_amount\"");
        assertThat(new ReportColumnRegistry().find("trip_travellers").orElseThrow().expression(ReportType.TRIP_WISE))
                .isEqualTo("string_agg(DISTINCT b.trip_travellers, '; ' ORDER BY b.trip_travellers)");
        assertThat(
                new ReportColumnRegistry().find("trip_travellers").orElseThrow().expression(ReportType.EMPLOYEE_WISE))
                .startsWith("string_agg(DISTINCT b.trip_travellers");
        assertThat(built.sql()).doesNotContain("Trip spend", "2026-01-01", "1L");
        assertThat(built.sql()).contains(
                "COALESCE((b.travel_instant AT TIME ZONE :displayTimeZone)::date, b.travel_date) >= :fromDate");
        assertThat(built.parameters().getValue("displayTimeZone")).isEqualTo("Asia/Kolkata");
        assertThat(built.parameters().getValue("accountIds")).isEqualTo(Set.of(1L));
    }

    @Test
    void nonDefaultZoneAndCurrencyConvertInstantsAndInrAmounts() {
        ReportRequest request = new ReportRequest(ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(new ReportRequest.ColumnSelection("booking_date", null),
                        new ReportRequest.ColumnSelection("total_amount", null)),
                new ReportRequest.ReportFilters(DateBasis.BOOKING_DATE, LocalDate.parse("2026-01-01"),
                        LocalDate.parse("2026-01-31"), null, null, null, null, null, null, null),
                null, "America/New_York", "USD");
        var built = new ReportQueryBuilder(new ReportColumnRegistry()).build(new ValidatedReportRequest(request,
                Set.of(1L), "America/New_York", "USD", new BigDecimal("0.01120000")), null);
        assertThat(built.sql()).contains("(b.booked_at AT TIME ZONE :displayTimeZone)::date AS \"booking_date\"");
        assertThat(built.sql()).contains("ROUND((b.total_amount) * :unitsPerInr, 2) AS \"total_amount\"");
        assertThat(built.sql()).contains("(b.booked_at AT TIME ZONE :displayTimeZone)::date >= :fromDate");
        assertThat(built.parameters().getValue("displayTimeZone")).isEqualTo("America/New_York");
        assertThat(built.parameters().getValue("unitsPerInr")).isEqualTo(new BigDecimal("0.01120000"));
        assertThat(built.headers()).containsExactly("Booking date", "Total amount (USD)");
    }
}
