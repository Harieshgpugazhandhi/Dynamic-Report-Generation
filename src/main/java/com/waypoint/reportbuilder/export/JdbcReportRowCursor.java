package com.waypoint.reportbuilder.export;

import com.waypoint.reportbuilder.config.ExportDatabase;
import com.waypoint.reportbuilder.service.ActiveReportStatementRegistry;
import com.waypoint.reportbuilder.service.BuiltReportQuery;
import com.waypoint.reportbuilder.service.ReportCancellationService;
import com.waypoint.reportbuilder.service.ReportCancelledException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreatorFactory;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterUtils;
import org.springframework.jdbc.core.namedparam.ParsedSql;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class JdbcReportRowCursor implements ReportRowCursor {
    private final JdbcTemplate jdbc;
    private final ReportCancellationService cancellation;
    private final ActiveReportStatementRegistry activeStatements;
    private final int fetchSize;
    private final int queryTimeoutSeconds;

    public JdbcReportRowCursor(ExportDatabase exportDatabase, ReportCancellationService cancellation,
            ActiveReportStatementRegistry activeStatements, @Value("${app.reports.jdbc-fetch-size:1000}") int fetchSize,
            @Value("${spring.jdbc.template.query-timeout:900}") int queryTimeoutSeconds) {
        this.jdbc = new NamedParameterJdbcTemplate(exportDatabase.getDataSource()).getJdbcTemplate();
        this.cancellation = cancellation;
        this.activeStatements = activeStatements;
        this.fetchSize = fetchSize;
        this.queryTimeoutSeconds = queryTimeoutSeconds;
    }

    @Override
    public long stream(UUID jobId, BuiltReportQuery query, Consumer<List<Object>> rowConsumer) {
        ParsedSql parsed = NamedParameterUtils.parseSqlStatement(query.sql());
        String sql = NamedParameterUtils.substituteNamedParameters(parsed, query.parameters());
        Object[] values = NamedParameterUtils.buildValueArray(parsed, query.parameters(), null);
        List<SqlParameter> declared = NamedParameterUtils.buildSqlParameterList(parsed, query.parameters());
        // Preview uses this factory. It expands IN-lists (account, category) into one typed
        // placeholder each. Binding the whole list as one value makes PostgreSQL reject the SQL.
        PreparedStatementCreatorFactory factory = new PreparedStatementCreatorFactory(sql, declared);
        factory.setResultSetType(ResultSet.TYPE_FORWARD_ONLY);
        return jdbc.execute((Connection conn) -> {
            // fetchSize is honoured only on a transactional connection (auto-commit off), which the
            // export transaction provides. PostgreSQL then sends rows in batches instead of one list.
            try (PreparedStatement ps = factory.newPreparedStatementCreator(values).createPreparedStatement(conn)) {
                ps.setFetchSize(fetchSize);
                ps.setQueryTimeout(queryTimeoutSeconds);
                activeStatements.register(jobId, ps);
                try {
                    if (cancellation.isCancellationRequested(jobId)) {
                        throw new ReportCancelledException();
                    }
                } catch (RuntimeException preflightFailure) {
                    activeStatements.unregister(jobId, ps);
                    throw preflightFailure;
                }
                try (ResultSet rs = ps.executeQuery()) {
                    long count = 0;
                    int columnCount = rs.getMetaData().getColumnCount();
                    long exportStarted = System.nanoTime();
                    while (rs.next()) {
                        if (count % fetchSize == 0 && cancellation.isCancellationRequested(jobId)) {
                            throw new ReportCancelledException();
                        }
                        List<Object> row = new ArrayList<>(columnCount);
                        for (int col = 1; col <= columnCount; col++) {
                            row.add(rs.getObject(col));
                        }
                        rowConsumer.accept(row);
                        count++;
                        if (count % 100000 == 0) {
                            long elapsedMs = (System.nanoTime() - exportStarted) / 1_000_000;
                            log.info("report_export_progress jobId={} rowsWritten={} elapsedMs={}", jobId, count,
                                    elapsedMs);
                        }
                    }
                    return count;
                } finally {
                    activeStatements.unregister(jobId, ps);
                }
            }
        });
    }
}
