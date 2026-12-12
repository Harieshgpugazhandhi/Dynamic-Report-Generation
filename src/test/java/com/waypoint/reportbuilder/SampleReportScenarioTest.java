package com.waypoint.reportbuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.BookingCategory;
import com.waypoint.reportbuilder.domain.DateBasis;
import com.waypoint.reportbuilder.domain.PreviewResponse;
import com.waypoint.reportbuilder.domain.ReportRequest;
import com.waypoint.reportbuilder.domain.ReportType;
import com.waypoint.reportbuilder.domain.UserRole;
import com.waypoint.reportbuilder.error.RequestRejectedException;
import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import com.waypoint.reportbuilder.service.ReportPreviewService;
import com.waypoint.reportbuilder.service.ReportQueryBuilder;
import com.waypoint.reportbuilder.service.ReportRequestSecurityService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The 15 sample user requests, checked against the full Flyway seed (Northwind, Zenith, and assignment extras).
 * Requests the engine cannot group or filter are asserted as such.
 */
@SpringBootTest(properties = {"app.jobs.poll-interval-ms=600000", "app.jobs.recovery-interval-ms=600000",
        "app.schedules.poll-interval-ms=600000", "app.reports.storage-dir=./build/test-reports"})
@Testcontainers(disabledWithoutDocker = true)
class SampleReportScenarioTest {
    private static final AppPrincipal TRAVEL_ADMIN = new AppPrincipal(1L, 1L, UserRole.TRAVEL_ADMIN,
            "travel.admin@northwind.test");
    private static final AppPrincipal FINANCE = new AppPrincipal(2L, 1L, UserRole.FINANCE, "finance@northwind.test");
    private static final AppPrincipal FINANCE_ZENITH = new AppPrincipal(4L, 2L, UserRole.FINANCE, "finance@zenith.test");
    private static final AppPrincipal OPS = new AppPrincipal(3L, null, UserRole.INTERNAL_OPS, "ops@waypoint.test");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("waypoint_reports").withUsername("waypoint").withPassword("test_password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    ReportPreviewService previewService;
    @Autowired
    ReportRequestSecurityService security;
    @Autowired
    ReportQueryBuilder queryBuilder;
    @Autowired
    ReportColumnRegistry registry;

    @Test
    void q3TripWiseFlightAndHotelSpend() {
        PreviewResponse preview = preview(TRAVEL_ADMIN, ReportType.TRIP_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL),
                List.of(column("trip_code"), column("total_amount")),
                filters(DateBasis.TRAVEL_DATE, "2026-07-01", "2026-09-30", null, null, null, null), null);
        assertThat(preview.rows()).hasSize(3);
        assertThat(text(preview, 0, "trip_code")).isEqualTo("NW-TRIP-1001");
        assertThat(money(preview, 0, "total_amount")).isEqualByComparingTo("15726.00");
        assertThat(text(preview, 1, "trip_code")).isEqualTo("NW-TRIP-1002");
        assertThat(money(preview, 1, "total_amount")).isEqualByComparingTo("7298.00");
        assertThat(text(preview, 2, "trip_code")).isEqualTo("NW-TRIP-1004");
        assertThat(money(preview, 2, "total_amount")).isEqualByComparingTo("21540.00");
    }

    @Test
    void septemberEmployeeSpendNorthwind() {
        PreviewResponse preview = preview(FINANCE, ReportType.EMPLOYEE_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                List.of(column("employee_code"), column("taxes"), column("total_amount")),
                filters(DateBasis.TRAVEL_DATE, "2026-09-01", "2026-09-30", null, null, null, null), null);
        assertThat(preview.rows()).hasSize(2);
        assertThat(text(preview, 0, "employee_code")).isEqualTo("NW-001");
        assertThat(money(preview, 0, "taxes")).isEqualByComparingTo("1620.00");
        assertThat(money(preview, 0, "total_amount")).isEqualByComparingTo("11220.00");
        assertThat(text(preview, 1, "employee_code")).isEqualTo("NW-002");
        assertThat(money(preview, 1, "total_amount")).isEqualByComparingTo("11220.00");
    }

    @Test
    void septemberEmployeeSpendZenith() {
        PreviewResponse preview = preview(FINANCE_ZENITH, ReportType.EMPLOYEE_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                List.of(column("employee_code"), column("taxes"), column("total_amount")),
                filters(DateBasis.TRAVEL_DATE, "2026-09-01", "2026-09-30", null, null, null, null), null);
        assertThat(preview.rows()).hasSize(2);
        assertThat(text(preview, 0, "employee_code")).isEqualTo("ZN-001");
        assertThat(money(preview, 0, "taxes")).isEqualByComparingTo("2520.00");
        assertThat(money(preview, 0, "total_amount")).isEqualByComparingTo("17220.00");
        assertThat(text(preview, 1, "employee_code")).isEqualTo("ZN-002");
        assertThat(money(preview, 1, "total_amount")).isEqualByComparingTo("13480.00");
    }

