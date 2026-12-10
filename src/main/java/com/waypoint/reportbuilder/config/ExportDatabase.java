package com.waypoint.reportbuilder.config;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.stereotype.Component;

/**
 * Connections for full CSV/XLSX exports. This is not a Spring DataSource bean, so the API keeps the primary pool. At
 * most one connection per report worker is held until the file is finished.
 */
@Component
public class ExportDatabase implements AutoCloseable {
    private final HikariDataSource dataSource;

    public ExportDatabase(DataSourceProperties properties, @Value("${app.jobs.worker-max-threads:4}") int maxPoolSize) {
        HikariDataSource pool = properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
        pool.setPoolName("WaypointExportPool");
        pool.setMaximumPoolSize(maxPoolSize);
        pool.setMinimumIdle(0);
        pool.setConnectionTimeout(30_000);
        pool.setIdleTimeout(600_000);
        pool.setMaxLifetime(1_800_000);
        pool.setKeepaliveTime(300_000);
        pool.setConnectionInitSql("SET lock_timeout = '10s'");
        this.dataSource = pool;
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    @Override
    @PreDestroy
    public void close() {
        dataSource.close();
    }
}
