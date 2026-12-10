package com.waypoint.reportbuilder.export;

import com.waypoint.reportbuilder.service.BuiltReportQuery;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Reads a report query one database fetch at a time and never materialises the full result. */
public interface ReportRowCursor {
    long stream(UUID jobId, BuiltReportQuery query, Consumer<List<Object>> rowConsumer);
}
