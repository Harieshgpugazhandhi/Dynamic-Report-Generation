package com.waypoint.reportbuilder.export;

import com.waypoint.reportbuilder.domain.ReportFormat;
import com.waypoint.reportbuilder.service.BuiltReportQuery;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class XlsxReportFileWriter implements ReportFileWriter {
    private final ReportRowCursor cursor;
    private final int rowWindow;

    public XlsxReportFileWriter(ReportRowCursor cursor, @Value("${app.reports.xlsx-row-window:100}") int rowWindow) {
        this.cursor = cursor;
        this.rowWindow = rowWindow;
    }

    @Override
    public ReportFormat format() {
        return ReportFormat.XLSX;
    }

    @Override
    public String fileExtension() {
        return "xlsx";
    }

    @Override
    public String contentType() {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    }

    @Override
    public long write(UUID jobId, BuiltReportQuery query, Path target) throws Exception {
        // Rows beyond the window are spilled to SXSSF temp files, so the sheet is not held in the heap.
        SXSSFWorkbook workbook = new SXSSFWorkbook(rowWindow);
        try (OutputStream output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE)) {
            workbook.setCompressTempFiles(true);
            Sheet sheet = workbook.createSheet("Report");
            Row header = sheet.createRow(0);
            for (int i = 0; i < query.headers().size(); i++) {
                header.createCell(i).setCellValue(query.headers().get(i));
            }
            int[] rowNumber = {1};
            long count;
            try {
                count = cursor.stream(jobId, query, values -> {
                    Row row = sheet.createRow(rowNumber[0]++);
                    for (int i = 0; i < values.size(); i++) {
                        writeCell(row.createCell(i), values.get(i));
                    }
                });
            } catch (ExportWriteException ex) {
                throw (Exception) ex.getCause();
            }
            workbook.write(output);
            return count;
        } finally {
            workbook.dispose();
            workbook.close();
        }
    }

    private static void writeCell(Cell cell, Object value) {
        if (value == null) {
            cell.setBlank();
        } else if (value instanceof BigDecimal decimal) {
            cell.setCellValue(decimal.toPlainString());
        } else if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else if (value instanceof Boolean bool) {
            cell.setCellValue(bool);
        } else {
            cell.setCellValue(CsvReportFileWriter.safeSpreadsheetText(value.toString(), false));
        }
    }
}
