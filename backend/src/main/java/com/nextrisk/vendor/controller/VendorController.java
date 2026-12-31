package com.nextrisk.vendor.controller;

import com.nextrisk.auth.service.AuthService;
import com.nextrisk.vendor.VendorEnums.RiskTier;
import com.nextrisk.vendor.VendorEnums.VendorCategory;
import com.nextrisk.vendor.VendorEnums.VendorStatus;
import com.nextrisk.vendor.dto.VendorDtos.ActionAckResponse;
import com.nextrisk.vendor.dto.VendorDtos.AiVendorScanResponse;
import com.nextrisk.vendor.dto.VendorDtos.ArtifactsUpdateRequest;
import com.nextrisk.vendor.dto.VendorDtos.AssessmentRowResponse;
import com.nextrisk.vendor.dto.VendorDtos.ContractRowResponse;
import com.nextrisk.vendor.dto.VendorDtos.StageUpdateRequest;
import com.nextrisk.vendor.dto.VendorDtos.TraceabilityTabResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorCreateRequest;
import com.nextrisk.vendor.dto.VendorDtos.VendorOverviewResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorPageResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorUpdateRequest;
import com.nextrisk.vendor.service.VendorService;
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
 * Third-Party Vendors & Supply Chain Risk (TPRM).
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst, IT Manager.
 */
@RestController
@RequestMapping("/api/vendors")
@Tag(name = "Third-Party Vendors & Supply Chain Risk")
@SecurityRequirement(name = "bearerAuth")
public class VendorController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'IT_MANAGER')";

    private final VendorService service;

    public VendorController(VendorService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, Vendor Risk Tiering & Lifecycle, Supplier Compliance Posture, and AI TPRM Watchlist")
    public VendorOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Vendor Master Register with search, status, framework, tier, category filters, and pagination")
    public VendorPageResponse listVendors(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) VendorStatus status,
            @RequestParam(required = false) String framework,
            @RequestParam(required = false) RiskTier tier,
            @RequestParam(required = false) VendorCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listVendors(search, status, framework, tier, category, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Vendor Details — 4-step lifecycle bar, live posture score, artifacts, sub-processors, linked GRC ecosystem")
    public VendorResponse getVendor(@PathVariable Long id) {
        return service.getVendor(id);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: + Onboard New Third-Party Vendor (auto-assigns VND-XXX)")
    public ResponseEntity<VendorResponse> onboardVendor(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody VendorCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.onboardVendor(AuthService.userIdFrom(jwt.getSubject()), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Update Risk Tier, Vendor Status, Security Posture Score, or vendor profile")
    public VendorResponse updateVendor(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody VendorUpdateRequest request) {
        return service.updateVendor(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a third-party vendor")
    public ResponseEntity<Void> deleteVendor(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        service.deleteVendor(AuthService.userIdFrom(jwt.getSubject()), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stage")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Interactive 4-step TPRM Lifecycle Stage update")
    public VendorResponse updateStage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody StageUpdateRequest request) {
        return service.updateStage(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PatchMapping("/{id}/artifacts")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal & Tab 3: Toggle assurance artifacts verification (ISO 27001, SOC 2, PCI AoC, Signed DPA)")
    public VendorResponse updateArtifacts(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestBody ArtifactsUpdateRequest request) {
        return service.updateArtifacts(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/escalate-risk")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer: Escalate to Risk Register")
    public VendorResponse escalateToRisk(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.escalateToRisk(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/open-cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal Footer & AI Scan: Open Remediation CAP")
    public VendorResponse openRemediationCap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.openRemediationCap(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping(value = "/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Modal Footer: Download Vendor Risk Brief (.md)")
    public ResponseEntity<byte[]> downloadBrief(@PathVariable Long id) {
        VendorResponse detail = service.getVendor(id);
        byte[] body = service.generateVendorBriefMarkdown(id).getBytes(StandardCharsets.UTF_8);
        String filename = detail.vendorCode().toLowerCase() + "-risk-brief.md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/assessments")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Vendor Security Assessments & Questionnaires")
    public List<AssessmentRowResponse> listAssessments() {
        return service.listAssessments();
    }

    @PostMapping("/{id}/assessments/approve")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Approve Assessment")
    public AssessmentRowResponse approveAssessment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.approveAssessment(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/assessments/remind")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2 & AI Scan: Send Reminder")
    public ActionAckResponse sendAssessmentReminder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.sendAssessmentReminder(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping("/contracts")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Contracts, Security SLAs & Assurance Artifacts")
    public List<ContractRowResponse> listContracts() {
        return service.listContracts();
    }

    @PostMapping("/{id}/contracts/flag-renewal")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3 & AI Scan: Flag Renewal / Send Renewal Notice")
    public ActionAckResponse flagRenewal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.flagContractRenewal(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping("/traceability")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: Fourth-Party Concentration Risk Map, Cross-Module GRC Matrix, and Live TPRM Audit Trail")
    public TraceabilityTabResponse traceability() {
        return service.traceability();
    }

    @GetMapping("/ai-scan")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: AI Vendor Risk & Supply Chain Scan")
    public AiVendorScanResponse aiScan() {
        return service.aiScan();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Header: Export TPRM Register (CSV)")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = ("\uFEFF" + service.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-tprm-vendor-register-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
