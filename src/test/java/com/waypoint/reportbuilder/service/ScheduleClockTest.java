package com.waypoint.reportbuilder.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class ScheduleClockTest {
    private final ZoneId kolkata = ZoneId.of("Asia/Kolkata");

    @Test
    void triggerLaterTodayStaysOnTheSameLocalDate() {
        ZonedDateTime morning = ZonedDateTime.of(2026, 7, 10, 8, 0, 0, 0, kolkata);
        Instant next = ScheduleClock.nextAfter(LocalTime.of(9, 30), kolkata, morning.toInstant());
        assertThat(next).isEqualTo(ZonedDateTime.of(2026, 7, 10, 9, 30, 0, 0, kolkata).toInstant());
    }

    @Test
    void triggerAlreadyPassedMovesToTheNextLocalDay() {
        ZonedDateTime afternoon = ZonedDateTime.of(2026, 7, 10, 18, 0, 0, 0, kolkata);
        Instant next = ScheduleClock.nextAfter(LocalTime.of(9, 30), kolkata, afternoon.toInstant());
        assertThat(next).isEqualTo(ZonedDateTime.of(2026, 7, 11, 9, 30, 0, 0, kolkata).toInstant());
    }
}
