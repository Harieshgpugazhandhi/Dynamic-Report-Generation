package com.waypoint.reportbuilder.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class WorkerConfig {
    @Bean(name = "reportWorkerExecutor")
    ThreadPoolTaskExecutor reportWorkerExecutor(@Value("${app.jobs.worker-core-threads:2}") int core,
            @Value("${app.jobs.worker-max-threads:4}") int max,
            @Value("${app.jobs.worker-queue-capacity:20}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("report-worker-");
        executor.setCorePoolSize(core);
        executor.setMaxPoolSize(max);
        executor.setQueueCapacity(queueCapacity);
        // Never run a large export on the HTTP/scheduler thread when workers are
        // saturated.
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        // Spring initializes the executor bean once through its lifecycle callback.
        return executor;
    }
}
