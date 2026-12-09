package com.nextrisk.dashboard.controller;

import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.ExecutiveDashboardResponse;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.RecommendationResponse;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.RiskMatrixResponse;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.RiskMatrixUpdateRequest;
import com.nextrisk.dashboard.entity.DashboardRecommendation.Status;
import com.nextrisk.dashboard.service.ExecutiveDashboardService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Executive GRC Dashboard: unified KPIs, risk score trend, configurable 5x5 risk matrix,
 * donut breakdowns, top risks, autonomous AI recommendations, recent activity, and CSV export.
 */
@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Executive Dashboard")
@SecurityRequirement(name = "bearerAuth")
public class ExecutiveDashboardController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'PENTESTER', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final ExecutiveDashboardService executive;

    public ExecutiveDashboardController(ExecutiveDashboardService executive) {
        this.executive = executive;
    }

    @GetMapping("/executive")
    @PreAuthorize(READ)
    @Operation(summary = "Unified Executive GRC Dashboard",
            description = "Returns top 4 KPIs, Risk Score Trend, 5x5 Risk Heat Map + calibrated bands, "
                    + "3 donut charts (Risk Status, Inherent Level, Control Effectiveness), Top 5 Risks, "
                    + "AI Recommendations, and Recent Activity. days = 7, 30, or 90.")
    public ExecutiveDashboardResponse executive(@RequestParam(defaultValue = "30") int days) {
        return executive.executiveOverview(days);
    }

    @GetMapping(value = "/executive/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export Executive Dashboard posture and Top Risks as CSV")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "30") int days) {
        byte[] body = ("\uFEFF" + executive.exportExecutiveCsv(days)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-executive-dashboard-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/risk-matrix")
    @PreAuthorize(READ)
    @Operation(summary = "Get 5x5 Risk Assessment Formula & Matrix threshold bands and cell projection")
    public RiskMatrixResponse riskMatrix() {
        return executive.getRiskMatrix();
    }

    @PutMapping("/risk-matrix")
    @PreAuthorize(WRITE)
    @Operation(summary = "Calibrate 5x5 Risk Assessment Formula & Matrix threshold bands (1..25 contiguous)")
    @ApiResponse(responseCode = "400", description = "Bands must cover 1..25 contiguously")
    public RiskMatrixResponse updateRiskMatrix(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RiskMatrixUpdateRequest req) {
        return executive.updateRiskMatrix(jwt.getSubject(), req);
    }

    @GetMapping("/recommendations")
    @PreAuthorize(READ)
    @Operation(summary = "List AI Recommendations (optionally filtered by PENDING, APPLIED, or DISMISSED)")
    public List<RecommendationResponse> recommendations(@RequestParam(required = false) Status status) {
        return executive.listRecommendations(status);
    }

    @PostMapping("/recommendations/generate")
    @PreAuthorize(WRITE)
    @Operation(summary = "Run the autonomous engine to generate fresh AI recommendations from live GRC data")
    public List<RecommendationResponse> generateRecommendations() {
        return executive.generateRecommendations();
    }

    @PostMapping("/recommendations/{id}/apply")
    @PreAuthorize(WRITE)
    @Operation(summary = "Apply an AI Recommendation and log it to Recent Activity")
    @ApiResponse(responseCode = "404", description = "Not found")
    public RecommendationResponse applyRecommendation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id) {
        return executive.applyRecommendation(jwt.getSubject(), id);
    }

    @PostMapping("/recommendations/{id}/dismiss")
    @PreAuthorize(WRITE)
    @Operation(summary = "Dismiss an AI Recommendation")
    @ApiResponse(responseCode = "404", description = "Not found")
    public RecommendationResponse dismissRecommendation(@PathVariable long id) {
        return executive.dismissRecommendation(id);
    }
}
