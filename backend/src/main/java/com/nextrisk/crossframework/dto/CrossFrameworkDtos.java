package com.nextrisk.crossframework.dto;

import com.nextrisk.activity.ActivityService.ActivityResponse;
import com.nextrisk.crossframework.CrossFrameworkEnums.CascadeSourceType;
import com.nextrisk.crossframework.CrossFrameworkEnums.EquivalenceType;
import com.nextrisk.crossframework.CrossFrameworkEnums.EvidenceVerificationStatus;
import com.nextrisk.crossframework.CrossFrameworkEnums.FrameworkKey;
import com.nextrisk.crossframework.CrossFrameworkEnums.HarmonizationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class CrossFrameworkDtos {

    private CrossFrameworkDtos() {
    }

    public record FrameworkCoverageItem(
            FrameworkKey framework,
            String label,
            long mappedUcmCount,
            int harmonizedPct) {
    }

    public record HarmonizationAlertDto(
            String alertType,
            String severity,
            String title,
            String message,
            String ucmCode) {
    }

    public record CrossFrameworkOverviewResponse(
            long ucmCount,
            long totalClausesCovered,
            int evidenceReuseEfficiencyPct,
            double avgReuseMultiplier,
            long auditHoursSaved,
            long estimatedSavingsUsd,
            long cascadingGapsCount,
            int isoPciOverlapPct,
            long liveSignalsCount,
            long harmonizedCount,
            long partialGapCount,
            long cascadingFailCount,
            long pendingVerificationCount,
            long exactEquivCount,
            int exactEquivPct,
            long supersetCount,
            int supersetPct,
            long partialOverlapCount,
            int partialOverlapPct,
            List<FrameworkCoverageItem> frameworkCoverage,
            List<HarmonizationAlertDto> alerts) {
    }

    public record UcmControlRequest(
            @NotBlank @Size(max = 220) String title,
            @NotBlank @Size(max = 100) String domain,
            @Size(max = 80) String iso27001Clause,
            @Size(max = 80) String pciDssReq,
            @Size(max = 80) String nistCsfSubcat,
            @Size(max = 80) String soc2Criteria,
            @Size(max = 80) String cisV8Control,
            @NotNull EquivalenceType equivalenceType,
            HarmonizationStatus harmonizationStatus,
            @Size(max = 1000) String deltaGapNote,
            @Size(max = 40) String primaryEvidenceCode) {
    }

    public record UcmControlResponse(
            Long id,
            String ucmCode,
            String title,
            String domain,
            String iso27001Clause,
            String pciDssReq,
            String nistCsfSubcat,
            String soc2Criteria,
            String cisV8Control,
            EquivalenceType equivalenceType,
            String equivalenceTypeLabel,
            HarmonizationStatus harmonizationStatus,
            String harmonizationStatusLabel,
            String deltaGapNote,
            String primaryEvidenceCode,
            int mappedFrameworksCount,
            Instant updatedAt) {
    }

    public record UcmPageResponse(
            List<UcmControlResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record CrossWalkPairDto(
            Long ucmId,
            String ucmCode,
            String title,
            String sourceClause,
            String targetClause,
            EquivalenceType equivalenceType,
            String equivalenceTypeLabel,
            HarmonizationStatus harmonizationStatus,
            String harmonizationStatusLabel,
            String deltaGapNote) {
    }

    public record CrossWalkComparisonResponse(
            FrameworkKey sourceFramework,
            String sourceLabel,
            FrameworkKey targetFramework,
            String targetLabel,
            int directOverlapPct,
            long mappedPairsCount,
            long deltaGapsCount,
            List<CrossWalkPairDto> pairs) {
    }

    public record SharedEvidenceRequest(
            @NotBlank @Size(max = 30) String evidenceCode,
            @NotBlank @Size(max = 220) String artifactTitle,
            @NotBlank @Size(max = 300) String linkedUcms,
            @NotBlank @Size(max = 300) String frameworksSatisfied,
            BigDecimal reuseMultiplier,
            @NotBlank @Size(max = 120) String owner,
            EvidenceVerificationStatus verificationStatus) {
    }

    public record SharedEvidenceResponse(
            Long id,
            String evidenceCode,
            String artifactTitle,
            List<String> linkedUcms,
            List<String> frameworksSatisfied,
            BigDecimal reuseMultiplier,
            String owner,
            EvidenceVerificationStatus verificationStatus,
            String verificationStatusLabel,
            String verifiedBy,
            Instant verifiedAt,
            Instant updatedAt) {
    }

    public record CascadeCorrelationRequest(
            @NotBlank @Size(max = 40) String findingCode,
            @NotNull CascadeSourceType sourceType,
            @NotBlank @Size(max = 220) String sourceTelemetry,
            @NotBlank @Size(max = 30) String ucmCode,
            @NotBlank @Size(max = 400) String cascadedViolations,
            @Size(max = 40) String riskCode,
            @Size(max = 40) String capCode) {
    }

    public record CascadeCorrelationResponse(
            Long id,
            String findingCode,
            CascadeSourceType sourceType,
            String sourceTypeLabel,
            String sourceTelemetry,
            String ucmCode,
            List<String> cascadedViolations,
            String riskCode,
            String capCode,
            Instant createdAt) {
    }

    public record CascadeTabResponse(
            List<CascadeCorrelationResponse> correlations,
            List<ActivityResponse> auditLog) {
    }

    public record AiHarmonizerRequest(
            @Size(max = 300) String knownGap,
            @Size(max = 2000) String clauseText) {
    }

    public record AiHarmonizerResponse(
            Long matchedUcmId,
            String matchedUcmCode,
            String matchedTitle,
            int semanticConfidencePct,
            int estimatedAuditHoursSavedPerYear,
            List<String> mappedClauses,
            String primaryEvidenceCode) {
    }
}
