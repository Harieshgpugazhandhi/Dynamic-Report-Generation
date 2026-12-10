package com.waypoint.reportbuilder.export;

import com.waypoint.reportbuilder.domain.ReportFormat;
import com.waypoint.reportbuilder.service.BuiltReportQuery;
import java.io.BufferedWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CsvReportFileWriter implements ReportFileWriter {
    private final ReportRowCursor cursor;
    private final int flushBytes;

    public CsvReportFileWriter(ReportRowCursor cursor,
            @Value("${app.reports.export-flush-bytes:8388608}") int flushBytes) {
        this.cursor = cursor;
        this.flushBytes = flushBytes;
    }

    @Override
    public ReportFormat format() {
        return ReportFormat.CSV;
    }

    @Override
    public String fileExtension() {
        return "csv";
    }

    @Override
    public String contentType() {
        return "text/csv";
    }

    @Override
    public long write(UUID jobId, BuiltReportQuery query, Path target) throws Exception {
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            ByteCounter counter = new ByteCounter(writer, flushBytes);
            writeRow(counter, query.headers());
            try {
                return cursor.stream(jobId, query, values -> {
                    try {
                        writeRow(counter, values);
                    } catch (Exception e) {
                        throw new ExportWriteException(e);
                    }
                });
            } catch (ExportWriteException ex) {
                throw (Exception) ex.getCause();
            } finally {
                counter.flush();
            }
        }
    }

    private void writeRow(ByteCounter counter, List<?> cells) throws Exception {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                counter.write(",");
            }
            Object value = cells.get(i);
            String text = value == null
                    ? ""
                    : value instanceof BigDecimal decimal ? decimal.toPlainString() : value.toString();
            text = safeSpreadsheetText(text, value instanceof Number);
            counter.write("\"");
            counter.write(text.replace("\"", "\"\""));
            counter.write("\"");
        }
        counter.write("\n");
    }

    static String safeSpreadsheetText(String text, boolean numeric) {
        if (numeric || text.isEmpty()) {
            return text;
        }
        String trimmed = text.stripLeading();
        if (!trimmed.isEmpty() && "=+-@\t\r".indexOf(trimmed.charAt(0)) >= 0) {
            return "'" + text;
        }
        return text;
    }

    /** Counts bytes handed to the writer and flushes them to disk once the threshold is crossed. */
    private static final class ByteCounter {
        private final BufferedWriter writer;
        private final int flushBytes;
        private int pending;

        private ByteCounter(BufferedWriter writer, int flushBytes) {
            this.writer = writer;
            this.flushBytes = flushBytes;
        }

        private void write(String text) throws Exception {
            writer.write(text);
            pending += text.getBytes(StandardCharsets.UTF_8).length;
            if (pending >= flushBytes) {
                flush();
            }
        }

        private void flush() throws Exception {
            writer.flush();
            pending = 0;
        }
    }
}
