package com.waypoint.reportbuilder.repository;

import com.waypoint.reportbuilder.entity.ReportTemplate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, UUID> {
    List<ReportTemplate> findByAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long accountId);

    Optional<ReportTemplate> findByIdAndAccountIdAndDeletedAtIsNull(UUID id, Long accountId);

    List<ReportTemplate> findByAccountIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc();

    Optional<ReportTemplate> findByIdAndAccountIdIsNullAndDeletedAtIsNull(UUID id);
}
