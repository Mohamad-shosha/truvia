package com.nextrisk.audit.dto;

import com.nextrisk.activity.ActivityService.ActivityResponse;
import com.nextrisk.audit.InternalAuditEnums.AuditFramework;
import com.nextrisk.audit.InternalAuditEnums.AuditStage;
import com.nextrisk.audit.InternalAuditEnums.FindingClassification;
import com.nextrisk.audit.InternalAuditEnums.FindingStatus;
import com.nextrisk.audit.InternalAuditEnums.WorkpaperResult;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class InternalAuditDtos {

    private InternalAuditDtos() {
    }

    public record StageCountItem(AuditStage stage, String label, long count, int percentage) {
    }

    public record AuditWatchlistAlert(Long findingId, String findingCode, String severity, String title, String message) {
    }

    public record AuditOverviewResponse(
            long activePlannedAudits,
            long fieldworkCount,
            long openNonConformities,
            long majorNcrOpen,
            long minorNcrOpen,
            long ofiOpen,
            long closedVerifiedCount,
            int auditReadinessScore,
            long controlsTestedCount,
            long totalWorkpapersCount,
            int passRatePct,
            long findingsLinkedToCap,
            long pendingVerificationCount,
            long nextCertificationDays,
            int isoCoveragePct,
            int pciCoveragePct,
            List<StageCountItem> lifecyclePipeline,
            List<AuditWatchlistAlert> watchlistAlerts) {
    }

    public record ReadinessBlockerDto(Long findingId, String findingCode, String referenceTag, String summary) {
    }

    public record AiReadinessScannerResponse(
            int certificationReadinessScore,
            long nextAuditDays,
            String nextAuditLabel,
            List<ReadinessBlockerDto> blockers) {
    }

    public record AuditRequest(
            @NotBlank @Size(max = 220) String title,
            @NotNull AuditFramework framework,
            @NotBlank @Size(max = 500) String scope,
            @NotBlank @Size(max = 120) String leadAuditor,
            AuditStage stage,
            @Min(0) @Max(100) Integer progressPct,
            @NotNull LocalDate targetDate) {
    }

    public record AuditResponse(
            Long id,
            String auditCode,
            String title,
            AuditFramework framework,
            String frameworkLabel,
            String scope,
            String leadAuditor,
            AuditStage stage,
            String stageLabel,
            int progressPct,
            LocalDate targetDate,
            long majorCount,
            long minorCount,
            long ofiCount,
            Instant updatedAt) {
    }

    public record AuditDetailResponse(
            AuditResponse audit,
            List<FindingResponse> findings) {
    }

    public record FindingCreateRequest(
            @NotNull Long auditId,
            @NotBlank @Size(max = 220) String title,
            @NotNull FindingClassification classification,
            @NotBlank @Size(max = 60) String controlRef,
            @Size(max = 160) String targetAssetOrPolicy,
            @Size(max = 40) String linkedRiskCode,
            @Size(max = 40) String linkedCapCode,
            @Size(max = 40) String linkedEvidenceCode,
            @Size(max = 1500) String rootCause,
            @Size(max = 1500) String auditorNotes) {
    }

    public record FindingUpdateRequest(
            FindingStatus status,
            @Size(max = 1500) String rootCause,
            @Size(max = 1500) String auditorNotes) {
    }

    public record FindingResponse(
            Long id,
            String findingCode,
            Long auditId,
            String auditCode,
            String title,
            FindingClassification classification,
            String classificationLabel,
            String controlRef,
            String targetAssetOrPolicy,
            String linkedRiskCode,
            String linkedCapCode,
            String linkedEvidenceCode,
            FindingStatus status,
            String statusLabel,
            String rootCause,
            String auditorNotes,
            Instant closedAt,
            Instant updatedAt) {
    }

    public record WorkpaperCreateRequest(
            @NotNull Long auditId,
            @NotBlank @Size(max = 40) String controlCode,
            @NotBlank @Size(max = 200) String controlTitle,
            @Size(max = 40) String evidenceCode,
            @NotBlank @Size(max = 160) String samplingMethod) {
    }

    public record WorkpaperResultRequest(
            @NotNull WorkpaperResult result,
            @Size(max = 160) String targetAssetOrPolicy) {
    }

    public record WorkpaperResponse(
            Long id,
            Long auditId,
            String auditCode,
            String controlCode,
            String controlTitle,
            String evidenceCode,
            String samplingMethod,
            WorkpaperResult testResult,
            String testResultLabel,
            String testedBy,
            Instant testedAt) {
    }

    public record WorkpaperTestOutcomeResponse(
            WorkpaperResponse workpaper,
            FindingResponse autoCreatedFinding) {
    }

    public record TraceabilityTabResponse(
            List<FindingResponse> matrix,
            List<ActivityResponse> governanceLog) {
    }
}
