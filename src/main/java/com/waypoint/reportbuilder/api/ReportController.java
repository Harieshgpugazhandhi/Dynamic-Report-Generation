package com.waypoint.reportbuilder.api;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.*;
import com.waypoint.reportbuilder.registry.ReportColumnRegistry;
import com.waypoint.reportbuilder.service.ReportJobService;
import com.waypoint.reportbuilder.service.ReportPreviewService;
import com.waypoint.reportbuilder.service.ReportRequestSecurityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reports")
@SecurityRequirement(name = "bearerAuth")
public class ReportController {
    private final ReportColumnRegistry registry;
    private final ReportPreviewService previewService;
    private final ReportJobService jobService;
    private final ReportRequestSecurityService requestSecurity;

    public ReportController(ReportColumnRegistry registry, ReportPreviewService previewService,
            ReportJobService jobService, ReportRequestSecurityService requestSecurity) {
        this.registry = registry;
        this.previewService = previewService;
        this.jobService = jobService;
        this.requestSecurity = requestSecurity;
    }

    @GetMapping("/metadata")
    @Operation(summary = "Discover report types, categories, columns and filters")
    public ReportMetadata metadata(@AuthenticationPrincipal AppPrincipal principal) {
        return registry.metadata(principal.role(), requestSecurity.supportedCurrencies());
    }

    @PostMapping("/preview")
    @Operation(summary = "Preview the first 50 matching report rows")
    public PreviewResponse preview(@Valid @RequestBody ReportRequest request,
            @AuthenticationPrincipal AppPrincipal principal) {
        return previewService.preview(request, principal);
    }

    @PostMapping("/jobs")
    @Operation(summary = "Queue an asynchronous CSV or XLSX report")
    public ResponseEntity<JobResponse> createJob(@Valid @RequestBody CreateReportJobRequest request,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.accepted().body(jobService.create(request, principal));
    }

    @GetMapping("/jobs/{jobId}")
    @Operation(summary = "Get the status of a report job")
    public JobResponse status(@PathVariable UUID jobId, @AuthenticationPrincipal AppPrincipal principal) {
        return jobService.status(jobId, principal);
    }

    @DeleteMapping("/jobs/{jobId}")
    @Operation(summary = "Cancel a queued or running report (job/audit row is retained)")
    public JobResponse cancel(@PathVariable UUID jobId, @AuthenticationPrincipal AppPrincipal principal) {
        return jobService.cancel(jobId, principal);
    }

    @GetMapping("/jobs/{jobId}/download")
    @Operation(summary = "Download a completed report before its expiry")
    public ResponseEntity<Resource> download(@PathVariable UUID jobId, @AuthenticationPrincipal AppPrincipal principal)
            throws IOException {
        ReportJobService.DownloadFile download = jobService.download(jobId, principal);
        FileSystemResource resource = new FileSystemResource(download.path());
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(download.contentType()))
                .contentLength(resource.contentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.filename(), StandardCharsets.UTF_8).build().toString())
                .cacheControl(CacheControl.noStore()).body(resource);
    }
}
