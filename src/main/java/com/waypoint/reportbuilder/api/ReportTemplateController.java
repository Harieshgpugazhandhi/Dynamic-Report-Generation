package com.waypoint.reportbuilder.api;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.JobResponse;
import com.waypoint.reportbuilder.domain.SaveTemplateRequest;
import com.waypoint.reportbuilder.domain.TemplateResponse;
import com.waypoint.reportbuilder.service.ReportTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports/templates")
@SecurityRequirement(name = "bearerAuth")
public class ReportTemplateController {
    private final ReportTemplateService templates;

    public ReportTemplateController(ReportTemplateService templates) {
        this.templates = templates;
    }

    @PostMapping
    @Operation(summary = "Save a report template")
    public ResponseEntity<TemplateResponse> create(@Valid @RequestBody SaveTemplateRequest request,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templates.create(request, principal));
    }

    @GetMapping
    @Operation(summary = "Get one template or list the caller's templates")
    public Object get(@RequestParam(required = false) UUID templateId,
            @AuthenticationPrincipal AppPrincipal principal) {
        if (templateId == null)
            return templates.list(principal);
        return templates.get(templateId, principal);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a saved template")
    public TemplateResponse update(@PathVariable UUID id, @Valid @RequestBody SaveTemplateRequest request,
            @AuthenticationPrincipal AppPrincipal principal) {
        return templates.update(id, request, principal);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Soft-delete a template")
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal AppPrincipal principal) {
        templates.delete(id, principal);
    }

    @PostMapping("/{id}/run")
    @Operation(summary = "Queue a report job from a saved template")
    public ResponseEntity<JobResponse> run(@PathVariable UUID id, @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.accepted().body(templates.run(id, principal));
    }
}
