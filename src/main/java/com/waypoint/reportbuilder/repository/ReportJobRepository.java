package com.waypoint.reportbuilder.repository;

import com.waypoint.reportbuilder.entity.ReportJob;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportJobRepository extends JpaRepository<ReportJob, UUID> {
    long countByCreatedByUserIdAndStatusIn(Long userId, java.util.Collection<String> statuses);

    Optional<ReportJob> findByIdAndCreatedByUserId(UUID id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from ReportJob j where j.id = :id and j.createdByUserId = :userId")
    Optional<ReportJob> lockByIdAndCreatedByUserId(@Param("id") UUID id, @Param("userId") Long userId);

    @Query("select j.status from ReportJob j where j.id = :id")
    Optional<String> findStatusById(@Param("id") UUID id);

    @Modifying
    @Query(value = "UPDATE report_jobs SET worker_lease_until = now() + (:leaseMinutes * interval '1 minute') WHERE id = :id AND status = 'RUNNING'", nativeQuery = true)
    int refreshWorkerLease(@Param("id") UUID id, @Param("leaseMinutes") int leaseMinutes);

    List<ReportJob> findTop200ByStatusAndFileExpiresAtBeforeAndFilePathIsNotNull(String status, Instant now);
}