    @Test
    void departmentWiseGrandTotalIsNotAReportGrain() {
        assertThat(List.of(ReportType.values())).extracting(Enum::name).doesNotContain("DEPARTMENT_WISE");
        var built = queryBuilder.build(security.validate(
                request(FINANCE, ReportType.TRIP_WISE,
                        Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                        List.of(column("department"), column("total_amount")),
                        filters(DateBasis.TRAVEL_DATE, "2025-04-01", "2026-03-31", null, null, null, null), null),
                FINANCE), null);
        assertThat(built.sql()).contains("GROUP BY b.trip_id");
        assertThat(built.sql()).doesNotContain("GROUP BY b.department");
    }

    @Test
    void cancelledFlightsIn2026IncludeRefundAndTraveller() {
        PreviewResponse preview = preview(TRAVEL_ADMIN, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(column("employee_name"), column("refund_amount"), column("trip_code")),
                filters(DateBasis.TRAVEL_DATE, "2026-01-01", "2026-12-31", null, Set.of("CANCELLED"), null, null),
                null);
        assertThat(preview.rows()).hasSize(1);
        assertThat(text(preview, 0, "employee_name")).isEqualTo("Asha Rao");
        assertThat(money(preview, 0, "refund_amount")).isEqualByComparingTo("4200.00");
        assertThat(text(preview, 0, "trip_code")).isEqualTo("NW-TRIP-1002");
    }

    @Test
    void operationsCannotQueryAnAccountThatDoesNotExist() {
        ReportRequest request = request(OPS, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(column("origin"), column("destination"), column("booking_count")),
                filters(DateBasis.TRAVEL_DATE, "2026-06-10", "2026-12-10", Set.of(1L, 99L), null, null, null), null);
        assertThatThrownBy(() -> security.validate(request, OPS)).isInstanceOf(RequestRejectedException.class)
                .extracting(ex -> ((RequestRejectedException) ex).getCode()).isEqualTo("INVALID_ACCOUNT_SCOPE");
    }

    @Test
    void hotelNightsIn2025AreEmpty() {
        PreviewResponse preview = preview(TRAVEL_ADMIN, ReportType.BOOKING_WISE, Set.of(BookingCategory.HOTEL),
                List.of(column("city"), column("hotel_nights")),
                filters(DateBasis.TRAVEL_DATE, "2025-01-01", "2025-12-31", null, null, null, null),
                new ReportRequest.SortSelection("hotel_nights", ReportRequest.SortDirection.DESC));
        assertThat(preview.rows()).isEmpty();
    }

    @Test
    void pendingApprovalTripsAreEmptyAndSpendThresholdIsNotAFilter() {
        PreviewResponse preview = preview(TRAVEL_ADMIN, ReportType.TRIP_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                List.of(column("trip_code"), column("total_amount")), filters(DateBasis.TRAVEL_DATE, "2026-01-01",
                        "2026-12-31", null, null, Set.of("PENDING_APPROVAL"), null),
                null);
        assertThat(preview.rows()).isEmpty();
        var built = queryBuilder
                .build(security.validate(
                        request(TRAVEL_ADMIN, ReportType.TRIP_WISE, Set.of(BookingCategory.FLIGHT),
                                List.of(column("total_amount")), filters(DateBasis.TRAVEL_DATE, "2026-01-01",
                                        "2026-12-31", null, null, Set.of("PENDING_APPROVAL"), null),
                                null),
                        TRAVEL_ADMIN), null);
        assertThat(built.sql()).doesNotContain("total_amount >");
    }

    @Test
    void priorFinancialYearBookingsAreOutsideTheDemoDates() {
        PreviewResponse preview = preview(FINANCE, ReportType.BOOKING_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                List.of(column("booking_id"), column("invoice_number"), column("total_amount")),
                filters(DateBasis.BOOKING_DATE, "2025-04-01", "2026-03-31", null, null, null, null), null);
        assertThat(preview.rows()).isEmpty();
    }

    @Test
    void travelAdminMayRequestPassportForInternationalTrips() {
        PreviewResponse preview = preview(TRAVEL_ADMIN, ReportType.BOOKING_WISE,
                Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                List.of(column("employee_name"), column("phone"), column("passport_number")),
                filters(DateBasis.TRAVEL_DATE, "2027-01-01", "2027-03-31", null, null, null, Set.of("INTERNATIONAL")),
                null);
        assertThat(preview.rows()).isEmpty();
    }

    @Test
    void financeIsRejectedForTheSamePassportRequest() {
        ReportRequest request = request(FINANCE, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(column("employee_name"), column("phone"), column("passport_number")),
                filters(DateBasis.TRAVEL_DATE, "2027-01-01", "2027-03-31", null, null, null, Set.of("INTERNATIONAL")),
                null);
        assertThatThrownBy(() -> security.validate(request, FINANCE)).isInstanceOf(RequestRejectedException.class)
                .extracting(ex -> ((RequestRejectedException) ex).getCode()).isEqualTo("COLUMN_NOT_PERMITTED");
    }

