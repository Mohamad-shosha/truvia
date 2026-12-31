package com.nextrisk.vendor.dto;

import com.nextrisk.vendor.VendorEnums.AssessmentStatus;
import com.nextrisk.vendor.VendorEnums.RiskTier;
import com.nextrisk.vendor.VendorEnums.TprmLifecycleStage;
import com.nextrisk.vendor.VendorEnums.VendorCategory;
import com.nextrisk.vendor.VendorEnums.VendorStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class VendorDtos {

    private VendorDtos() {
    }

    public record VendorOverviewResponse(
            long totalActiveVendors,
            long underReviewOrOnboarding,
            long criticalAndHighTier,
            long assessmentsDueOrOverdue,
            long isoPciComplianceGaps,
            long slaAndContractAlerts,
            int avgSecurityPostureScore,
            long tier1Count,
            long tier2Count,
            long tier3Count,
            long tier4Count,
            long dueDiligenceCount,
            long activeMonitoringCount,
            long annualReviewCount,
            long offboardingCount,
            List<PostureMetric> compliancePosture,
            List<VendorAlert> watchlistAlerts) {
    }

    public record PostureMetric(
            String label,
            int percentage) {
    }

    public record VendorAlert(
            String tag,
            String severity,
            String vendorCode,
            String title,
            String detail) {
    }

    public record VendorResponse(
            Long id,
            String vendorCode,
            String legalName,
            VendorCategory category,
            String categoryLabel,
            String businessService,
            String owner,
            RiskTier riskTier,
            String riskTierLabel,
            VendorStatus vendorStatus,
            String vendorStatusLabel,
            TprmLifecycleStage lifecycleStage,
            String lifecycleStageLabel,
            int lifecycleStepOrder,
            int securityScore,
            String applicableFramework,
            int breachSlaHours,
            String uptimeSla,
            LocalDate contractExpiryDate,
            int certDaysLeft,
            boolean renewalFlagged,
            boolean iso27001Valid,
            boolean soc2Valid,
            boolean pciAocRequired,
            boolean pciAocValid,
            boolean dpaSigned,
            String assessmentType,
            int assessmentCompletionPct,
            int openFindings,
            AssessmentStatus assessmentStatus,
            String assessmentStatusLabel,
            LocalDate assessmentUpdatedDate,
            int remindersSent,
            List<String> subProcessors,
            List<String> linkedAssets,
            List<String> linkedControls,
            String linkedRiskCode,
            String linkedExceptionCode,
            String linkedCapCode) {
    }

    public record VendorPageResponse(
            List<VendorResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record VendorCreateRequest(
            @NotBlank @Size(max = 255) String legalName,
            @NotNull VendorCategory category,
            @NotNull RiskTier riskTier,
            @Size(max = 160) String businessService,
            @NotBlank @Size(max = 160) String owner,
            String applicableFramework,
            Integer breachSlaHours,
            String subProcessors,
            boolean iso27001Valid,
            boolean soc2Valid,
            boolean pciAocValid,
            boolean dpaSigned) {
    }

    public record VendorUpdateRequest(
            @Size(max = 255) String legalName,
            VendorCategory category,
            RiskTier riskTier,
            VendorStatus vendorStatus,
            @Min(0) @Max(100) Integer securityScore,
            String businessService,
            String owner,
            String subProcessors) {
    }

    public record StageUpdateRequest(
            @NotNull TprmLifecycleStage stage) {
    }

    public record ArtifactsUpdateRequest(
            Boolean iso27001Valid,
            Boolean soc2Valid,
            Boolean pciAocValid,
            Boolean dpaSigned) {
    }

    public record AssessmentRowResponse(
            Long vendorId,
            String vendorCode,
            String legalName,
            String assessmentType,
            int completionPct,
            int openFindings,
            RiskTier riskTier,
            String riskTierLabel,
            AssessmentStatus status,
            String statusLabel,
            LocalDate updatedDate,
            int remindersSent) {
    }

    public record ContractRowResponse(
            Long vendorId,
            String vendorCode,
            String legalName,
            LocalDate contractExpiryDate,
            boolean dpaSigned,
            int breachSlaHours,
            String uptimeSla,
            boolean iso27001Valid,
            boolean soc2Valid,
            boolean pciAocRequired,
            boolean pciAocValid,
            boolean renewalFlagged,
            boolean allArtifactsValid) {
    }

    public record ConcentrationNode(
            String subProcessor,
            String riskLevel,
            int vendorCount,
            int sharePercentage,
            List<String> vendors) {
    }

    public record TraceabilityRow(
            Long vendorId,
            String vendorCode,
            String legalName,
            String businessService,
            List<String> linkedAssets,
            String linkedRiskCode,
            String linkedExceptionCode,
            String linkedCapCode,
            List<String> linkedControls) {
    }

    public record TraceabilityTabResponse(
            List<ConcentrationNode> fourthPartyConcentration,
            List<TraceabilityRow> matrix,
            List<Map<String, Object>> auditTrail) {
    }

    public record AiScanFinding(
            String tag,
            String severity,
            Long vendorId,
            String vendorCode,
            String title,
            String detail,
            String recommendedAction) {
    }

    public record AiVendorScanResponse(
            String scanTitle,
            List<AiScanFinding> findings) {
    }

    public record ActionAckResponse(
            String vendorCode,
            String action,
            Instant executedAt,
            String message) {
    }
}
