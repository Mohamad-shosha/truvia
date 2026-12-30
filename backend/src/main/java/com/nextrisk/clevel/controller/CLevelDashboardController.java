package com.nextrisk.clevel.controller;

import com.nextrisk.clevel.CLevelEnums.ApprovalStatus;
import com.nextrisk.clevel.CLevelEnums.HeatmapMode;
import com.nextrisk.clevel.dto.CLevelDtos.AiBoardBriefingResponse;
import com.nextrisk.clevel.dto.CLevelDtos.BoardApprovalRequest;
import com.nextrisk.clevel.dto.CLevelDtos.BoardApprovalResponse;
import com.nextrisk.clevel.dto.CLevelDtos.CLevelOverviewResponse;
import com.nextrisk.clevel.dto.CLevelDtos.ConvergenceRequest;
import com.nextrisk.clevel.dto.CLevelDtos.ConvergenceResponse;
import com.nextrisk.clevel.dto.CLevelDtos.QuadrantResponse;
import com.nextrisk.clevel.dto.CLevelDtos.RegulatoryPostureRequest;
import com.nextrisk.clevel.dto.CLevelDtos.RegulatoryPostureResponse;
import com.nextrisk.clevel.dto.CLevelDtos.ReviewNoteRequest;
import com.nextrisk.clevel.dto.CLevelDtos.ServiceExposureRequest;
import com.nextrisk.clevel.dto.CLevelDtos.ServiceExposureResponse;
import com.nextrisk.clevel.service.CLevelDashboardService;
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
 * C-Level Cyber Risk & Governance Dashboard.
 * Read: Admin, CISO, Exec Mgmt, GRC Analyst.
 * Write / Board Authorizations: Admin, CISO, Exec Mgmt.
 */
