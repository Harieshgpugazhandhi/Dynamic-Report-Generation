package com.waypoint.reportbuilder.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.JobResponse;
import com.waypoint.reportbuilder.domain.ReportFormat;
import com.waypoint.reportbuilder.domain.ReportRequest;
import com.waypoint.reportbuilder.domain.ReportType;
import com.waypoint.reportbuilder.domain.SaveScheduleRequest;
import com.waypoint.reportbuilder.domain.ScheduleResponse;
import com.waypoint.reportbuilder.domain.UserRole;
import com.waypoint.reportbuilder.entity.AppUser;
import com.waypoint.reportbuilder.entity.ReportSchedule;
import com.waypoint.reportbuilder.entity.ReportTemplate;
import com.waypoint.reportbuilder.error.RequestRejectedException;
import com.waypoint.reportbuilder.repository.AppUserRepository;
import com.waypoint.reportbuilder.repository.ReportJobRepository;
import com.waypoint.reportbuilder.repository.ReportScheduleRepository;
import com.waypoint.reportbuilder.repository.ReportTemplateRepository;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class ReportScheduleService {
    private static final List<String> ACTIVE = List.of("QUEUED", "RUNNING", "CANCEL_REQUESTED");
    private final ReportScheduleRepository schedules;
    private final ReportTemplateRepository templates;
    private final ReportTemplateService templateService;
    private final AppUserRepository users;
    private final ReportJobRepository jobs;
    private final ReportJobService jobService;
    private final ReportRequestSecurityService requestSecurity;
    private final ObjectMapper mapper;
    private final int maxActiveJobs;

    public ReportScheduleService(ReportScheduleRepository schedules, ReportTemplateRepository templates,
            ReportTemplateService templateService, AppUserRepository users, ReportJobRepository jobs,
            ReportJobService jobService, ReportRequestSecurityService requestSecurity, ObjectMapper mapper,
            @Value("${app.jobs.max-active-jobs-per-user:2}") int maxActiveJobs) {
        this.schedules = schedules;
        this.templates = templates;
        this.templateService = templateService;
        this.users = users;
        this.jobs = jobs;
        this.jobService = jobService;
        this.requestSecurity = requestSecurity;
        this.mapper = mapper;
        this.maxActiveJobs = maxActiveJobs;
    }

    @Transactional
    public ScheduleResponse create(SaveScheduleRequest request, AppPrincipal principal) {
        ReportTemplate template = schedulableTemplate(request.templateId(), principal);
        ZoneId zone = requireZone(request.timeZone());
        Instant now = Instant.now();
        ReportSchedule schedule = new ReportSchedule();
        schedule.setId(UUID.randomUUID());
        schedule.setTemplateId(template.getId());
        schedule.setCreatedByUserId(principal.userId());
        schedule.setAccountId(template.getAccountId());
        applyScheduleFields(schedule, request, zone);
        schedule.setNextRunAt(ScheduleClock.nextAfter(request.triggerTime(), zone, now));
        schedule.setCreatedAt(now);
        schedule.setUpdatedAt(now);
        schedules.save(schedule);
        return response(schedule);
    }

    @Transactional(readOnly = true)
    public ScheduleResponse get(UUID scheduleId, AppPrincipal principal) {
        return response(owned(scheduleId, principal));
    }

    @Transactional(readOnly = true)
    public List<ScheduleResponse> list(AppPrincipal principal) {
        List<ReportSchedule> found = principal.accountId() == null
                ? schedules.findByAccountIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc()
                : schedules.findByAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(principal.accountId());
        return found.stream().map(this::response).toList();
    }

    @Transactional
    public ScheduleResponse update(UUID scheduleId, SaveScheduleRequest request, AppPrincipal principal) {
        ReportTemplate template = schedulableTemplate(request.templateId(), principal);
        ZoneId zone = requireZone(request.timeZone());
        ReportSchedule schedule = owned(scheduleId, principal);
        Instant now = Instant.now();
        schedule.setTemplateId(template.getId());
        schedule.setAccountId(template.getAccountId());
        applyScheduleFields(schedule, request, zone);
        schedule.setNextRunAt(ScheduleClock.nextAfter(request.triggerTime(), zone, now));
        schedule.setLastError(null);
        schedule.setUpdatedAt(now);
        schedules.save(schedule);
        return response(schedule);
    }

    @Transactional
    public void delete(UUID scheduleId, AppPrincipal principal) {
        ReportSchedule schedule = owned(scheduleId, principal);
        Instant now = Instant.now();
        schedule.setDeletedAt(now);
        schedule.setUpdatedAt(now);
        schedules.save(schedule);
    }

    @Transactional(readOnly = true)
    public List<UUID> dueIds(Instant now) {
        return schedules.findDueIds(now, PageRequest.of(0, 20));
    }

    /**
     * Inserts one queued job for a due schedule, then moves next_run_at forward. The export poller claims that job.
     */
    @Transactional
    public void fire(UUID scheduleId) {
        ReportSchedule schedule = schedules.lockById(scheduleId).orElse(null);
        Instant now = Instant.now();
        if (schedule == null || schedule.getDeletedAt() != null || schedule.getNextRunAt().isAfter(now))
            return;
        ZoneId zone = ZoneId.of(schedule.getTimeZone());
        ReportTemplate template = templates.findById(schedule.getTemplateId()).orElse(null);
        if (template == null || template.getDeletedAt() != null) {
            skipUntilNextDay(schedule, zone, now, "TEMPLATE_NOT_AVAILABLE");
            return;
        }
        AppUser owner = users.findById(schedule.getCreatedByUserId()).orElse(null);
        Long accountId = owner == null || owner.getAccount() == null ? null : owner.getAccount().getId();
        boolean suspended = owner != null && owner.getAccount() != null
                && !"ACTIVE".equals(owner.getAccount().getStatus());
        if (owner == null || !owner.isActive() || suspended) {
            skipUntilNextDay(schedule, zone, now, "OWNER_NOT_ACTIVE");
            return;
        }
        ReportRequest request;
        ReportFormat format;
        try {
            ReportRequest stored = mapper.treeToValue(template.getRequestJson(), ReportRequest.class);
            request = mergedReport(stored, schedule);
            format = ReportFormat.valueOf(schedule.getFileFormat());
        } catch (JsonProcessingException | IllegalArgumentException invalid) {
            skipUntilNextDay(schedule, zone, now, "INVALID_TEMPLATE");
            return;
        }
        AppPrincipal principal = new AppPrincipal(owner.getId(), accountId, UserRole.valueOf(owner.getRole()),
                owner.getEmail());
        try {
            requestSecurity.validate(request, principal);
        } catch (RequestRejectedException rejected) {
            skipUntilNextDay(schedule, zone, now, rejected.getCode());
            return;
        }
        if (jobs.countByCreatedByUserIdAndStatusIn(owner.getId(), ACTIVE) >= maxActiveJobs) {
            schedule.setLastError("MAX_ACTIVE_JOBS");
            schedule.setNextRunAt(now.plusSeconds(60));
            schedule.setUpdatedAt(now);
            log.info("report_schedule_postponed scheduleId={} reason=MAX_ACTIVE_JOBS", schedule.getId());
            return;
        }
        JobResponse created = jobService.createFromStoredRequest(mapper.valueToTree(request), format, principal);
        schedule.setLastJobId(created.jobId());
        schedule.setLastRunAt(now);
        schedule.setLastError(null);
        schedule.setNextRunAt(ScheduleClock.nextAfter(schedule.getTriggerTime(), zone, now));
        schedule.setUpdatedAt(now);
        schedules.save(schedule);
        log.info("report_schedule_fired scheduleId={} jobId={} nextRunAt={}", schedule.getId(), created.jobId(),
                schedule.getNextRunAt());
    }

    private void skipUntilNextDay(ReportSchedule schedule, ZoneId zone, Instant now, String code) {
        schedule.setLastError(code.length() > 200 ? code.substring(0, 200) : code);
        schedule.setNextRunAt(ScheduleClock.nextAfter(schedule.getTriggerTime(), zone, now));
        schedule.setUpdatedAt(now);
        schedules.save(schedule);
        log.info("report_schedule_skipped scheduleId={} reason={}", schedule.getId(), schedule.getLastError());
    }

    private ReportTemplate schedulableTemplate(UUID templateId, AppPrincipal principal) {
        ReportTemplate template = templateService.requireVisible(templateId, principal);
        AppUser creator = users.findById(template.getCreatedByUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "TEMPLATE_ROLE_FORBIDDEN:The template creator is no longer available"));
        if (!creator.getRole().equals(principal.role().name()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "TEMPLATE_ROLE_FORBIDDEN:A schedule can only use a template created by the same role");
        return template;
    }

    private ReportSchedule owned(UUID scheduleId, AppPrincipal principal) {
        Optional<ReportSchedule> found = principal.accountId() == null
                ? schedules.findByIdAndAccountIdIsNullAndDeletedAtIsNull(scheduleId)
                : schedules.findByIdAndAccountIdAndDeletedAtIsNull(scheduleId, principal.accountId());
        return found
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report schedule was not found"));
    }

    private ZoneId requireZone(String zoneId) {
        try {
            return ZoneId.of(zoneId);
        } catch (DateTimeException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "INVALID_TIME_ZONE:timeZone must be an IANA zone id");
        }
    }

    private void applyScheduleFields(ReportSchedule schedule, SaveScheduleRequest request, ZoneId zone) {
        schedule.setTriggerTime(request.triggerTime());
        schedule.setTimeZone(zone.getId());
        schedule.setFileFormat(request.format().name());
        schedule.setCurrency(requestSecurity.requireCurrency(request.currency()));
        schedule.setReportType(request.reportType() == null ? null : request.reportType().name());
    }

    private static ReportRequest mergedReport(ReportRequest stored, ReportSchedule schedule) {
        ReportType type = schedule.getReportType() == null ? stored.reportType()
                : ReportType.valueOf(schedule.getReportType());
        return new ReportRequest(type, stored.bookingCategories(), stored.columns(), stored.filters(), stored.sort(),
                schedule.getTimeZone(), schedule.getCurrency());
    }

    private ScheduleResponse response(ReportSchedule schedule) {
        ReportType type = schedule.getReportType() == null ? null : ReportType.valueOf(schedule.getReportType());
        return new ScheduleResponse(schedule.getId(), schedule.getTemplateId(), schedule.getTriggerTime(),
                schedule.getTimeZone(), ReportFormat.valueOf(schedule.getFileFormat()), schedule.getCurrency(), type,
                schedule.getNextRunAt(), schedule.getLastRunAt(), schedule.getLastJobId(), schedule.getLastError(),
                schedule.getCreatedAt(), schedule.getUpdatedAt());
    }
}
