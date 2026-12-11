package com.waypoint.reportbuilder.service;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Next daily occurrence of a local clock time. The stored instant is UTC. */
public final class ScheduleClock {
    private ScheduleClock() {
    }

    public static Instant nextAfter(LocalTime triggerTime, ZoneId zone, Instant after) {
        ZonedDateTime zonedAfter = after.atZone(zone);
        ZonedDateTime candidate = zonedAfter.toLocalDate().atTime(triggerTime).atZone(zone);
        if (!candidate.toInstant().isAfter(after))
            candidate = candidate.plusDays(1);
        return candidate.toInstant();
    }
}
