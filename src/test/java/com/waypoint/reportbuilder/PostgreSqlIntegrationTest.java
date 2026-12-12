package com.waypoint.reportbuilder;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {"app.jobs.poll-interval-ms=60000", "app.reports.storage-dir=./build/test-reports"})
@Testcontainers(disabledWithoutDocker = true)
class PostgreSqlIntegrationTest {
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
    JdbcTemplate jdbc;

    @Test
    void flywayBuildsReportingViewAndLoadsDemoRows() {
        Integer rowCount = jdbc.queryForObject("select count(*) from reporting_booking_rows", Integer.class);
        Integer financeUsers = jdbc.queryForObject("select count(*) from app_users where role='FINANCE'",
                Integer.class);
        assertThat(rowCount).isEqualTo(18);
        assertThat(financeUsers).isEqualTo(2);
        java.math.BigDecimal tripSpend = jdbc.queryForObject(
                "select sum(total_amount) from reporting_booking_rows where trip_id = 1001",
                java.math.BigDecimal.class);
        assertThat(tripSpend).isEqualByComparingTo("16376.00");
        String travellers = jdbc.queryForObject(
                "select max(trip_travellers) from reporting_booking_rows where trip_id = 1001", String.class);
        assertThat(travellers).isEqualTo("Asha Rao, Kiran Iyer");
    }
}
