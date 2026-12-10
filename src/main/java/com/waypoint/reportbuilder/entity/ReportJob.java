package com.waypoint.reportbuilder.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "report_jobs")
public class ReportJob {
    @Id
    private UUID id;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(name = "created_by_role", nullable = false, length = 30)
    private String createdByRole;

    @Column(name = "account_id")
    private Long accountId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "request_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode requestJson;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "file_format", nullable = false, length = 10)
    private String fileFormat;

    @Column(name = "file_path", length = 1000)
    private String filePath;

    @Column(name = "row_count")
    private Long rowCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "file_expires_at")
    private Instant fileExpiresAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Column(name = "error_detail", length = 500)
    private String errorDetail;

    @Column(name = "worker_lease_until")
    private Instant workerLeaseUntil;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Version
    private long version;
}
