package com.waypoint.reportbuilder.api;

import com.waypoint.reportbuilder.auth.AppPrincipal;
import com.waypoint.reportbuilder.domain.SaveScheduleRequest;
import com.waypoint.reportbuilder.domain.ScheduleResponse;
import com.waypoint.reportbuilder.service.ReportScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports/schedules")
@SecurityRequirement(name = "bearerAuth")
public class ReportScheduleController {
    private final ReportScheduleService schedules;

    public ReportScheduleController(ReportScheduleService schedules) {
        this.schedules = schedules;
    }

    @PostMapping
    @Operation(summary = "Create a daily schedule for a saved template")
    public ResponseEntity<ScheduleResponse> create(@Valid @RequestBody SaveScheduleRequest request,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(schedules.create(request, principal));
    }

    @GetMapping
    @Operation(summary = "List schedules for the caller's organization")
    public List<ScheduleResponse> list(@AuthenticationPrincipal AppPrincipal principal) {
        return schedules.list(principal);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one schedule by id")
    public ScheduleResponse get(@PathVariable UUID id, @AuthenticationPrincipal AppPrincipal principal) {
        return schedules.get(id, principal);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a schedule")
    public ScheduleResponse update(@PathVariable UUID id, @Valid @RequestBody SaveScheduleRequest request,
            @AuthenticationPrincipal AppPrincipal principal) {
        return schedules.update(id, request, principal);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Soft-delete a schedule")
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal AppPrincipal principal) {
        schedules.delete(id, principal);
    }
}