    @Test
    void flightSpendIsNotBucketedByMonth() {
        var built = queryBuilder.build(security.validate(
                request(FINANCE, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                        List.of(column("cost_centre"), column("total_amount")),
                        filters(DateBasis.TRAVEL_DATE, "2026-01-01", "2026-12-31", null, null, null, null), null),
                FINANCE), null);
        assertThat(built.sql()).doesNotContain("date_trunc");
        PreviewResponse preview = previewService.preview(
                request(FINANCE, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                        List.of(column("cost_centre"), column("total_amount")),
                        filters(DateBasis.TRAVEL_DATE, "2026-01-01", "2026-12-31", null, null, null, null), null),
                FINANCE);
        assertThat(preview.rows()).hasSize(5);
        BigDecimal flightSpendTotal = preview.rows().stream()
                .map(row -> new BigDecimal(row.get("total_amount").toString()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(flightSpendTotal).isEqualByComparingTo("32274.00");
    }

    @Test
    void nobodyTravelledMoreThanFiveTimesIn2025() {
        var built = queryBuilder.build(security.validate(
                request(TRAVEL_ADMIN, ReportType.EMPLOYEE_WISE,
                        Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                        List.of(column("employee_name"), column("booking_count"), column("total_amount")),
                        filters(DateBasis.TRAVEL_DATE, "2025-01-01", "2025-12-31", null, null, null, null), null),
                TRAVEL_ADMIN), null);
        assertThat(built.sql()).doesNotContain("HAVING");
        PreviewResponse preview = previewService.preview(
                request(TRAVEL_ADMIN, ReportType.EMPLOYEE_WISE,
                        Set.of(BookingCategory.FLIGHT, BookingCategory.HOTEL, BookingCategory.CAB),
                        List.of(column("employee_name"), column("booking_count"), column("total_amount")),
                        filters(DateBasis.TRAVEL_DATE, "2025-01-01", "2025-12-31", null, null, null, null), null),
                TRAVEL_ADMIN);
        assertThat(preview.rows()).isEmpty();
    }

    @Test
    void northwindFlightBookedOn1October2026AppearsInBookingDateFilter() {
        PreviewResponse preview = preview(FINANCE, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(column("booking_id"), column("total_amount")),
                filters(DateBasis.BOOKING_DATE, "2026-10-01", "2026-10-01", null, null, null, null), null);
        assertThat(preview.rows()).hasSize(1);
        assertThat(preview.rows().get(0).get("booking_id").toString()).isEqualTo("5006");
        assertThat(money(preview, 0, "total_amount")).isEqualByComparingTo("5410.00");
    }

    @Test
    void rescheduledFlightPairIsNotAColumnAndDemoHasNoRescheduledRows() {
        assertThat(registry.find("rescheduled_from_id")).isEmpty();
        PreviewResponse preview = preview(TRAVEL_ADMIN, ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(column("booking_id"), column("reference_number")),
                filters(DateBasis.TRAVEL_DATE, "2026-01-01", "2026-12-31", null, Set.of("RESCHEDULED"), null, null),
                null);
        assertThat(preview.rows()).isEmpty();
    }

    @Test
    void augustCabSpendForTheOnlyDemoAccountIsEmpty() {
        PreviewResponse preview = preview(OPS, ReportType.BOOKING_WISE, Set.of(BookingCategory.CAB),
                List.of(column("account_name"), column("city"), column("total_amount")),
                filters(DateBasis.TRAVEL_DATE, "2026-08-01", "2026-08-31", Set.of(1L), null, null, null), null);
        assertThat(preview.rows()).isEmpty();
    }

    private PreviewResponse preview(AppPrincipal principal, ReportType type, Set<BookingCategory> categories,
            List<ReportRequest.ColumnSelection> columns, ReportRequest.ReportFilters filters,
            ReportRequest.SortSelection sort) {
        return previewService.preview(request(principal, type, categories, columns, filters, sort), principal);
    }

    private ReportRequest request(AppPrincipal principal, ReportType type, Set<BookingCategory> categories,
            List<ReportRequest.ColumnSelection> columns, ReportRequest.ReportFilters filters,
            ReportRequest.SortSelection sort) {
        return new ReportRequest(type, categories, columns, filters, sort, null, null);
    }

    private static ReportRequest.ColumnSelection column(String id) {
        return new ReportRequest.ColumnSelection(id, null);
    }

    private static ReportRequest.ReportFilters filters(DateBasis basis, String from, String to, Set<Long> accounts,
            Set<String> bookingStatuses, Set<String> tripStatuses, Set<String> tripTypes) {
        return new ReportRequest.ReportFilters(basis, LocalDate.parse(from), LocalDate.parse(to), accounts, null, null,
                null, bookingStatuses, tripStatuses, tripTypes);
    }

    private static String text(PreviewResponse preview, int row, String column) {
        return String.valueOf(preview.rows().get(row).get(column));
    }

    private static BigDecimal money(PreviewResponse preview, int row, String column) {
        return new BigDecimal(preview.rows().get(row).get(column).toString());
    }
}
