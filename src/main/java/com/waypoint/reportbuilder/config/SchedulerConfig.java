package com.waypoint.reportbuilder.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

@Configuration
public class SchedulerConfig {
    /**
     * Poll, lease recovery, and file cleanup are short tasks. Virtual threads keep them off the report-worker pool. The
     * workers stay platform threads because each export holds one JDBC connection for the whole stream, and that
     * concurrency is capped at four.
     */
    @Bean
    TaskScheduler taskScheduler() {
        SimpleAsyncTaskScheduler scheduler = new SimpleAsyncTaskScheduler();
        scheduler.setVirtualThreads(true);
        scheduler.setThreadNamePrefix("report-scheduler-");
        scheduler.setConcurrencyLimit(3);
        return scheduler;
    }
}
