package com.nextrisk.exceptionwaiver.dto;

import com.nextrisk.exceptionwaiver.RiskExceptionEnums.CompensatingStatus;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionFramework;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionSeverity;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class RiskExceptionDtos {

    private RiskExceptionDtos() {
    }

    public record ExceptionOverviewResponse(
            long activeExceptions,
            long expiringSoon,
            long pendingApproval,
            long highCriticalExposure,
            int compensatingControlsVerifiedPct,
            long escalatedToCapOrOverdue,
            long criticalCount,
            long highCount,
            long mediumCount,
            long lowCount,
            List<CountPctBucket> lifecyclePipeline,
            List<CountPctBucket> frameworkBreakdown,
            List<ExpiryAlert> expiryWatchlist) {
    }

    public record CountPctBucket(
            String key,
            String label,
            long count,
            int percentage) {
    }

    public record ExpiryAlert(
            String tag,
            String severity,
            String exceptionCode,
            String title,
            String detail) {
    }

    public record ExceptionResponse(
            Long id,
            String exceptionCode,
            String title,
            String deviationSummary,
            ExceptionFramework framework,
            String frameworkLabel,
            String linkedControl,
            String linkedPolicy,
            String affectedAsset,
            String linkedRiskId,
            String linkedEvidenceCode,
            String fallbackCapCode,
            ExceptionSeverity severity,
            String severityLabel,
            ExceptionSeverity residualRisk,
            String residualRiskLabel,
            ExceptionStatus status,
            String statusLabel,
            int lifecycleStep,
            int approvalStep,
            String owner,
            String executiveApprover,
            int renewalsUsed,
            int maxRenewals,
            int requestedDurationDays,
            LocalDate expiryDate,
            int daysRemaining,
            String expiryCountdownLabel,
            String businessJustification,
            String technicalRootCause,
            String compensatingControl,
            CompensatingStatus compensatingStatus,
            String compensatingStatusLabel,
            int remindersSent) {
    }

    public record ExceptionPageResponse(
            List<ExceptionResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record ExceptionCreateRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull ExceptionFramework framework,
            @Size(max = 120) String linkedControlOrPolicy,
            @Size(max = 160) String affectedAsset,
            @Size(max = 32) String linkedRiskId,
            @NotNull ExceptionSeverity severity,
            @Min(1) Integer requestedDurationDays,
            @NotBlank @Size(max = 160) String owner,
            String businessJustification,
            String technicalRootCause,
            String compensatingControl) {
    }

    public record ExceptionUpdateRequest(
            @Size(max = 255) String title,
            ExceptionFramework framework,
            String linkedControl,
            String linkedPolicy,
            String affectedAsset,
            String linkedRiskId,
            ExceptionSeverity severity,
            String owner,
            String executiveApprover,
            String businessJustification,
            String technicalRootCause,
            String compensatingControl) {
    }

    public record StageUpdateRequest(
            @NotNull ExceptionStatus status,
            String note) {
    }

    public record CompensatingControlUpdateRequest(
            @NotNull CompensatingStatus status,
            String note) {
    }

    public record RejectOpenCapRequest(
            String reason) {
    }

    public record ApprovalStepItem(
            int step,
            String label,
            String state) {
    }

    public record ApprovalQueueCardResponse(
            Long id,
            String exceptionCode,
            String title,
            ExceptionSeverity severity,
            String severityLabel,
            ExceptionStatus status,
            String statusLabel,
            String owner,
            int renewalsUsed,
            int maxRenewals,
            String expiryCountdownLabel,
            int currentApprovalStep,
            String justificationAndControl,
            boolean renewalCapReached,
            List<ApprovalStepItem> steps) {
    }

    public record CompensatingMatrixRow(
            Long id,
            String exceptionCode,
            String owner,
            String primaryControlWaived,
            String title,
            String compensatingControlDescription,
            String linkedEvidenceCode,
            CompensatingStatus verificationStatus,
            String verificationStatusLabel,
            ExceptionSeverity residualRisk,
            String residualRiskLabel) {
    }

    public record TraceabilityRow(
            Long id,
            String exceptionCode,
            String linkedControl,
            String linkedPolicy,
            String linkedRiskId,
            String affectedAsset,
            String fallbackCapCode,
            ExceptionStatus status,
            String statusLabel) {
    }

    public record TraceabilityTabResponse(
            List<TraceabilityRow> matrix,
            List<Map<String, Object>> auditTrail) {
    }

    public record AiGovernanceFinding(
            String category,
            String severity,
            String title,
            String detail) {
    }

    public record AiGovernanceCheckResponse(
            String scanTitle,
            List<AiGovernanceFinding> findings) {
    }

    public record BatchActionResultResponse(
            int affectedCount,
            List<String> affectedCodes,
            Instant executedAt,
            String message) {
    }
}
