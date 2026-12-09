package com.nextrisk.compliance.controller;

import com.nextrisk.compliance.ComplianceEnums.ComplianceFramework;
import com.nextrisk.compliance.ComplianceEnums.ComplianceStatus;
import com.nextrisk.compliance.ComplianceEnums.EvidenceVerificationStatus;
import com.nextrisk.compliance.ComplianceEnums.GapSeverity;
import com.nextrisk.compliance.dto.ComplianceDtos.AiGapMapperRunResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistItemCreateRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistItemResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistToggleRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistToggleResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ComplianceOverviewResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlDetailResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlPageResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.CrossMappingListResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.CrossMappingRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.CrossMappingResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.EscalateCapRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.EvidenceCreateRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.EvidenceResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.EvidenceStatusRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.OpenGapsPageResponse;
import com.nextrisk.compliance.entity.ComplianceEvidence;
import com.nextrisk.compliance.service.ComplianceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.ContentDisposition;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Compliance (ISO 27001:2022 & PCI-DSS v4.0) module.
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst.
 */
@RestController
@RequestMapping("/api/compliance")
@Tag(name = "Compliance (ISO 27001 & PCI-DSS)")
@SecurityRequirement(name = "bearerAuth")
public class ComplianceController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final ComplianceService compliance;

    public ComplianceController(ComplianceService compliance) {
        this.compliance = compliance;
    }

    // ─── Overview & AI Gap Mapper ──────────────────────────────────────────────────

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Compliance KPIs, ISO 27001 themes, PCI-DSS requirements, and Audit Readiness & AI Queue")
    public ComplianceOverviewResponse overview() {
        return compliance.overview();
    }

    @PostMapping("/ai-gap-mapper/run")
    @PreAuthorize(WRITE)
    @Operation(summary = "Run AI Gap Mapper to scan controls/evidence and refresh anomaly alerts")
    public AiGapMapperRunResponse runAiGapMapper() {
        return compliance.runAiGapMapper();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export Compliance Framework & Gap Register as CSV")
    public ResponseEntity<byte[]> export() {
        byte[] body = ("\uFEFF" + compliance.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-compliance-report-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    // ─── Framework & Gap Register (Tab 1 + Modals) ─────────────────────────────────

    @GetMapping("/controls")
    @PreAuthorize(READ)
    @Operation(summary = "List compliance controls & gaps with search, filters, and pagination")
    public ControlPageResponse listControls(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ComplianceStatus status,
            @RequestParam(required = false) ComplianceFramework framework,
            @RequestParam(required = false) GapSeverity severity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return compliance.listControls(q, status, framework, severity, page, size);
    }

    @GetMapping("/controls/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Get compliance control details, cross-module traceability, and attached evidence")
    @ApiResponse(responseCode = "404", description = "Not found")
    public ControlDetailResponse getControl(@PathVariable long id) {
        return compliance.getControl(id);
    }

    @PostMapping("/controls")
    @PreAuthorize(WRITE)
    @Operation(summary = "Log a new ISO 27001 or PCI-DSS compliance control / gap")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "409", description = "Control code already exists")
    public ResponseEntity<ControlResponse> createControl(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ControlRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(compliance.createControl(jwt.getSubject(), req));
    }

    @PutMapping("/controls/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update a compliance control assessment (status, gap details, traceability)")
    public ControlResponse updateControl(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ControlRequest req) {
        return compliance.updateControl(jwt.getSubject(), id, req);
    }

    @DeleteMapping("/controls/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a compliance control record")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteControl(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        compliance.deleteControl(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/controls/{id}/escalate-cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "Escalate a compliance control gap to a Remediation CAP task")
    public ControlResponse escalateToCap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody(required = false) EscalateCapRequest req) {
        return compliance.escalateToCap(jwt.getSubject(), id, req);
    }

    // ─── Open Gaps & Remediation CAP (Tab 3) ───────────────────────────────────────

    @GetMapping("/gaps")
    @PreAuthorize(READ)
    @Operation(summary = "List open compliance gaps (Partial & Non-Compliant) ordered by severity with summary counts")
    public OpenGapsPageResponse listOpenGaps(
            @RequestParam(required = false) GapSeverity severity,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return compliance.listOpenGaps(severity, q, page, size);
    }

    @PostMapping("/gaps/{id}/remediate")
    @PreAuthorize(WRITE)
    @Operation(summary = "Mark an open compliance gap as Remediated (Compliant)")
    public ControlResponse markRemediated(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return compliance.markRemediated(jwt.getSubject(), id);
    }

    // ─── Compliance Evidence ───────────────────────────────────────────────────────

    @GetMapping("/controls/{controlId}/evidence")
    @PreAuthorize(READ)
    @Operation(summary = "List evidence artifacts attached to a control")
    public List<EvidenceResponse> listEvidence(@PathVariable long controlId) {
        return compliance.listEvidence(controlId);
    }

    @PostMapping("/controls/{controlId}/evidence")
    @PreAuthorize(WRITE)
    @Operation(summary = "Quick-attach an evidence artifact by filename/metadata")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<EvidenceResponse> addEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long controlId,
            @Valid @RequestBody EvidenceCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compliance.addEvidenceMetadata(jwt.getSubject(), controlId, req));
    }

    @PostMapping(value = "/evidence/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(WRITE)
    @Operation(summary = "Upload a compliance evidence file (PDF, PNG, JPG, CSV up to 25MB) and link to a control")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<EvidenceResponse> uploadEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam long controlId,
            @RequestParam String artifactName,
            @RequestParam(defaultValue = "PENDING_REVIEW") EvidenceVerificationStatus verificationStatus,
            @RequestParam(required = false) String notes,
            @RequestPart(name = "file", required = false) MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compliance.uploadEvidence(jwt.getSubject(), controlId, artifactName, verificationStatus, notes, file));
    }

    @PatchMapping("/evidence/{evidenceId}/status")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update evidence verification status (VERIFIED, PENDING_REVIEW, REJECTED)")
    public EvidenceResponse updateEvidenceStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long evidenceId,
            @Valid @RequestBody EvidenceStatusRequest req) {
        return compliance.updateEvidenceStatus(jwt.getSubject(), evidenceId, req);
    }

    @GetMapping("/evidence/{evidenceId}/download")
    @PreAuthorize(READ)
    @Operation(summary = "Download an uploaded compliance evidence file")
    public ResponseEntity<byte[]> downloadEvidence(@PathVariable long evidenceId) {
        ComplianceEvidence ev = compliance.getEvidenceWithFile(evidenceId);
        String filename = ev.getFileName() != null ? ev.getFileName() : ev.getArtifactName();
        MediaType mediaType = ev.getContentType() != null
                ? MediaType.parseMediaType(ev.getContentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(ev.getFileData());
    }

    @DeleteMapping("/evidence/{evidenceId}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete an evidence artifact")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteEvidence(@PathVariable long evidenceId) {
        compliance.deleteEvidence(evidenceId);
        return ResponseEntity.noContent().build();
    }

    // ─── ISO <-> PCI Cross-Mapping Matrix (Tab 2) ──────────────────────────────────

    @GetMapping("/cross-mappings")
    @PreAuthorize(READ)
    @Operation(summary = "Get ISO/IEC 27001:2022 <-> PCI-DSS v4.0 Cross-Mapping Matrix and coverage summary")
    public CrossMappingListResponse listCrossMappings(
            @RequestParam(required = false) ComplianceStatus coverageStatus,
            @RequestParam(required = false) String q) {
        return compliance.listCrossMappings(coverageStatus, q);
    }

    @PostMapping("/cross-mappings")
    @PreAuthorize(WRITE)
    @Operation(summary = "Create an ISO <-> PCI cross-mapping entry")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<CrossMappingResponse> createCrossMapping(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CrossMappingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compliance.createCrossMapping(jwt.getSubject(), req));
    }

    @PutMapping("/cross-mappings/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update an ISO <-> PCI cross-mapping entry")
    public CrossMappingResponse updateCrossMapping(
            @PathVariable long id,
            @Valid @RequestBody CrossMappingRequest req) {
        return compliance.updateCrossMapping(id, req);
    }

    @DeleteMapping("/cross-mappings/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete an ISO <-> PCI cross-mapping entry")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteCrossMapping(@PathVariable long id) {
        compliance.deleteCrossMapping(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Audit Readiness Checklist (Tab 4) ─────────────────────────────────────────

    @GetMapping("/checklist")
    @PreAuthorize(READ)
    @Operation(summary = "Get External Audit Readiness Checklist grouped by category with overall readiness %")
    public ChecklistResponse getChecklist() {
        return compliance.getChecklist();
    }

    @PostMapping("/checklist")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add an item to the Audit Readiness Checklist")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<ChecklistItemResponse> createChecklistItem(
            @Valid @RequestBody ChecklistItemCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(compliance.createChecklistItem(req));
    }

    @PatchMapping("/checklist/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Toggle a checklist item completed state and return recalculated Audit Readiness %")
    public ChecklistToggleResponse toggleChecklistItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ChecklistToggleRequest req) {
        return compliance.toggleChecklistItem(jwt.getSubject(), id, req.completed());
    }

    @DeleteMapping("/checklist/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a checklist item")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteChecklistItem(@PathVariable long id) {
        compliance.deleteChecklistItem(id);
        return ResponseEntity.noContent().build();
    }
}
