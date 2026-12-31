package com.nextrisk.exceptionwaiver.controller;

import com.nextrisk.auth.service.AuthService;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionFramework;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionSeverity;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionStatus;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.AiGovernanceCheckResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ApprovalQueueCardResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.BatchActionResultResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.CompensatingControlUpdateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.CompensatingMatrixRow;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionCreateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionOverviewResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionPageResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionUpdateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.RejectOpenCapRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.StageUpdateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.TraceabilityTabResponse;
import com.nextrisk.exceptionwaiver.service.RiskExceptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Risk Exceptions & Control Waivers.
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst, IT Manager.
 */
@RestController
@RequestMapping("/api/risk-exceptions")
@Tag(name = "Risk Exceptions & Control Waivers")
@SecurityRequirement(name = "bearerAuth")
public class RiskExceptionController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'IT_MANAGER')";

    private final RiskExceptionService service;

    public RiskExceptionController(RiskExceptionService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, Exception Lifecycle Pipeline, Framework & Severity Breakdown, and Expiry Watchlist")
    public ExceptionOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Exception Register with search, status, framework, severity filters, and pagination")
    public ExceptionPageResponse listExceptions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ExceptionStatus status,
            @RequestParam(required = false) ExceptionFramework framework,
            @RequestParam(required = false) ExceptionSeverity severity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listExceptions(search, status, framework, severity, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Exception Details — 5-step lifecycle bar, justification, compensating control, and linked GRC entities")
    public ExceptionResponse getException(@PathVariable Long id) {
        return service.getException(id);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: + Request Exception (auto-assigns EXC-XXX and submits into approval queue)")
    public ResponseEntity<ExceptionResponse> createException(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ExceptionCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createException(AuthService.userIdFrom(jwt.getSubject()), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update an existing risk exception")
    public ExceptionResponse updateException(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody ExceptionUpdateRequest request) {
        return service.updateException(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a risk exception")
    public ResponseEntity<Void> deleteException(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        service.deleteException(AuthService.userIdFrom(jwt.getSubject()), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stage")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Interactive 5-step Exception Lifecycle stage update")
    public ExceptionResponse updateStage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody StageUpdateRequest request) {
        return service.updateStage(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2 & Modal Footer: Approve Waiver")
    public ExceptionResponse approveWaiver(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.approveWaiver(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/renew")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2 & Modal Footer: Renew (+30 days) — enforces max renewals cap (409 if cap reached)")
    public ExceptionResponse renewWaiver(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.renewWaiver(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/reject-open-cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Reject & Open CAP")
    public ExceptionResponse rejectAndOpenCap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestBody(required = false) RejectOpenCapRequest request) {
        return service.rejectAndOpenCap(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/escalate-cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Escalate to CAP")
    public ExceptionResponse escalateToCap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.escalateToCap(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Revoke & Close")
    public ExceptionResponse revokeAndClose(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.revokeAndClose(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PatchMapping("/{id}/compensating-control")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3 & Modal: Verify Control / Flag Gap toggle on compensating control")
    public ExceptionResponse updateCompensatingControl(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody CompensatingControlUpdateRequest request) {
        return service.updateCompensatingControl(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @GetMapping(value = "/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Modal Footer: Download waiver brief (.md)")
    public ResponseEntity<byte[]> downloadBrief(@PathVariable Long id) {
        ExceptionResponse detail = service.getException(id);
        byte[] body = service.generateWaiverBriefMarkdown(id).getBytes(StandardCharsets.UTF_8);
        String filename = detail.exceptionCode().toLowerCase() + "-waiver-brief.md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/approval-queue")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Approval & Renewal Queue (4-stage executive sign-off chain)")
    public List<ApprovalQueueCardResponse> approvalQueue() {
        return service.approvalQueue();
    }

    @GetMapping("/compensating-controls")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Compensating Controls & Risk Acceptance Matrix")
    public List<CompensatingMatrixRow> compensatingControls() {
        return service.compensatingControlsMatrix();
    }

    @GetMapping("/traceability")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: Cross-Module GRC Traceability Matrix & Audit Trail")
    public TraceabilityTabResponse traceability() {
        return service.traceability();
    }

    @GetMapping("/ai-check")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: AI Risk & Expiry Governance Check")
    public AiGovernanceCheckResponse aiCheck() {
        return service.aiGovernanceCheck();
    }

    @PostMapping("/ai-check/send-reminders")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Send Expiry Reminders")
    public BatchActionResultResponse sendReminders(@AuthenticationPrincipal Jwt jwt) {
        return service.sendExpiryReminders(AuthService.userIdFrom(jwt.getSubject()));
    }

    @PostMapping("/ai-check/auto-create-cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Auto-Create CAP for Overdue Waivers")
    public BatchActionResultResponse autoCreateCap(@AuthenticationPrincipal Jwt jwt) {
        return service.autoCreateCapForOverdue(AuthService.userIdFrom(jwt.getSubject()));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Header: Export Register (CSV)")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = ("\uFEFF" + service.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-risk-exceptions-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
