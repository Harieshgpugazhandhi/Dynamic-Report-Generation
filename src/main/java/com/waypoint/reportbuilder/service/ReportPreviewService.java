package com.waypoint.reportbuilder.service;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.PreviewResponse;
import com.waypoint.reportbuilder.domain.ReportRequest;
import com.waypoint.reportbuilder.registry.ReportColumn;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class ReportPreviewService {
    private final ReportRequestSecurityService security;
    private final ReportQueryBuilder queryBuilder;
    private final NamedParameterJdbcTemplate jdbc;
    private final int previewLimit;

    public ReportPreviewService(ReportRequestSecurityService security, ReportQueryBuilder queryBuilder,
            NamedParameterJdbcTemplate jdbc, @Value("${app.reports.preview-limit:50}") int previewLimit) {
        this.security = security;
        this.queryBuilder = queryBuilder;
        this.jdbc = jdbc;
        this.previewLimit = previewLimit;
    }

    @Transactional(readOnly = true)
    public PreviewResponse preview(ReportRequest request, AppPrincipal principal) {
        long started = System.nanoTime();
        var validated = security.validate(request, principal);
        var built = queryBuilder.build(validated, previewLimit + 1);
        List<Map<String, Object>> found = jdbc.query(built.sql(), built.parameters(), new ColumnMapRowMapper());
        boolean truncated = found.size() > previewLimit;
        List<Map<String, Object>> rows = truncated ? found.subList(0, previewLimit) : found;
        List<PreviewResponse.PreviewColumn> columns = built.columns().stream()
                .map(c -> new PreviewResponse.PreviewColumn(c.id(), header(request, c), c.dataType())).toList();
        // Intentionally log only identifiers, result size and duration; never request
        // filters or
        // returned cell data.
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;
        log.info("report_preview userId={} reportType={} rowCount={} durationMs={}", principal.userId(),
                request.reportType(), rows.size(), elapsedMs);
        return new PreviewResponse(columns, rows, rows.size(), previewLimit, truncated);
    }

    private String header(ReportRequest request, ReportColumn column) {
        return request.columns().stream().filter(c -> c.columnId().equals(column.id())).findFirst()
                .map(c -> c.header() == null ? column.label() : c.header()).orElse(column.label());
    }
}
