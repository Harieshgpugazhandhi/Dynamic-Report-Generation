package com.waypoint.reportbuilder.worker;

import com.waypoint.reportbuilder.service.ReportScheduleService;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ReportSchedulePoller {
    private final ReportScheduleService schedules;

    public ReportSchedulePoller(ReportScheduleService schedules) {
        this.schedules = schedules;
    }

    @Scheduled(fixedDelayString = "${app.schedules.poll-interval-ms:30000}")
    public void fireDueSchedules() {
        for (UUID id : schedules.dueIds(Instant.now())) {
            try {
                schedules.fire(id);
            } catch (RuntimeException failure) {
                log.warn("report_schedule_fire_failed scheduleId={} errorType={}", id,
                        failure.getClass().getSimpleName());
            }
        }
    }
}
