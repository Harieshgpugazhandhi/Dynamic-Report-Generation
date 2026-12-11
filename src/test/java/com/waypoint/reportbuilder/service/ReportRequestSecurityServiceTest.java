package com.waypoint.reportbuilder.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.error.RequestRejectedException;
import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class ReportRequestSecurityServiceTest {
    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private final ReportRequestSecurityService service = new ReportRequestSecurityService(new ReportColumnRegistry(),
            jdbc);

    @Test
    void financeCannotRequestPhoneOrPassportEvenWhenSentInBody() {
        ReportRequest request = new ReportRequest(ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(new ReportRequest.ColumnSelection("phone", null)),
                new ReportRequest.ReportFilters(DateBasis.BOOKING_DATE, LocalDate.parse("2026-01-01"),
                        LocalDate.parse("2026-01-31"), null, null, null, null, null, null, null),
                null, null, null);
        AppPrincipal finance = new AppPrincipal(12L, 1L, UserRole.FINANCE, "finance@northwind.test");
        assertThatThrownBy(() -> service.validate(request, finance)).isInstanceOf(RequestRejectedException.class)
                .satisfies(
                        ex -> assertThat(((RequestRejectedException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void clientMetadataCannotExpandItsAccountScope() {
        ReportRequest request = new ReportRequest(ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(new ReportRequest.ColumnSelection("trip_code", null)),
                new ReportRequest.ReportFilters(DateBasis.BOOKING_DATE, LocalDate.parse("2026-01-01"),
                        LocalDate.parse("2026-01-31"), Set.of(2L), null, null, null, null, null, null),
                null, null, null);
        AppPrincipal client = new AppPrincipal(11L, 1L, UserRole.TRAVEL_ADMIN, "travel.admin@northwind.test");
        assertThatThrownBy(() -> service.validate(request, client)).isInstanceOf(RequestRejectedException.class)
                .satisfies(
                        ex -> assertThat(((RequestRejectedException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void unknownTimeZoneIsRejected() {
        ReportRequest request = new ReportRequest(ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(new ReportRequest.ColumnSelection("trip_code", null)),
                new ReportRequest.ReportFilters(DateBasis.BOOKING_DATE, LocalDate.parse("2026-01-01"),
                        LocalDate.parse("2026-01-31"), null, null, null, null, null, null, null),
                null, "Not/AZone", null);
        AppPrincipal client = new AppPrincipal(11L, 1L, UserRole.TRAVEL_ADMIN, "travel.admin@northwind.test");
        assertThatThrownBy(() -> service.validate(request, client)).isInstanceOf(RequestRejectedException.class)
                .satisfies(ex -> assertThat(((RequestRejectedException) ex).getCode()).isEqualTo("INVALID_TIME_ZONE"));
    }

    @Test
    void timeZoneJavaAcceptsButPostgreSqlDoesNotIsRejected() {
        stubZones(List.of());
        ReportRequest request = validRequest("America/Toronto", "INR");
        AppPrincipal client = new AppPrincipal(11L, 1L, UserRole.TRAVEL_ADMIN, "travel.admin@northwind.test");
        assertThatThrownBy(() -> service.validate(request, client)).isInstanceOf(RequestRejectedException.class)
                .satisfies(ex -> assertThat(((RequestRejectedException) ex).getCode()).isEqualTo("INVALID_TIME_ZONE"));
    }

    @Test
    void currencyMissingFromFxRatesIsRejected() {
        stubZones(List.of("America/Toronto"));
        stubRates(List.of());
        ReportRequest request = validRequest("America/Toronto", "CAD");
        AppPrincipal client = new AppPrincipal(11L, 1L, UserRole.TRAVEL_ADMIN, "travel.admin@northwind.test");
        assertThatThrownBy(() -> service.validate(request, client)).isInstanceOf(RequestRejectedException.class)
                .satisfies(ex -> assertThat(((RequestRejectedException) ex).getCode()).isEqualTo("UNKNOWN_CURRENCY"));
    }

    private ReportRequest validRequest(String timeZone, String currency) {
        return new ReportRequest(ReportType.BOOKING_WISE, Set.of(BookingCategory.FLIGHT),
                List.of(new ReportRequest.ColumnSelection("trip_code", null)),
                new ReportRequest.ReportFilters(DateBasis.BOOKING_DATE, LocalDate.parse("2026-01-01"),
                        LocalDate.parse("2026-01-31"), null, null, null, null, null, null, null),
                null, timeZone, currency);
    }

    @SuppressWarnings("unchecked")
    private void stubZones(List<String> zones) {
        when(jdbc.query(contains("pg_timezone_names"), anyMap(), any(RowMapper.class))).thenReturn(zones);
    }

    @SuppressWarnings("unchecked")
    private void stubRates(List<BigDecimal> rates) {
        when(jdbc.query(contains("fx_rates"), anyMap(), any(RowMapper.class))).thenReturn(rates);
    }
}
