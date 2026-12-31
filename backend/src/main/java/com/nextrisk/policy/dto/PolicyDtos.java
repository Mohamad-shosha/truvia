package com.nextrisk.policy.dto;

import com.nextrisk.policy.PolicyEnums.AiGapSeverity;
import com.nextrisk.policy.PolicyEnums.AiGapStatus;
import com.nextrisk.policy.PolicyEnums.CampaignStatus;
import com.nextrisk.policy.PolicyEnums.LifecycleStage;
import com.nextrisk.policy.PolicyEnums.PolicyCategory;
import com.nextrisk.policy.PolicyEnums.ReviewCadence;
import com.nextrisk.policy.PolicyEnums.VersionBumpType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PolicyDtos {

    private PolicyDtos() {
    }

    public record PolicyOverviewResponse(
            long totalPolicies,
            long domainCount,
            long publishedAndActive,
            long pendingApproval,
            long reviewOverdueOrExpiring,
            int attestationRate,
            int controlCoverage,
            List<PipelineBucket> lifecyclePipeline,
            List<DepartmentAttestation> attestationByDepartment,
            List<GovernanceAlert> actionQueueAlerts) {
    }

    public record PipelineBucket(
            String key,
            String label,
            long count,
            int percentage) {
    }

    public record DepartmentAttestation(
            String department,
            int percentage,
            int completed,
            int total) {
    }

    public record GovernanceAlert(
            String category,
            String severity,
            String policyCode,
            String title,
            String message) {
    }

    public record PolicySummaryResponse(
            Long id,
            String policyCode,
            String version,
            String title,
            PolicyCategory category,
            String categoryLabel,
            LifecycleStage lifecycleStage,
            String lifecycleStageLabel,
            String owner,
            String approver,
            boolean hasAiGap,
            List<String> isoControls,
            List<String> pciRequirements,
            int attestationRate,
            LocalDate nextReviewDate,
            LocalDate effectiveDate,
            ReviewCadence reviewCadence,
            String reviewCadenceLabel) {
    }

    public record PolicyPageResponse(
            List<PolicySummaryResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record PolicyRevisionResponse(
            Long id,
            String version,
            LocalDate revisionDate,
            String changelogNote,
            VersionBumpType bumpType,
            String publishedBy) {
    }

    public record PolicyDetailResponse(
            Long id,
            String policyCode,
            String version,
            String title,
            PolicyCategory category,
            String categoryLabel,
            LifecycleStage lifecycleStage,
            String lifecycleStageLabel,
            int lifecycleStepOrder,
            String owner,
            String approver,
            String nextApprover,
            int workflowStep,
            String reviewerNote,
            ReviewCadence reviewCadence,
            String reviewCadenceLabel,
            LocalDate effectiveDate,
            LocalDate nextReviewDate,
            LocalDate lastAuditSignoffDate,
            int attestationRate,
            boolean hasAiGap,
            String executiveSummary,
            List<String> keyClauses,
            List<String> isoControls,
            List<String> pciRequirements,
            List<String> linkedRisks,
            List<String> linkedExceptions,
            List<PolicyRevisionResponse> revisions) {
    }

    public record PolicyCreateRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull PolicyCategory category,
            ReviewCadence reviewCadence,
            @NotBlank @Size(max = 160) String owner,
            @NotBlank @Size(max = 160) String approver,
            String mappedControls,
            String executiveSummary,
            List<String> keyClauses,
            List<String> linkedRisks,
            List<String> linkedExceptions) {
    }

    public record PolicyUpdateRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull PolicyCategory category,
            ReviewCadence reviewCadence,
            @NotBlank @Size(max = 160) String owner,
            @NotBlank @Size(max = 160) String approver,
            String mappedControls,
            String executiveSummary,
            List<String> keyClauses,
            List<String> linkedRisks,
            List<String> linkedExceptions,
            LocalDate nextReviewDate) {
    }

    public record StageUpdateRequest(
            @NotNull LifecycleStage stage,
            String note) {
    }

    public record PublishVersionRequest(
            @NotNull VersionBumpType bumpType,
            @NotBlank @Size(max = 500) String changelogNote) {
    }

    public record WorkflowStepItem(
            int step,
            String label,
            String status) {
    }

    public record WorkflowCardResponse(
            Long policyId,
            String policyCode,
            String version,
            String title,
            LifecycleStage lifecycleStage,
            String lifecycleStageLabel,
            String owner,
            String nextApprover,
            int currentStep,
            String reviewerNote,
            List<WorkflowStepItem> steps) {
    }

    public record WorkflowActionRequest(
            @Size(max = 1000) String note) {
    }

    public record CampaignResponse(
            Long id,
            String campaignCode,
            Long policyId,
            String policyCode,
            String policyTitle,
            String title,
            String targetAudience,
            int audienceTotal,
            int completedCount,
            int pendingCount,
            int completionPercent,
            LocalDate dueDate,
            CampaignStatus status,
            String statusLabel,
            int remindersSent,
            Instant lastReminderAt) {
    }

    public record CampaignCreateRequest(
            @NotBlank @Size(max = 255) String title,
            @NotBlank @Size(max = 160) String targetAudience,
            @Min(1) Integer audienceTotal,
            @NotNull LocalDate dueDate,
            @NotNull Long policyId) {
    }

    public record ReminderResponse(
            String target,
            int remindersSent,
            Instant sentAt,
            String message) {
    }

    public record TraceabilityRowResponse(
            Long policyId,
            String policyCode,
            String title,
            List<String> isoControls,
            List<String> pciRequirements,
            List<String> linkedRisks,
            List<String> linkedExceptions,
            String latestVersion,
            LocalDate lastAuditSignoffDate) {
    }

    public record AiGapItemResponse(
            Long id,
            String gapCode,
            Long policyId,
            String policyCode,
            String policyTitle,
            String framework,
            String controlRef,
            String description,
            AiGapSeverity severity,
            AiGapStatus status) {
    }

    public record AiGapCheckResponse(
            String scanTitle,
            long openGapCount,
            long totalGapCount,
            List<AiGapItemResponse> gaps) {
    }

    public record DraftRevisionResultResponse(
            AiGapItemResponse gap,
            PolicyDetailResponse policy,
            String message) {
    }
}
