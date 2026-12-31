package com.nextrisk.controllibrary.controller;

import com.nextrisk.controllibrary.ControlLibraryEnums.AnnexTheme;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlType;
import com.nextrisk.controllibrary.ControlLibraryEnums.CybersecurityConcept;
import com.nextrisk.controllibrary.ControlLibraryEnums.ImplementationStatus;
import com.nextrisk.controllibrary.ControlLibraryEnums.JustificationReason;
import com.nextrisk.controllibrary.ControlLibraryEnums.SecurityDomain;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlDetailResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlPageResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlRequest;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ApplicabilityToggleRequest;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ApplicabilityToggleResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AttributeMatrixRow;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ControlLibraryOverviewResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.CrossFrameworkRow;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.EvidenceArtifactResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.EvidenceAttachRequest;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.SoaPageResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.SoaSummaryResponse;
import com.nextrisk.controllibrary.service.ControlLibraryService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * ISO/IEC 27001:2022 Annex A Control Library & Statement of Applicability (SoA).
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst.
 */
@RestController
@RequestMapping("/api/control-library")
@Tag(name = "Control Library (Annex A)")
@SecurityRequirement(name = "bearerAuth")
public class ControlLibraryController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final ControlLibraryService service;

    public ControlLibraryController(ControlLibraryService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPI cards and 4 Annex A Theme progress cards (A.5, A.6, A.7, A.8)")
    public ControlLibraryOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping("/controls")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Annex A Master Catalog with search, status/applicability/theme filters, and pagination")
    public AnnexControlPageResponse listControls(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ImplementationStatus status,
            @RequestParam(required = false) Boolean applicable,
            @RequestParam(required = false) AnnexTheme theme,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.listControls(q, status, applicable, theme, page, size);
    }

    @GetMapping("/controls/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Control Details & Evidence (full control record + linked evidence artifacts)")
    @ApiResponse(responseCode = "404", description = "Not found")
    public AnnexControlDetailResponse getControl(@PathVariable long id) {
        return service.getControlDetail(id);
    }

    @PostMapping("/controls")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: + Add Control (register Annex A or custom control into live catalog & SoA)")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "409", description = "Control ID already exists")
    public ResponseEntity<AnnexControlResponse> createControl(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AnnexControlRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createControl(jwt.getSubject(), req));
    }

    @PutMapping("/controls/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Save changes in Control Details & Evidence modal")
    public AnnexControlResponse updateControl(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody AnnexControlRequest req) {
        return service.updateControl(jwt.getSubject(), id, req);
    }

    @DeleteMapping("/controls/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a control from the catalog")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteControl(@PathVariable long id) {
        service.deleteControl(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/controls/{id}/applicability")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Live SoA applicability toggle (YES/NO) with recalculated readiness %")
    public ApplicabilityToggleResponse toggleApplicability(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ApplicabilityToggleRequest req) {
        return service.toggleApplicability(jwt.getSubject(), id, req);
    }

    @PostMapping("/controls/{id}/cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "+ Create CAP task button inside Control Details modal")
    public AnnexControlResponse createCap(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.createCapTask(jwt.getSubject(), id);
    }

    @PostMapping("/controls/{id}/evidence")
    @PreAuthorize(WRITE)
    @Operation(summary = "+ Attach evidence artifact inside Control Details modal")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<EvidenceArtifactResponse> attachEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody EvidenceAttachRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.attachEvidence(jwt.getSubject(), id, req));
    }

    @DeleteMapping("/evidence/{evidenceId}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Remove an evidence artifact from a control")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteEvidence(@PathVariable long evidenceId) {
        service.deleteEvidence(evidenceId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/soa")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Statement of Applicability (SoA) table with justification reason filter counts")
    public SoaPageResponse listSoa(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) JustificationReason reason,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.listSoa(q, reason, page, size);
    }

    @GetMapping("/soa/summary")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Generate SoA Report (Statement of Applicability Executive Summary)")
    public SoaSummaryResponse soaSummary() {
        return service.soaSummary();
    }

    @GetMapping(value = "/soa/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Download full SoA (CSV) button")
    public ResponseEntity<byte[]> exportSoa() {
        byte[] body = ("\uFEFF" + service.exportSoaCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-iso27001-soa-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/cross-framework")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Cross-Framework Control Mapping (ISO 27001 <-> PCI-DSS v4.0 <-> NIST CSF 2.0)")
    public List<CrossFrameworkRow> crossFramework(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ImplementationStatus status) {
        return service.listCrossFramework(q, status);
    }

    @GetMapping("/attributes")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: ISO/IEC 27001:2022 Official Control Attributes Matrix")
    public List<AttributeMatrixRow> attributesMatrix(
            @RequestParam(required = false) ControlType controlType,
            @RequestParam(required = false) CybersecurityConcept cybersecurityConcept,
            @RequestParam(required = false) SecurityDomain securityDomain,
            @RequestParam(required = false) String q) {
        return service.listAttributesMatrix(controlType, cybersecurityConcept, securityDomain, q);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export CSV button — downloads full Annex A Master Control Catalog")
    public ResponseEntity<byte[]> exportCatalog() {
        byte[] body = ("\uFEFF" + service.exportCatalogCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-control-library-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
