package com.waypoint.reportbuilder.config;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class ExportTransactionConfig {
    /**
     * API and JPA repositories look up a manager named {@code transactionManager}. Defining
     * {@link #exportTransactionManager} suppresses Boot's auto-configured manager, so this bean has to exist explicitly.
     */
    @Bean(name = "transactionManager")
    @Primary
    public PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }

    @Bean
    public PlatformTransactionManager exportTransactionManager(ExportDatabase exportDatabase) {
        DataSourceTransactionManager manager = new DataSourceTransactionManager(exportDatabase.getDataSource());
        manager.setEnforceReadOnly(true);
        return manager;
    }
}