@RestController
@RequestMapping("/api/c-level")
@Tag(name = "C-Level Cyber Risk & Governance Dashboard")
@SecurityRequirement(name = "bearerAuth")
public class CLevelDashboardController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'EXEC_MGMT', 'GRC_ANALYST')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'EXEC_MGMT')";

    private final CLevelDashboardService service;

    public CLevelDashboardController(CLevelDashboardService service) {
        this.service = service;
    }

    // ─── Overview, Heatmap Drilldown, AI Briefing & Board Pack Export ──────────────

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "C-Level 6 KPIs, Inherent/Residual 5x5 Heatmaps, Exposure Trajectory, and AI Board Advisor")
    public CLevelOverviewResponse overview(
            @RequestParam(defaultValue = "Q4_2026") String period,
            @RequestParam(required = false) String businessUnit) {
        return service.overview(period, businessUnit);
    }

    @GetMapping("/heatmap/quadrant")
    @PreAuthorize(READ)
    @Operation(summary = "Drill-down modal: Business Services inside a specific 5x5 Heatmap cell (L x I)")
    public QuadrantResponse quadrant(
            @RequestParam(defaultValue = "RESIDUAL") HeatmapMode mode,
            @RequestParam int likelihood,
            @RequestParam int impact,
            @RequestParam(required = false) String businessUnit) {
        return service.quadrantServices(mode, likelihood, impact, businessUnit);
    }

    @PostMapping("/ai-briefing")
    @PreAuthorize(READ)
    @Operation(summary = "Generate AI Board Briefing summary and ROI investment priorities")
    public AiBoardBriefingResponse aiBriefing(@RequestParam(required = false) String businessUnit) {
        return service.generateAiBriefing(businessUnit);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export C-Level Board Pack as CSV")
    public ResponseEntity<byte[]> exportBoardPack(@RequestParam(required = false) String businessUnit) {
        byte[] body = ("\uFEFF" + service.exportBoardPackCsv(businessUnit)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-c-level-board-pack-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    // ─── Tab 1: Business Service Financial Exposure (FAIR / ALE) ───────────────────

    @GetMapping("/services")
    @PreAuthorize(READ)
    @Operation(summary = "List Business Service Financial Exposure (FAIR / ALE) rows")
    public List<ServiceExposureResponse> listServices(@RequestParam(required = false) String businessUnit) {
        return service.listServices(businessUnit);
    }

    @GetMapping("/services/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Inspect Business Service Risk Detail modal (FAIR breakdown, assessment, converged controls)")
    @ApiResponse(responseCode = "404", description = "Not found")
    public ServiceExposureResponse getService(@PathVariable long id) {
        return service.getService(id);
    }

    @PostMapping("/services")
    @PreAuthorize(WRITE)
    @Operation(summary = "Create a Business Service FAIR/ALE exposure entry")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "409", description = "Service code already exists")
    public ResponseEntity<ServiceExposureResponse> createService(@Valid @RequestBody ServiceExposureRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createService(req));
    }

    @PutMapping("/services/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update a Business Service FAIR/ALE exposure entry")
    public ServiceExposureResponse updateService(@PathVariable long id, @Valid @RequestBody ServiceExposureRequest req) {
        return service.updateService(id, req);
    }

    @DeleteMapping("/services/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a Business Service FAIR/ALE exposure entry")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteService(@PathVariable long id) {
        service.deleteService(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/services/{id}/authorize-mitigation")
    @PreAuthorize(WRITE)
    @Operation(summary = "Authorize Risk Mitigation button inside the Business Service Risk Detail modal")
    public ServiceExposureResponse authorizeMitigation(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.authorizeMitigation(jwt.getSubject(), id);
    }

    @GetMapping(value = "/services/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Download Executive Brief (.md) for a Business Service")
    public ResponseEntity<byte[]> downloadBrief(@PathVariable long id) {
        String md = service.buildServiceExecutiveBriefMarkdown(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"executive-risk-brief-" + id + ".md\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(md.getBytes(StandardCharsets.UTF_8));
    }

    // ─── Tab 2: Framework & Regulatory Posture ─────────────────────────────────────

    @GetMapping("/regulatory-posture")
    @PreAuthorize(READ)
    @Operation(summary = "List Board Regulatory & Compliance Posture (Implement Once, Comply Many)")
    public List<RegulatoryPostureResponse> listRegulatoryPosture() {
        return service.listRegulatoryPosture();
    }

    @PostMapping("/regulatory-posture")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add a Framework & Regulatory Posture entry")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<RegulatoryPostureResponse> createRegulatoryPosture(
            @Valid @RequestBody RegulatoryPostureRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRegulatoryPosture(req));
    }

    @PutMapping("/regulatory-posture/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update a Framework & Regulatory Posture entry")
    public RegulatoryPostureResponse updateRegulatoryPosture(
            @PathVariable long id, @Valid @RequestBody RegulatoryPostureRequest req) {
        return service.updateRegulatoryPosture(id, req);
    }

    @DeleteMapping("/regulatory-posture/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a Framework & Regulatory Posture entry")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteRegulatoryPosture(@PathVariable long id) {
        service.deleteRegulatoryPosture(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Tab 3: PenTest <-> SOC <-> GRC Convergence ────────────────────────────────

    @GetMapping("/convergence")
    @PreAuthorize(READ)
    @Operation(summary = "List PenTest <-> SOC <-> GRC Convergence Intelligence rows")
    public List<ConvergenceResponse> listConvergence() {
        return service.listConvergence();
    }

    @PostMapping("/convergence")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add a PenTest <-> SOC <-> GRC Convergence item")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<ConvergenceResponse> createConvergence(@Valid @RequestBody ConvergenceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createConvergence(req));
    }

    @PutMapping("/convergence/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update a PenTest <-> SOC <-> GRC Convergence item")
    public ConvergenceResponse updateConvergence(@PathVariable long id, @Valid @RequestBody ConvergenceRequest req) {
        return service.updateConvergence(id, req);
    }

    @DeleteMapping("/convergence/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a PenTest <-> SOC <-> GRC Convergence item")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteConvergence(@PathVariable long id) {
        service.deleteConvergence(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Tab 4: Board Decisions & Approvals ────────────────────────────────────────

    @GetMapping("/approvals")
    @PreAuthorize(READ)
    @Operation(summary = "List Executive Approval Queue & Risk Appetite Sign-Off items")
    public List<BoardApprovalResponse> listApprovals(@RequestParam(required = false) ApprovalStatus status) {
        return service.listApprovals(status);
    }

    @PostMapping("/approvals")
    @PreAuthorize(WRITE)
    @Operation(summary = "Add an item to the Executive Approval Queue")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "409", description = "Decision code already exists")
    public ResponseEntity<BoardApprovalResponse> createApproval(@Valid @RequestBody BoardApprovalRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createApproval(req));
    }

    @PostMapping("/approvals/{id}/approve")
    @PreAuthorize(WRITE)
    @Operation(summary = "Approve & Sign Off button — authorizes a board governance decision")
    public BoardApprovalResponse approveDecision(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return service.approveDecision(jwt.getSubject(), id);
    }

    @PostMapping("/approvals/{id}/request-review")
    @PreAuthorize(WRITE)
    @Operation(summary = "Request Review button — marks a decision as requiring additional review")
    public BoardApprovalResponse requestReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody(required = false) ReviewNoteRequest req) {
        return service.requestReview(jwt.getSubject(), id, req == null ? null : req.reviewNotes());
    }

    @DeleteMapping("/approvals/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a Board Approval Queue item")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteApproval(@PathVariable long id) {
        service.deleteApproval(id);
        return ResponseEntity.noContent().build();
    }
}
