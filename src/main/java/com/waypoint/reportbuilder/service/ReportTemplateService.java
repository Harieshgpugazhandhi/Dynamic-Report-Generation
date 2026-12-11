package com.waypoint.reportbuilder.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.JobResponse;
import com.waypoint.reportbuilder.domain.ReportFormat;
import com.waypoint.reportbuilder.domain.ReportRequest;
import com.waypoint.reportbuilder.domain.SaveTemplateRequest;
import com.waypoint.reportbuilder.domain.TemplateResponse;
import com.waypoint.reportbuilder.entity.ReportTemplate;
import com.waypoint.reportbuilder.repository.ReportTemplateRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportTemplateService {
    private final ReportTemplateRepository templates;
    private final ReportRequestSecurityService requestSecurity;
    private final ReportJobService jobs;
    private final ObjectMapper mapper;

    public ReportTemplateService(ReportTemplateRepository templates, ReportRequestSecurityService requestSecurity,
            ReportJobService jobs, ObjectMapper mapper) {
        this.templates = templates;
        this.requestSecurity = requestSecurity;
        this.jobs = jobs;
        this.mapper = mapper;
    }

    @Transactional
    public TemplateResponse create(SaveTemplateRequest request, AppPrincipal principal) {
        requestSecurity.validate(request.report(), principal);
        Instant now = Instant.now();
        ReportTemplate template = new ReportTemplate();
        template.setId(UUID.randomUUID());
        template.setName(request.name().trim());
        template.setCreatedByUserId(principal.userId());
        template.setAccountId(principal.accountId());
        template.setRequestJson(mapper.valueToTree(request.report()));
        template.setFileFormat(request.format().name());
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        templates.save(template);
        return response(template);
    }

    @Transactional(readOnly = true)
    public List<TemplateResponse> list(AppPrincipal principal) {
        return visibleTemplates(principal).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public TemplateResponse get(UUID templateId, AppPrincipal principal) {
        return response(requireVisible(templateId, principal));
    }

    @Transactional
    public TemplateResponse update(UUID templateId, SaveTemplateRequest request, AppPrincipal principal) {
        requestSecurity.validate(request.report(), principal);
        ReportTemplate template = requireVisible(templateId, principal);
        template.setName(request.name().trim());
        template.setRequestJson(mapper.valueToTree(request.report()));
        template.setFileFormat(request.format().name());
        template.setUpdatedAt(Instant.now());
        templates.save(template);
        return response(template);
    }

    @Transactional
    public void delete(UUID templateId, AppPrincipal principal) {
        ReportTemplate template = requireVisible(templateId, principal);
        template.setDeletedAt(Instant.now());
        template.setUpdatedAt(template.getDeletedAt());
        templates.save(template);
    }

    @Transactional
    public JobResponse run(UUID templateId, AppPrincipal principal) {
        ReportTemplate template = requireVisible(templateId, principal);
        return jobs.createFromStoredRequest(template.getRequestJson(), ReportFormat.valueOf(template.getFileFormat()),
                principal);
    }

    /** Templates belong to the organization. Any user on that account may read, change, run, or delete them. */
    public ReportTemplate requireVisible(UUID templateId, AppPrincipal principal) {
        Optional<ReportTemplate> found = principal.accountId() == null
                ? templates.findByIdAndAccountIdIsNullAndDeletedAtIsNull(templateId)
                : templates.findByIdAndAccountIdAndDeletedAtIsNull(templateId, principal.accountId());
        return found
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report template was not found"));
    }

    private List<ReportTemplate> visibleTemplates(AppPrincipal principal) {
        if (principal.accountId() == null)
            return templates.findByAccountIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc();
        return templates.findByAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(principal.accountId());
    }

    private TemplateResponse response(ReportTemplate template) {
        return new TemplateResponse(template.getId(), template.getName(),
                ReportFormat.valueOf(template.getFileFormat()), readReport(template), template.getCreatedAt(),
                template.getUpdatedAt());
    }

    private ReportRequest readReport(ReportTemplate template) {
        try {
            return mapper.treeToValue(template.getRequestJson(), ReportRequest.class);
        } catch (JsonProcessingException invalid) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Saved template could not be read");
        }
    }
}
