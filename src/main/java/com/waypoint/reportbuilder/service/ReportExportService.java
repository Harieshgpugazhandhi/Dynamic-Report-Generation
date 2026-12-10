package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.domain.ReportFormat;
import com.waypoint.reportbuilder.export.ReportFileWriter;
import com.waypoint.reportbuilder.export.ReportWriters;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportExportService {
    private final ReportWriters writers;
    private final Path storageDirectory;

    public ReportExportService(ReportWriters writers,
            @Value("${app.reports.storage-dir:./var/reports}") String storageDirectory) {
        this.writers = writers;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
    }

    @Transactional(transactionManager = "exportTransactionManager", readOnly = true)
    public ExportResult export(UUID jobId, int attemptNumber, BuiltReportQuery query, ReportFormat format)
            throws Exception {
        ReportFileWriter writer = writers.require(format);
        Files.createDirectories(storageDirectory);
        Path target = storageDirectory.resolve(jobId + "-" + attemptNumber + "." + writer.fileExtension()).normalize();
        if (!target.startsWith(storageDirectory)) {
            throw new IllegalStateException("Invalid report output path");
        }
        Files.deleteIfExists(target);
        try {
            long rows = writer.write(jobId, query, target);
            return new ExportResult(target, rows);
        } catch (Exception ex) {
            Files.deleteIfExists(target);
            throw ex;
        }
    }

    public record ExportResult(Path path, long rowCount) {
    }
}
