package com.nextrisk.remediation.controller;

import com.nextrisk.auth.service.AuthService;
import com.nextrisk.remediation.RemediationEnums.CapPriority;
import com.nextrisk.remediation.RemediationEnums.CapStage;
import com.nextrisk.remediation.RemediationEnums.TriggerSource;
import com.nextrisk.remediation.dto.RemediationDtos.AiPrioritizerResponse;
import com.nextrisk.remediation.dto.RemediationDtos.AutoEscalateResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapCreateRequest;
import com.nextrisk.remediation.dto.RemediationDtos.CapDetailResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapOverviewResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapPageResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapUpdateRequest;
import com.nextrisk.remediation.dto.RemediationDtos.EvidenceAttachRequest;
import com.nextrisk.remediation.dto.RemediationDtos.KanbanColumnResponse;
import com.nextrisk.remediation.dto.RemediationDtos.MilestoneCreateRequest;
import com.nextrisk.remediation.dto.RemediationDtos.MilestoneToggleRequest;
import com.nextrisk.remediation.dto.RemediationDtos.RejectCapRequest;
import com.nextrisk.remediation.dto.RemediationDtos.StageTransitionRequest;
import com.nextrisk.remediation.dto.RemediationDtos.TraceabilityTabResponse;
import com.nextrisk.remediation.dto.RemediationDtos.VerificationQueueItemResponse;
import com.nextrisk.remediation.service.RemediationCapService;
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
 * Remediation & CAP (Corrective Action Plans).
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst, IT Manager.
 */
@RestController
@RequestMapping("/api/remediation-caps")
@Tag(name = "Remediation & CAP")
@SecurityRequirement(name = "bearerAuth")
public class RemediationCapController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'IT_MANAGER')";

    private final RemediationCapService service;

    public RemediationCapController(RemediationCapService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, Remediation Lifecycle Pipeline, CAP Sources & Priority Mix, and SLA Escalation Watchlist")
    public CapOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Master CAP Register with search, source, framework, priority, stage filters, and pagination")
    public CapPageResponse listCaps(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TriggerSource source,
            @RequestParam(required = false) String framework,
            @RequestParam(required = false) CapPriority priority,
            @RequestParam(required = false) CapStage stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listCaps(search, source, framework, priority, stage, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: CAP Details — 4-step stage bar, linked GRC context, milestones checklist, and verification evidence")
    public CapDetailResponse getCap(@PathVariable Long id) {
        return service.getCap(id);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: + New CAP Task (auto-assigns CAP-XXX and default milestones)")
    public ResponseEntity<CapDetailResponse> createCap(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CapCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createCap(AuthService.userIdFrom(jwt.getSubject()), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Save Changes on CAP Governance Details (owner, priority, dueDate, rootCauseNotes)")
    public CapDetailResponse updateCap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody CapUpdateRequest request) {
        return service.updateCap(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a CAP task")
    public ResponseEntity<Void> deleteCap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        service.deleteCap(AuthService.userIdFrom(jwt.getSubject()), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stage")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Interactive 4-step CAP Lifecycle Stage transition")
    public CapDetailResponse transitionStage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody StageTransitionRequest request) {
        return service.transitionStage(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/advance-stage")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2 Kanban: Advance Stage button")
    public CapDetailResponse advanceStage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.advanceStage(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PatchMapping("/{id}/milestones/{milestoneId}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Toggle milestone checkbox and auto-recalculate CAP completion %")
    public CapDetailResponse toggleMilestone(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @PathVariable Long milestoneId,
            @RequestBody MilestoneToggleRequest request) {
        return service.toggleMilestone(AuthService.userIdFrom(jwt.getSubject()), id, milestoneId, request);
    }

    @PostMapping("/{id}/milestones")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add a new milestone to a CAP checklist")
    public ResponseEntity<CapDetailResponse> addMilestone(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody MilestoneCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addMilestone(AuthService.userIdFrom(jwt.getSubject()), id, request));
    }

    @PostMapping("/{id}/evidence")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: + Attach verification evidence artifact (PDF, PNG, JSON, LOG, CSV, DOCX)")
    public ResponseEntity<CapDetailResponse> attachEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody EvidenceAttachRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.attachEvidence(AuthService.userIdFrom(jwt.getSubject()), id, request));
    }

    @PostMapping("/{id}/verify-close")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3 & Modal Footer: Verify & Close CAP")
    public CapDetailResponse verifyAndClose(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.verifyAndClose(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3: Reject & Return to Owner")
    public CapDetailResponse rejectAndReturn(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestBody(required = false) RejectCapRequest request) {
        return service.rejectAndReturn(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/escalate")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Escalate SLA")
    public CapDetailResponse escalateSla(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.escalateSla(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping(value = "/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Modal Footer: Download CAP Brief (.md)")
    public ResponseEntity<byte[]> downloadBrief(@PathVariable Long id) {
        CapDetailResponse detail = service.getCap(id);
        byte[] body = service.generateCapBriefMarkdown(id).getBytes(StandardCharsets.UTF_8);
        String filename = detail.capCode().toLowerCase() + "-brief.md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/kanban")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Kanban Workflow Board (4 columns)")
    public List<KanbanColumnResponse> kanban() {
        return service.kanbanBoard();
    }

    @GetMapping("/verification-queue")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: GRC Verification & Remediation Evidence Queue")
    public List<VerificationQueueItemResponse> verificationQueue() {
        return service.verificationQueue();
    }

    @GetMapping("/traceability")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: Cross-Module GRC Traceability Matrix & Audit Log")
    public TraceabilityTabResponse traceability() {
        return service.traceability();
    }

    @GetMapping("/ai-prioritizer")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: AI Remediation Prioritizer & SLA Bottleneck Check")
    public AiPrioritizerResponse aiPrioritizer() {
        return service.aiPrioritizer();
    }

    @PostMapping("/ai-prioritizer/auto-escalate")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Auto-Escalate Overdue CAPs")
    public AutoEscalateResponse autoEscalate(@AuthenticationPrincipal Jwt jwt) {
        return service.autoEscalateOverdue(AuthService.userIdFrom(jwt.getSubject()));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Header: Export CAP Report (CSV)")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = ("\uFEFF" + service.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-remediation-cap-report-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
