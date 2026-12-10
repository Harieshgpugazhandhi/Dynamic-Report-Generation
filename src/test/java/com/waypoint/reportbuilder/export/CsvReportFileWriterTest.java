package com.waypoint.reportbuilder.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import com.waypoint.reportbuilder.service.BuiltReportQuery;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

class CsvReportFileWriterTest {
    @TempDir
    Path temp;

    @Test
    void writesEachRowAsItArrivesAndDoesNotRequireTheFullResult() throws Exception {
        ReportRowCursor cursor = (jobId, query, consumer) -> {
            consumer.accept(List.of("NW-TRIP-1001", new BigDecimal("15726.00")));
            consumer.accept(List.of("NW-TRIP-1002", new BigDecimal("7298.00")));
            return 2;
        };
        BuiltReportQuery query = new BuiltReportQuery("select 1", new MapSqlParameterSource(),
                List.of(new ReportColumnRegistry().find("trip_code").orElseThrow()),
                List.of("Trip code", "Trip spend"));
        Path target = temp.resolve("report.csv");

        long rows = new CsvReportFileWriter(cursor, 32).write(UUID.randomUUID(), query, target);

        assertThat(rows).isEqualTo(2);
        assertThat(Files.readString(target)).isEqualTo("""
                "Trip code","Trip spend"
                "NW-TRIP-1001","15726.00"
                "NW-TRIP-1002","7298.00"
                """);
    }
}
