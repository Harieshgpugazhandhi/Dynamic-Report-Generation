package com.waypoint.reportbuilder.service;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Tracks active JDBC statements so cancellation can interrupt a blocked database fetch.
 */
@Component
@Slf4j
public class ActiveReportStatementRegistry {
    private final ConcurrentMap<UUID, Set<Statement>> activeStatements = new ConcurrentHashMap<>();

    public void register(UUID jobId, Statement statement) {
        activeStatements.compute(jobId, (ignored, statements) -> {
            Set<Statement> current = statements == null ? ConcurrentHashMap.newKeySet() : statements;
            current.add(statement);
            return current;
        });
    }

    public void unregister(UUID jobId, Statement statement) {
        activeStatements.computeIfPresent(jobId, (ignored, statements) -> {
            statements.remove(statement);
            return statements.isEmpty() ? null : statements;
        });
    }

    public void cancel(UUID jobId) {
        Set<Statement> statements = activeStatements.get(jobId);
        if (statements == null)
            return;
        for (Statement statement : statements) {
            try {
                statement.cancel(); // PostgreSQL JDBC sends cancellation out-of-band; the worker owns cleanup.
            } catch (SQLException failure) {
                log.warn("report_statement_cancel_failed jobId={} errorType={}", jobId,
                        failure.getClass().getSimpleName());
            }
        }
        log.info("report_statement_cancel_signalled jobId={} activeStatements={}", jobId, statements.size());
    }
}
