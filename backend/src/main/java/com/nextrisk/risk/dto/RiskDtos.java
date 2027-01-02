package com.nextrisk.risk.dto;

import com.nextrisk.risk.RiskEnums.ControlEffectiveness;
import com.nextrisk.risk.RiskEnums.Level;
import com.nextrisk.risk.RiskEnums.ReviewFrequency;
import com.nextrisk.risk.RiskEnums.Status;
import com.nextrisk.risk.RiskEnums.Treatment;
import com.nextrisk.risk.entity.Risk;
import com.nextrisk.risk.entity.RiskComment;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class RiskDtos {

    private RiskDtos() {
    }

    @Schema(description = "Create or update a risk. Scores are 1 (lowest) to 5 (highest). Extended enterprise fields are optional.")
    public record RiskRequest(
            @NotBlank(message = "Title is required") @Size(max = 200, message = "Title is at most 200 characters")
            String title,
            @Size(max = 2000, message = "Description is at most 2000 characters") String description,
            @NotBlank(message = "Category is required") @Size(max = 60) String category,
            @NotBlank(message = "Business service is required") @Size(max = 120) String businessService,
            @NotBlank(message = "Owner is required") @Size(max = 120) String owner,
            @NotNull @Min(1) @Max(5) Integer likelihood,
            @NotNull @Min(1) @Max(5) Integer impact,
            @NotNull @Min(1) @Max(5) Integer residualLikelihood,
            @NotNull @Min(1) @Max(5) Integer residualImpact,
            @NotNull(message = "Treatment is required") Treatment treatment,
            @NotNull(message = "Status is required") Status status,
            @Size(max = 200) String detectionSource,
            @Size(max = 200) String threatSource,
            @Size(max = 200) String affectedAsset,
            @Size(max = 80) String vulnerabilityRef,
            @Size(max = 1000) String existingControls,
            ControlEffectiveness controlEffectiveness,
            Boolean withinAppetite,
            BigDecimal estimatedFinancialExposure,
            @Size(max = 40) String actionPlanId,
            @Size(max = 2000) String mitigationSummary,
            @Size(max = 120) String actionOwner,
            LocalDate treatmentDueDate,
            ReviewFrequency reviewFrequency,
            LocalDate nextReviewDate,
            @Size(max = 2000) String notes) {
    }

    public record RiskResponse(
            Long id, String code, String title, String description, String category,
            String detectionSource, String threatSource, String affectedAsset, String vulnerabilityRef,
            String businessService, String owner,
            int likelihood, int impact, int inherentScore, Level inherentLevel,
            String existingControls, ControlEffectiveness controlEffectiveness, String controlEffectivenessLabel,
            int residualLikelihood, int residualImpact, int residualScore, Level residualLevel,
            Boolean withinAppetite, BigDecimal estimatedFinancialExposure,
            Treatment treatment, String actionPlanId, String mitigationSummary, String actionOwner,
            LocalDate treatmentDueDate, ReviewFrequency reviewFrequency, String reviewFrequencyLabel,
            LocalDate nextReviewDate, String notes,
            Status status, boolean sample, String createdBy,
            Instant createdAt, Instant updatedAt, Instant closedAt) {

        public static RiskResponse from(Risk r) {
            return new RiskResponse(
                    r.getId(), r.getCode(), r.getTitle(), r.getDescription(), r.getCategory(),
                    r.getDetectionSource(), r.getThreatSource(), r.getAffectedAsset(), r.getVulnerabilityRef(),
                    r.getBusinessService(), r.getOwner(),
                    r.getLikelihood(), r.getImpact(), r.inherentScore(), r.inherentLevel(),
                    r.getExistingControls(), r.getControlEffectiveness(),
                    r.getControlEffectiveness() == null ? null : r.getControlEffectiveness().label(),
                    r.getResidualLikelihood(), r.getResidualImpact(), r.residualScore(), r.residualLevel(),
                    r.getWithinAppetite(), r.getEstimatedFinancialExposure(),
                    r.getTreatment(), r.getActionPlanId(), r.getMitigationSummary(), r.getActionOwner(),
                    r.getTreatmentDueDate(), r.getReviewFrequency(),
                    r.getReviewFrequency() == null ? null : r.getReviewFrequency().label(),
                    r.getNextReviewDate(), r.getNotes(),
                    r.getStatus(), r.isSample(),
                    r.getCreatedBy() == null ? null : r.getCreatedBy().getFullName(),
                    r.getCreatedAt(), r.getUpdatedAt(), r.getClosedAt());
        }
    }

    public record RiskRegisterKpis(
            long totalTracked,
            long addedThisWeek,
            long criticalHighCount,
            double criticalHighPercentage,
            long inRemediationCount,
            double inRemediationPercentage,
            long closedMitigatedCount,
            double closedMitigatedPercentage) {
    }

    public record RiskRegisterPageResponse(
            RiskRegisterKpis kpis,
            List<RiskResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record RiskCommentRequest(
            @NotBlank(message = "Comment body is required") @Size(max = 2000) String body) {
    }

    public record RiskCommentResponse(
            Long id,
            Long riskId,
            String authorName,
            String body,
            Instant createdAt) {

        public static RiskCommentResponse from(RiskComment c) {
            return new RiskCommentResponse(c.getId(), c.getRiskId(), c.getAuthorName(), c.getBody(), c.getCreatedAt());
        }
    }

    public record AssignRiskRequest(
            @NotBlank(message = "Owner is required") @Size(max = 120) String owner,
            @Size(max = 120) String actionOwner) {
    }

    public record RiskDetailResponse(
            RiskResponse risk,
            List<String> aiRecommendations,
            List<RiskCommentResponse> comments) {
    }

    public record AttackVectorNode(
            int step,
            String tag,
            String label,
            String role) {
    }

    public record AttackPathItem(
            Long riskId,
            String riskCode,
            String riskTitle,
            String affectedAsset,
            String vectorSummary,
            String recommendedFix,
            String playbookTitle,
            List<AttackVectorNode> vectorNodes,
            List<String> remediationSteps) {
    }

    public record AiCorrelationResponse(
            int identifiedVectors,
            String headline,
            List<AttackPathItem> attackPaths) {
    }

    public record ApplyGuidanceResponse(
            RiskResponse risk,
            List<String> appliedSteps,
            String message) {
    }

    public record TrendPoint(LocalDate date, BigDecimal riskScore, int activeRisks) {
    }

    @Schema(description = "Risk posture for the dashboard. *Previous* values are from the snapshot `days` ago "
            + "(null when no history exists yet).")
    public record RiskOverview(
            int days,
            @Schema(description = "True while demo/sample risks are present") boolean sampleData,
            int activeRisks, Integer activeRisksPrevious,
            @Schema(description = "Active risks whose residual level is HIGH or CRITICAL") int highRisks,
            Integer highRisksPrevious,
            @Schema(description = "Active risks whose residual level is CRITICAL") int criticalRisks,
            @Schema(description = "Average residual score of active risks, normalised to 0-100") BigDecimal riskScore,
            BigDecimal riskScorePrevious,
            List<TrendPoint> trend,
            @Schema(description = "heatmap[likelihood-1][impact-1] = number of active risks (residual position)")
            int[][] heatmap,
            Map<Status, Integer> byStatus,
            @Schema(description = "Active risks per inherent level") Map<Level, Integer> byInherentLevel,
            @Schema(description = "Five highest active risks by residual, then inherent score") List<RiskResponse> topRisks) {
    }
}
