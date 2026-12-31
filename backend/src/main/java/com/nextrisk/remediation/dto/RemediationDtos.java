package com.nextrisk.remediation.dto;

import com.nextrisk.remediation.RemediationEnums.CapPriority;
import com.nextrisk.remediation.RemediationEnums.CapStage;
import com.nextrisk.remediation.RemediationEnums.TriggerSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class RemediationDtos {

    private RemediationDtos() {
    }

    public record CapOverviewResponse(
            long activeCapTasks,
            long overdueSlaBreached,
            long criticalAndHighOpen,
            long criticalOpen,
            long highOpen,
            long mediumOpen,
            long lowOpen,
            long pendingVerification,
            long verifiedAndClosed,
            int closureRatePct,
            double avgMttrDays,
            int onTimeSlaPct,
            List<CountPctBucket> lifecyclePipeline,
            List<CountPctBucket> sourceMix,
            List<WatchlistAlert> escalationWatchlist) {
    }

    public record CountPctBucket(
            String key,
            String label,
            long count,
            int percentage) {
    }

    public record WatchlistAlert(
            String tag,
            String severity,
            String capCode,
            String title,
            String detail) {
    }

    public record CapSummaryResponse(
            Long id,
            String capCode,
            String title,
            String rootCauseNotes,
            TriggerSource triggerSource,
            String triggerSourceLabel,
            String linkedTriggerId,
            String linkedRiskCode,
            String affectedAsset,
            String businessService,
            String owner,
            CapPriority priority,
            String priorityLabel,
            CapStage stage,
            String stageLabel,
            LocalDate dueDate,
            boolean slaBreached,
            String slaStatusLabel,
            boolean escalated,
            int progressPct,
            List<String> isoControls,
            List<String> pciRequirements,
            int aiPriorityScore) {
    }

    public record CapPageResponse(
            List<CapSummaryResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record MilestoneResponse(
            Long id,
            int sortOrder,
            String title,
            boolean completed,
            Instant completedAt) {
    }

    public record EvidenceResponse(
            Long id,
            String evidenceCode,
            String artifactName,
            String fileType,
            String uploadedBy,
            Instant uploadedAt) {
    }

    public record CapDetailResponse(
            Long id,
            String capCode,
            String title,
            String rootCauseNotes,
            TriggerSource triggerSource,
            String triggerSourceLabel,
            String linkedTriggerId,
            String linkedRiskCode,
            String affectedAsset,
            String businessService,
            String owner,
            CapPriority priority,
            String priorityLabel,
            CapStage stage,
            String stageLabel,
            int stageStepOrder,
            LocalDate dueDate,
            boolean slaBreached,
            String slaStatusLabel,
            boolean escalated,
            Instant escalatedAt,
            int progressPct,
            List<String> isoControls,
            List<String> pciRequirements,
            String rescanAuditSummary,
            String residualRiskImpact,
            int aiPriorityScore,
            Instant closedAt,
            List<MilestoneResponse> milestones,
            List<EvidenceResponse> evidence) {
    }

    public record CapCreateRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull TriggerSource triggerSource,
            @Size(max = 64) String linkedTriggerId,
            @Size(max = 32) String linkedRiskCode,
            @Size(max = 160) String affectedAsset,
            @Size(max = 160) String businessService,
            @NotBlank @Size(max = 160) String owner,
            @NotNull CapPriority priority,
            @NotNull LocalDate dueDate,
            String mappedControls,
            String rootCauseNotes,
            List<String> milestones) {
    }

    public record CapUpdateRequest(
            @Size(max = 255) String title,
            @NotBlank @Size(max = 160) String owner,
            @NotNull CapPriority priority,
            @NotNull LocalDate dueDate,
            String rootCauseNotes,
            String mappedControls,
            String rescanAuditSummary) {
    }

    public record StageTransitionRequest(
            @NotNull CapStage stage,
            String note) {
    }

    public record MilestoneToggleRequest(
            boolean completed) {
    }

    public record MilestoneCreateRequest(
            @NotBlank @Size(max = 300) String title) {
    }

    public record EvidenceAttachRequest(
            @NotBlank @Size(max = 255) String artifactName,
            @Size(max = 24) String fileType,
            @Size(max = 32) String evidenceCode) {
    }

    public record RejectCapRequest(
            @Size(max = 1000) String reason) {
    }

    public record KanbanColumnResponse(
            CapStage stage,
            String label,
            long count,
            List<CapSummaryResponse> items) {
    }

    public record VerificationQueueItemResponse(
            Long id,
            String capCode,
            String title,
            CapPriority priority,
            String priorityLabel,
            CapStage stage,
            String stageLabel,
            String affectedAsset,
            List<String> isoControls,
            List<String> pciRequirements,
            List<String> evidenceCodes,
            String rescanAuditSummary,
            boolean verified) {
    }

    public record TraceabilityRowResponse(
            Long capId,
            String capCode,
            String linkedTriggerId,
            String triggerSourceLabel,
            String affectedAsset,
            String businessService,
            List<String> isoControls,
            List<String> pciRequirements,
            List<String> evidenceCodes,
            String residualRiskImpact) {
    }

    public record TraceabilityTabResponse(
            List<TraceabilityRowResponse> matrix,
            List<Map<String, Object>> auditLog) {
    }

    public record AiPrioritizedItem(
            int rank,
            Long capId,
            String capCode,
            String title,
            String affectedAsset,
            String owner,
            String slaStatusLabel,
            boolean slaBreached,
            int aiScore) {
    }

    public record AiPrioritizerResponse(
            String bottleneckOwner,
            long bottleneckActiveCount,
            String bottleneckWarning,
            List<AiPrioritizedItem> topPrioritized) {
    }

    public record AutoEscalateResponse(
            int escalatedCount,
            List<String> escalatedCapCodes,
            Instant escalatedAt,
            String message) {
    }
}
