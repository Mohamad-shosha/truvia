package com.nextrisk.audit.controller;

import com.nextrisk.audit.InternalAuditEnums.AuditFramework;
import com.nextrisk.audit.InternalAuditEnums.AuditStage;
import com.nextrisk.audit.InternalAuditEnums.FindingClassification;
import com.nextrisk.audit.InternalAuditEnums.FindingStatus;
import com.nextrisk.audit.dto.InternalAuditDtos.AiReadinessScannerResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditDetailResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditOverviewResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.FindingCreateRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.FindingResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.FindingUpdateRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.TraceabilityTabResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperCreateRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperResultRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperTestOutcomeResponse;
import com.nextrisk.audit.service.InternalAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal Audits & Assurance Management.
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst.
 */
@RestController
@RequestMapping("/api/internal-audits")
@Tag(name = "Internal Audits & Assurance")
@SecurityRequirement(name = "bearerAuth")
public class InternalAuditController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final InternalAuditService service;

    public InternalAuditController(InternalAuditService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, 5-stage Audit Lifecycle Pipeline, NCR breakdown, and Watchlist Alerts")
    public AuditOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping("/ai-readiness")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: AI Audit Readiness Scanner — certification readiness % and critical blockers")
    public AiReadinessScannerResponse aiReadiness() {
        return service.aiReadinessScanner();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export Audit Report (CSV) button")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = ("\uFEFF" + service.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-internal-audit-report-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    // ─── Tab 1: Audit Plan & Schedule ──────────────────────────────────────────────

    @GetMapping("/audits")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: List internal audits with search, stage, and framework filters")
    public List<AuditResponse> listAudits(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) AuditStage stage,
            @RequestParam(required = false) AuditFramework framework) {
        return service.listAudits(q, stage, framework);
    }

    @GetMapping("/audits/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Audit Details (lifecycle stage, progress, and findings under this audit)")
    public AuditDetailResponse getAudit(@PathVariable long id) {
        return service.getAuditDetail(id);
    }

    @PostMapping("/audits")
    @PreAuthorize(WRITE)
    @Operation(summary = "+ Schedule New Audit (auto-assigns AUD-YYYY-XX)")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<AuditResponse> createAudit(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuditRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAudit(jwt.getSubject(), req));
    }

    @PutMapping("/audits/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update audit details, lifecycle stage step, or completion progress")
    public AuditResponse updateAudit(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody AuditRequest req) {
        return service.updateAudit(jwt.getSubject(), id, req);
    }

    @PostMapping("/audits/{id}/advance-stage")
    @PreAuthorize(WRITE)
    @Operation(summary = "Advance stage button in Audit Details modal")
    public AuditResponse advanceStage(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.advanceAuditStage(jwt.getSubject(), id);
    }

    @GetMapping(value = "/audits/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Export audit brief (.md) button in Audit Details modal")
    public ResponseEntity<byte[]> exportAuditBrief(@PathVariable long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"audit-brief-" + id + ".md\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(service.exportAuditBriefMarkdown(id).getBytes(StandardCharsets.UTF_8));
    }

    @DeleteMapping("/audits/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete an internal audit")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteAudit(@PathVariable long id) {
        service.deleteAudit(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Tab 2: Findings & Non-Conformities (NCR) Register ─────────────────────────

    @GetMapping("/findings")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Audit Findings & Non-Conformities (NCR) Register")
    public List<FindingResponse> listFindings(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) FindingClassification classification,
            @RequestParam(required = false) FindingStatus status,
            @RequestParam(required = false) Long auditId) {
        return service.listFindings(q, classification, status, auditId);
    }

    @GetMapping("/findings/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Finding Details (GRC linkage, root cause, auditor notes)")
    public FindingResponse getFinding(@PathVariable long id) {
        return service.getFinding(id);
    }

    @PostMapping("/findings")
    @PreAuthorize(WRITE)
    @Operation(summary = "Quick log finding (NCR) — auto-assigns FND-XXX")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<FindingResponse> createFinding(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FindingCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createFinding(jwt.getSubject(), req));
    }

    @PutMapping("/findings/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Save notes & workflow status in Finding Details modal")
    public FindingResponse updateFinding(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody FindingUpdateRequest req) {
        return service.updateFinding(jwt.getSubject(), id, req);
    }

    @PostMapping("/findings/{id}/cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "Open CAP / Create CAP task button — assigns CAP-XXX and moves finding to CAP In Progress")
    public FindingResponse openCap(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.openCapForFinding(jwt.getSubject(), id);
    }

    @PostMapping("/findings/{id}/verify-close")
    @PreAuthorize(WRITE)
    @Operation(summary = "Verify & Close / Verify evidence & close NCR button")
    public FindingResponse verifyAndClose(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.verifyAndCloseFinding(jwt.getSubject(), id);
    }

    @GetMapping(value = "/findings/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Export NCR brief (.md) button in Finding Details modal")
    public ResponseEntity<byte[]> exportFindingBrief(@PathVariable long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"ncr-brief-" + id + ".md\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(service.exportFindingBriefMarkdown(id).getBytes(StandardCharsets.UTF_8));
    }

    // ─── Tab 3: Control Testing & Fieldwork Workpapers ─────────────────────────────

    @GetMapping("/workpapers")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Control Testing & Fieldwork Workpapers (optional ?auditId= filter)")
    public List<WorkpaperResponse> listWorkpapers(@RequestParam(required = false) Long auditId) {
        return service.listWorkpapers(auditId);
    }

    @PostMapping("/workpapers")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add a control testing workpaper row to an audit")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<WorkpaperResponse> createWorkpaper(@Valid @RequestBody WorkpaperCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createWorkpaper(req));
    }

    @PostMapping("/workpapers/{id}/result")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3: Pass / Fail (Log NCR) button — recording FAIL automatically logs a Major NCR finding")
    public WorkpaperTestOutcomeResponse recordWorkpaperResult(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody WorkpaperResultRequest req) {
        return service.recordWorkpaperResult(jwt.getSubject(), id, req);
    }

    // ─── Tab 4: GRC Traceability & Governance Log ──────────────────────────────────

    @GetMapping("/traceability")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: End-to-End GRC Assurance Traceability Matrix + Governance Log")
    public TraceabilityTabResponse traceability() {
        return service.traceability();
    }
}
