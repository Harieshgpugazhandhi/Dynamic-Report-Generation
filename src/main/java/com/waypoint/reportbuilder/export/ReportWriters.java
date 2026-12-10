package com.waypoint.reportbuilder.export;

import com.waypoint.reportbuilder.domain.ReportFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ReportWriters {
    private final Map<ReportFormat, ReportFileWriter> byFormat;

    public ReportWriters(List<ReportFileWriter> writers) {
        this.byFormat = writers.stream()
                .collect(Collectors.toUnmodifiableMap(ReportFileWriter::format, Function.identity()));
    }

    public ReportFileWriter require(ReportFormat format) {
        ReportFileWriter writer = byFormat.get(format);
        if (writer == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported report format: " + format);
        }
        return writer;
    }
}
