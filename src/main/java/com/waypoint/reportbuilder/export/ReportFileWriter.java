package com.waypoint.reportbuilder.export;

import com.waypoint.reportbuilder.domain.ReportFormat;
import com.waypoint.reportbuilder.service.BuiltReportQuery;
import java.nio.file.Path;
import java.util.UUID;

/** One file format. A new format is a new implementation, registered as a Spring bean. */
public interface ReportFileWriter {
    ReportFormat format();

    String fileExtension();

    String contentType();

    long write(UUID jobId, BuiltReportQuery query, Path target) throws Exception;
}
