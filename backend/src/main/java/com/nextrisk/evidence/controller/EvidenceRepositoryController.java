package com.nextrisk.evidence.controller;

import com.nextrisk.evidence.EvidenceRepoEnums.CollectionMethod;
import com.nextrisk.evidence.EvidenceRepoEnums.FrameworkScope;
import com.nextrisk.evidence.EvidenceRepoEnums.ReviewStatus;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.AiVerifierRunResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactCreateRequest;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactDetailResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactPageResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactUpdateRequest;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.EvidenceRepoOverviewResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.PackagesTabResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ScheduleCreateRequest;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ScheduleResponse;
import com.nextrisk.evidence.service.EvidenceRepositoryService;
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
 * Evidence Repository & AI Verification.
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst.
 */
@RestController
@RequestMapping("/api/evidence-repository")
@Tag(name = "Evidence Repository & AI Verification")
@SecurityRequirement(name = "bearerAuth")
public class EvidenceRepositoryController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final EvidenceRepositoryService service;

    public EvidenceRepositoryController(EvidenceRepositoryService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, Framework Coverage, Freshness Health, and AI Evidence Alert Queue")
    public EvidenceRepoOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping("/artifacts")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Evidence Catalog with search, status/framework/collection filters, and pagination")
    public ArtifactPageResponse listArtifacts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ReviewStatus status,
            @RequestParam(required = false) FrameworkScope framework,
            @RequestParam(required = false) CollectionMethod collectionMethod,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.listArtifacts(q, status, framework, collectionMethod, page, size);
    }

    @GetMapping("/artifacts/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Evidence Details & AI Verification (SHA-256, AI checks breakdown, audit trail)")
    public ArtifactDetailResponse getArtifact(@PathVariable long id) {
        return service.getArtifactDetail(id);
    }

    @PostMapping("/artifacts")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Upload New Audit Evidence (+ Upload & Run AI Check, auto-assigns EVD-XXX & SHA-256)")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<ArtifactDetailResponse> createArtifact(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ArtifactCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createArtifact(jwt.getSubject(), req));
    }

    @PutMapping("/artifacts/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Save Notes & Review Status in Evidence Details modal")
    public ArtifactResponse updateArtifact(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody ArtifactUpdateRequest req) {
        return service.updateArtifact(jwt.getSubject(), id, req);
    }

    @DeleteMapping("/artifacts/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete an evidence artifact")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteArtifact(@PathVariable long id) {
        service.deleteArtifact(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/artifacts/{id}/verify-ai")
    @PreAuthorize(WRITE)
    @Operation(summary = "Verify With AI button inside Evidence Details modal")
    public ArtifactDetailResponse verifyWithAi(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.verifyArtifactWithAi(jwt.getSubject(), id);
    }

    @PostMapping("/artifacts/{id}/approve")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Approve Override button on AI Verification Queue card")
    public ArtifactResponse approveOverride(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.approveOverride(jwt.getSubject(), id);
    }

    @PostMapping("/artifacts/{id}/request-resubmission")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Request Resubmission button on AI Verification Queue card")
    public ArtifactResponse requestResubmission(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.requestResubmission(jwt.getSubject(), id);
    }

    @PostMapping("/artifacts/{id}/cap")
    @PreAuthorize(WRITE)
    @Operation(summary = "+ Open CAP Task / + Link To CAP Task button")
    public ArtifactResponse linkCap(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.linkCapTask(jwt.getSubject(), id);
    }

    @GetMapping("/ai-queue")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: AI Verification Queue & Automated Findings")
    public List<ArtifactResponse> aiQueue() {
        return service.listAiQueue();
    }

    @PostMapping("/ai-verifier/run")
    @PreAuthorize(WRITE)
    @Operation(summary = "Run AI Verifier / Re-Run AI Checks button — scans all artifacts for freshness & integrity")
    public AiVerifierRunResponse runAiVerifier() {
        return service.runAiVerifier();
    }

    @GetMapping("/schedules")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Recurring Evidence Freshness & Collection Schedule")
    public List<ScheduleResponse> listSchedules() {
        return service.listSchedules();
    }

    @PostMapping("/schedules")
    @PreAuthorize(WRITE)
    @Operation(summary = "Create a recurring evidence collection schedule (auto-assigns SCH-XX)")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<ScheduleResponse> createSchedule(@Valid @RequestBody ScheduleCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createSchedule(req));
    }

    @PostMapping("/schedules/{id}/trigger")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3: Trigger Collection button — records collection timestamp and advances next due date")
    public ScheduleResponse triggerCollection(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.triggerCollection(jwt.getSubject(), id);
    }

    @DeleteMapping("/schedules/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a collection schedule")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteSchedule(@PathVariable long id) {
        service.deleteSchedule(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/packages")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: Pre-Built Audit Evidence Bundles (PKG-ISO, PKG-PCI, PKG-INT) + Multi-Framework Cross-Mapping")
    public PackagesTabResponse packagesTab() {
        return service.packagesTab();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export Evidence Pack (CSV) or Generate Package CSV (?bundle=ALL|ISO|PCI|INT)")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(defaultValue = "ALL") String bundle) {
        byte[] body = ("\uFEFF" + service.exportCsv(bundle)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-evidence-pack-" + bundle.toLowerCase() + "-"
                                + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
