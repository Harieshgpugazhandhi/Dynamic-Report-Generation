package com.waypoint.reportbuilder.repository;

import com.waypoint.reportbuilder.entity.ReportSchedule;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportScheduleRepository extends JpaRepository<ReportSchedule, UUID> {
    List<ReportSchedule> findByAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long accountId);

    Optional<ReportSchedule> findByIdAndAccountIdAndDeletedAtIsNull(UUID id, Long accountId);

    List<ReportSchedule> findByAccountIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc();

    Optional<ReportSchedule> findByIdAndAccountIdIsNullAndDeletedAtIsNull(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ReportSchedule s where s.id = :id")
    Optional<ReportSchedule> lockById(@Param("id") UUID id);

    @Query("""
            select s.id from ReportSchedule s
            where s.deletedAt is null and s.nextRunAt <= :now
            order by s.nextRunAt
            """)
    List<UUID> findDueIds(@Param("now") Instant now, Pageable pageable);
}
