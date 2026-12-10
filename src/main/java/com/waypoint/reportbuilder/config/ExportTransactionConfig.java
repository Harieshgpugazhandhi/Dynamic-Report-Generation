package com.waypoint.reportbuilder.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class ExportTransactionConfig {
    @Bean
    public PlatformTransactionManager exportTransactionManager(ExportDatabase exportDatabase) {
        DataSourceTransactionManager manager = new DataSourceTransactionManager(exportDatabase.getDataSource());
        manager.setEnforceReadOnly(true);
        return manager;
    }
}
