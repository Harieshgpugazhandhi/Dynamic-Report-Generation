package com.waypoint.reportbuilder.registry;

import static org.assertj.core.api.Assertions.assertThat;

import com.waypoint.reportbuilder.domain.UserRole;
import org.junit.jupiter.api.Test;

class ReportColumnRegistryTest {
    private final ReportColumnRegistry registry = new ReportColumnRegistry();

    @Test
    void financeMetadataDoesNotExposeContactOrTravelDocumentColumns() {
        var metadata = registry.metadata(UserRole.FINANCE);
        var ids = metadata.reportTypes().stream().flatMap(t -> t.columns().stream()).map(c -> c.id()).toList();
        assertThat(ids).doesNotContain("phone", "employee_email", "passport_number");
    }

    @Test
    void flightFareBreakupColumnsAreDiscoverableAndFlightScoped() {
        var metadata = registry.metadata(UserRole.FINANCE);
        var baseFare = metadata.reportTypes().get(0).columns().stream().filter(c -> c.id().equals("base_fare"))
                .findFirst().orElseThrow();
        assertThat(baseFare.categories()).containsExactly(com.waypoint.reportbuilder.domain.BookingCategory.FLIGHT);
        assertThat(metadata.reportTypes().get(0).columns().stream().map(c -> c.id())).contains("base_fare",
                "convenience_fee", "cabin_class", "fare_type", "room_type", "room_count");
    }

    @Test
    void travelAdminMetadataIncludesSensitiveColumns() {
        var metadata = registry.metadata(UserRole.TRAVEL_ADMIN);
        var ids = metadata.reportTypes().stream().flatMap(t -> t.columns().stream()).map(c -> c.id()).toList();
        assertThat(ids).contains("phone", "employee_email", "passport_number");
    }
}
