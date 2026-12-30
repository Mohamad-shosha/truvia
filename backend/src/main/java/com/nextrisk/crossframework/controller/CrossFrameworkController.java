package com.nextrisk.crossframework.controller;

import com.nextrisk.crossframework.CrossFrameworkEnums.EquivalenceType;
import com.nextrisk.crossframework.CrossFrameworkEnums.FrameworkKey;
import com.nextrisk.crossframework.CrossFrameworkEnums.HarmonizationStatus;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.AiHarmonizerRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.AiHarmonizerResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CascadeCorrelationRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CascadeCorrelationResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CascadeTabResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CrossFrameworkOverviewResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CrossWalkComparisonResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.SharedEvidenceRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.SharedEvidenceResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.UcmControlRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.UcmControlResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.UcmPageResponse;
import com.nextrisk.crossframework.service.CrossFrameworkService;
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
 * Cross-Framework Mapping & Control Harmonization (UCM).
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst.
 */
@RestController
@RequestMapping("/api/cross-framework")
@Tag(name = "Cross-Framework Mapping (UCM)")
@SecurityRequirement(name = "bearerAuth")
public class CrossFrameworkController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final CrossFrameworkService service;

    public CrossFrameworkController(CrossFrameworkService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, 5-Framework Coverage bars, Equivalence Mix, and Cascading Gap Alerts")
    public CrossFrameworkOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping("/ucms")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Unified Cross-Walk Matrix (UCM) with search, status/framework/domain/equivalence filters")
    public UcmPageResponse listUcms(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) HarmonizationStatus status,
            @RequestParam(required = false) FrameworkKey framework,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) EquivalenceType equivalence,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.listUcms(q, status, framework, domain, equivalence, page, size);
    }

    @GetMapping("/ucms/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Get a single Unified Control (UCM) mapping")
    public UcmControlResponse getUcm(@PathVariable long id) {
        return service.getUcm(id);
    }

    @PostMapping("/ucms")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: + Map Unified Control (UCM) — auto-assigns UCM-XXX")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<UcmControlResponse> createUcm(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UcmControlRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createUcm(jwt.getSubject(), req));
    }

    @PutMapping("/ucms/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update a Unified Control (UCM) mapping")
    public UcmControlResponse updateUcm(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody UcmControlRequest req) {
        return service.updateUcm(jwt.getSubject(), id, req);
    }

    @DeleteMapping("/ucms/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a Unified Control (UCM) mapping")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteUcm(@PathVariable long id) {
        service.deleteUcm(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/cross-walk")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Framework-to-Framework Cross-Walk Comparator (any pair of ISO, PCI, NIST, SOC 2, CIS)")
    public CrossWalkComparisonResponse compare(
            @RequestParam(defaultValue = "ISO_27001") FrameworkKey source,
            @RequestParam(defaultValue = "PCI_DSS") FrameworkKey target) {
        return service.compareFrameworks(source, target);
    }

    @GetMapping("/evidence")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Shared Evidence & Reuse Ledger")
    public List<SharedEvidenceResponse> listEvidence() {
        return service.listSharedEvidence();
    }

    @PostMapping("/evidence")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add a Shared Evidence artifact to the Reuse Ledger")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "409", description = "Evidence code already exists")
    public ResponseEntity<SharedEvidenceResponse> createEvidence(@Valid @RequestBody SharedEvidenceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createSharedEvidence(req));
    }

    @PostMapping("/evidence/{id}/verify")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3: Verify & Harmonize button — marks evidence VERIFIED and logs harmonization audit event")
    public SharedEvidenceResponse verifyEvidence(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.verifyEvidence(jwt.getSubject(), id);
    }

    @DeleteMapping("/evidence/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a Shared Evidence record")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteEvidence(@PathVariable long id) {
        service.deleteSharedEvidence(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/cascades")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: PenTest, SOC & Risk Multi-Framework Cascade Correlation + Live Audit Log")
    public CascadeTabResponse listCascades() {
        return service.listCascades();
    }

    @PostMapping("/cascades")
    @PreAuthorize(WRITE)
    @Operation(summary = "Record a PenTest / SOC / Threat Intel cascade correlation")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<CascadeCorrelationResponse> createCascade(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CascadeCorrelationRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createCascade(jwt.getSubject(), req));
    }

    @DeleteMapping("/cascades/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a Cascade Correlation record")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteCascade(@PathVariable long id) {
        service.deleteCascade(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/ai-harmonizer/analyze")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: AI Control Harmonizer — semantic overlap analysis & UCM match recommendation")
    public AiHarmonizerResponse analyzeOverlap(@Valid @RequestBody AiHarmonizerRequest req) {
        return service.analyzeOverlap(req);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export Cross-Walk (CSV) button")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = ("\uFEFF" + service.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-cross-framework-ucm-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
