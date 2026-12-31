package com.nextrisk.clevel.dto;

import com.nextrisk.clevel.CLevelEnums.AppetiteStatus;
import com.nextrisk.clevel.CLevelEnums.ApprovalStatus;
import com.nextrisk.clevel.CLevelEnums.CriticalityTier;
import com.nextrisk.clevel.CLevelEnums.GovernanceType;
import com.nextrisk.clevel.CLevelEnums.HeatmapMode;
import com.nextrisk.clevel.CLevelEnums.RiskSeverity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class CLevelDtos {

    private CLevelDtos() {
    }

    // ─── Overview (Top 6 KPIs + 5x5 Heatmap + Trajectory + AI Board Advisor) ──────

    public record HeatmapCellDto(int likelihood, int impact, int serviceCount) {
    }

    public record TrajectoryPoint(
            String label,
            BigDecimal residualAleMillions,
            int cyberPosturePct,
            int compliancePct) {
    }

    public record BoardAdvisorItem(
            int rank,
            String priority,
            String title,
            String description,
            BigDecimal estimatedInvestmentUsd,
            BigDecimal estimatedAleReductionUsd) {
    }

    public record CLevelOverviewResponse(
            String period,
            String businessUnit,
            List<String> availableBusinessUnits,
            int enterpriseCyberPostureScore,
            BigDecimal totalResidualAleUsd,
            BigDecimal totalInherentAleUsd,
            int aleReductionPct,
            long servicesAboveAppetiteCount,
            long totalServicesCount,
            BigDecimal appetiteThresholdUsd,
            int unifiedComplianceReadinessPct,
            int iso27001ReadinessPct,
            int pciDssReadinessPct,
            double mttrDays,
            long activeKevsCount,
            long criticalPentestCount,
            int governanceAuditReadinessPct,
            long pendingSignOffCount,
            List<HeatmapCellDto> inherentHeatmap,
            List<HeatmapCellDto> residualHeatmap,
            List<TrajectoryPoint> trajectory,
            List<BoardAdvisorItem> aiBoardAdvisor) {
    }

    public record QuadrantServiceItem(
            Long id,
            String serviceCode,
            String serviceName,
            BigDecimal aleUsd,
            String executiveAssessment) {
    }

    public record QuadrantResponse(
            HeatmapMode mode,
            int likelihood,
            int impact,
            int count,
            List<QuadrantServiceItem> services) {
    }

    public record AiBoardBriefingResponse(
            String generatedAt,
            String executiveSummary,
            int cyberPostureScore,
            BigDecimal totalResidualAleUsd,
            long servicesAboveAppetite,
            long pendingBoardDecisions,
            List<BoardAdvisorItem> priorityRecommendations) {
    }

    // ─── Tab 1: Business Service Financial Exposure (FAIR / ALE) ───────────────────

    public record ServiceExposureRequest(
            @NotBlank @Size(max = 30) String serviceCode,
            @NotBlank @Size(max = 160) String serviceName,
            @Size(max = 120) String businessUnit,
            @NotBlank @Size(max = 120) String executiveOwner,
            @NotNull CriticalityTier criticalityTier,
            @Min(1) @Max(5) int inherentLikelihood,
            @Min(1) @Max(5) int inherentImpact,
            @Min(1) @Max(5) int residualLikelihood,
            @Min(1) @Max(5) int residualImpact,
            @NotNull BigDecimal inherentAleUsd,
            @NotNull BigDecimal residualAleUsd,
            BigDecimal appetiteLimitUsd,
            @Size(max = 200) String pentestSignal,
            @Size(max = 200) String socSignal,
            @Size(max = 400) String mappedControls,
            @Size(max = 40) String linkedCapCode,
            @Size(max = 2000) String executiveAssessment) {
    }

    public record ServiceExposureResponse(
            Long id,
            String serviceCode,
            String serviceName,
            String businessUnit,
            String executiveOwner,
            CriticalityTier criticalityTier,
            String criticalityTierLabel,
            int inherentLikelihood,
            int inherentImpact,
            int residualLikelihood,
            int residualImpact,
            BigDecimal inherentAleUsd,
            BigDecimal residualAleUsd,
            BigDecimal appetiteLimitUsd,
            int controlRiskReductionPct,
            AppetiteStatus appetiteStatus,
            String appetiteStatusLabel,
            String pentestSignal,
            String socSignal,
            List<String> mappedControls,
            String linkedCapCode,
            String executiveAssessment,
            boolean mitigationAuthorized,
            String authorizedBy,
            Instant authorizedAt,
            Instant updatedAt) {
    }

    // ─── Tab 2: Framework & Regulatory Posture ─────────────────────────────────────

    public record RegulatoryPostureRequest(
            @NotBlank @Size(max = 160) String frameworkName,
            @Min(0) @Max(100) int currentReadinessPct,
            @Min(0) @Max(100) int boardTargetPct,
            @NotBlank @Size(max = 120) String nextAuditWindow,
            @NotBlank @Size(max = 200) String regulatoryExposure,
            @Min(0) @Max(100) int sharedControlsPct) {
    }

    public record RegulatoryPostureResponse(
            Long id,
            String frameworkName,
            int currentReadinessPct,
            int boardTargetPct,
            String nextAuditWindow,
            String regulatoryExposure,
            int sharedControlsPct,
            Instant updatedAt) {
    }

    // ─── Tab 3: PenTest <-> SOC <-> GRC Convergence ────────────────────────────────

    public record ConvergenceRequest(
            @NotBlank @Size(max = 220) String pentestFinding,
            @NotBlank @Size(max = 220) String socTelemetry,
            @NotBlank @Size(max = 160) String cveExploitIntel,
            @Min(0) @Max(100) int businessRiskScore,
            @NotNull RiskSeverity riskSeverity,
            @NotBlank @Size(max = 300) String mappedControls,
            @NotBlank @Size(max = 120) String remediationCap) {
    }

    public record ConvergenceResponse(
            Long id,
            String pentestFinding,
            String socTelemetry,
            String cveExploitIntel,
            int businessRiskScore,
            RiskSeverity riskSeverity,
            String riskSeverityLabel,
            List<String> mappedControls,
            String remediationCap,
            Instant updatedAt) {
    }

    // ─── Tab 4: Executive Approval Queue & Risk Appetite Sign-Off ──────────────────

    public record BoardApprovalRequest(
            @NotBlank @Size(max = 30) String decisionCode,
            @NotBlank @Size(max = 220) String title,
            @NotNull GovernanceType governanceType,
            @NotBlank @Size(max = 300) String financialImpact,
            @NotBlank @Size(max = 120) String sponsor) {
    }

    public record ReviewNoteRequest(@Size(max = 1000) String reviewNotes) {
    }

    public record BoardApprovalResponse(
            Long id,
            String decisionCode,
            String title,
            GovernanceType governanceType,
            String governanceTypeLabel,
            String financialImpact,
            String sponsor,
            ApprovalStatus status,
            String statusLabel,
            String signedBy,
            Instant signedAt,
            String reviewNotes,
            Instant createdAt,
            Instant updatedAt) {
    }
}
