package com.nextrisk.dashboard.dto;

import com.nextrisk.activity.ActivityService.ActivityResponse;
import com.nextrisk.dashboard.entity.DashboardRecommendation.Priority;
import com.nextrisk.dashboard.entity.DashboardRecommendation.Status;
import com.nextrisk.risk.RiskEnums;
import com.nextrisk.risk.dto.RiskDtos.RiskResponse;
import com.nextrisk.risk.dto.RiskDtos.TrendPoint;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ExecutiveDashboardDtos {

    private ExecutiveDashboardDtos() {
    }

    public record MatrixBand(String level, int minScore, int maxScore) {
    }

    public record MatrixCell(int likelihood, int impact, int score, String level, int riskCount) {
    }

    public record RiskMatrixResponse(
            int lowMin,
            int lowMax,
            int mediumMin,
            int mediumMax,
            int highMin,
            int highMax,
            int criticalMin,
            int criticalMax,
            String updatedBy,
            Instant updatedAt,
            List<MatrixBand> bands,
            List<MatrixCell> cells) {
    }

    public record RiskMatrixUpdateRequest(
            @NotNull @Min(1) @Max(1) Integer lowMin,
            @NotNull @Min(1) @Max(22) Integer lowMax,
            @NotNull @Min(2) @Max(23) Integer mediumMin,
            @NotNull @Min(2) @Max(23) Integer mediumMax,
            @NotNull @Min(3) @Max(24) Integer highMin,
            @NotNull @Min(3) @Max(24) Integer highMax,
            @NotNull @Min(4) @Max(25) Integer criticalMin,
            @NotNull @Min(25) @Max(25) Integer criticalMax) {
    }

    public record RecommendationResponse(
            Long id,
            Priority priority,
            String title,
            String description,
            String targetType,
            String targetCode,
            Status status,
            String appliedBy,
            Instant appliedAt,
            Instant createdAt) {
    }

    public record ControlEffectivenessBreakdown(
            long effective,
            long partiallyEffective,
            long ineffective) {
    }

    public record ExecutiveDashboardResponse(
            int days,
            int totalRisks,
            Integer totalRisksPrevious,
            Integer totalRisksDeltaPercent,
            long businessServicesCount,
            int highRisks,
            Integer highRisksPrevious,
            Integer highRisksDeltaPercent,
            int criticalRisks,
            int complianceScore,
            int iso27001Score,
            int pciDssScore,
            long openIncidents,
            long activeTriageCount,
            BigDecimal riskScore,
            BigDecimal riskScorePrevious,
            String trendSummary,
            List<TrendPoint> trend,
            int[][] heatmap,
            RiskMatrixResponse riskMatrix,
            Map<RiskEnums.Status, Integer> byStatus,
            Map<RiskEnums.Level, Integer> byInherentLevel,
            ControlEffectivenessBreakdown controlEffectiveness,
            List<RiskResponse> topRisks,
            List<RecommendationResponse> aiRecommendations,
            List<ActivityResponse> recentActivity) {
    }
}
