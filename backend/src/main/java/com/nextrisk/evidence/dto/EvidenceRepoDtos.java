package com.nextrisk.evidence.dto;

import com.nextrisk.evidence.EvidenceRepoEnums.AiCheckStatus;
import com.nextrisk.evidence.EvidenceRepoEnums.CollectionCadence;
import com.nextrisk.evidence.EvidenceRepoEnums.CollectionMethod;
import com.nextrisk.evidence.EvidenceRepoEnums.FileType;
import com.nextrisk.evidence.EvidenceRepoEnums.FrameworkScope;
import com.nextrisk.evidence.EvidenceRepoEnums.ReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class EvidenceRepoDtos {

    private EvidenceRepoDtos() {
    }

    public record AlertItem(
            Long artifactId,
            String evidenceCode,
            String alertType,
            String severity,
            String title,
            String message) {
    }

    public record EvidenceRepoOverviewResponse(
            long totalArtifacts,
            int approvedVerifiedPct,
            long pendingReviewCount,
            long aiValidationAlertsCount,
            long expiringSoon30dCount,
            int multiFrameworkReusePct,
            int isoCoveragePct,
            int pciCoveragePct,
            int automatedCollectorPct,
            int manualUploadsPct,
            long freshValidCount,
            long expiredStaleCount,
            long automatedSyncActiveCount,
            List<AlertItem> alerts) {
    }

    public record ArtifactCreateRequest(
            @NotBlank @Size(max = 220) String title,
            @NotBlank @Size(max = 255) String fileName,
            FileType fileType,
            @Size(max = 40) String fileSizeLabel,
            FrameworkScope frameworkScope,
            CollectionMethod collectionMethod,
            @Size(max = 400) String linkedControls,
            @Size(max = 160) String linkedAsset,
            @Size(max = 160) String linkedService,
            @Size(max = 200) String linkedRisks,
            @NotBlank @Size(max = 120) String owner,
            @NotNull LocalDate validUntil) {
    }

    public record ArtifactUpdateRequest(
            ReviewStatus reviewStatus,
            @Size(max = 1500) String reviewerNotes,
            LocalDate validUntil) {
    }

    public record AiCheckBreakdownItem(String label, boolean passed) {
    }

    public record AuditTrailEntry(Long id, String eventText, Instant createdAt) {
    }

    public record ArtifactResponse(
            Long id,
            String evidenceCode,
            String title,
            String fileName,
            FileType fileType,
            String fileTypeLabel,
            String fileSizeLabel,
            String versionLabel,
            String sha256Hash,
            FrameworkScope frameworkScope,
            String frameworkScopeLabel,
            CollectionMethod collectionMethod,
            String collectionMethodLabel,
            List<String> linkedControls,
            String linkedAsset,
            String linkedService,
            List<String> linkedRisks,
            String owner,
            AiCheckStatus aiCheckStatus,
            String aiCheckStatusLabel,
            int aiConfidencePct,
            String aiFindingSummary,
            ReviewStatus reviewStatus,
            String reviewStatusLabel,
            String reviewerNotes,
            String linkedCapCode,
            LocalDate uploadedDate,
            LocalDate validUntil,
            Instant updatedAt) {
    }

    public record ArtifactDetailResponse(
            ArtifactResponse artifact,
            List<AiCheckBreakdownItem> aiChecks,
            List<AuditTrailEntry> auditTrail) {
    }

    public record ArtifactPageResponse(
            List<ArtifactResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record AiVerifierRunResponse(
            int scannedArtifacts,
            int verifiedCount,
            int flaggedCount,
            int expiredCount) {
    }

    public record ScheduleCreateRequest(
            @NotBlank @Size(max = 220) String artifactTitle,
            @Size(max = 30) String linkedEvidenceCode,
            @NotNull CollectionCadence cadence,
            @NotBlank @Size(max = 300) String controlsCovered,
            @NotBlank @Size(max = 160) String collectionSource,
            @NotNull LocalDate nextDueDate) {
    }

    public record ScheduleResponse(
            Long id,
            String scheduleCode,
            String artifactTitle,
            String linkedEvidenceCode,
            CollectionCadence cadence,
            String cadenceLabel,
            List<String> controlsCovered,
            String collectionSource,
            LocalDate nextDueDate,
            long daysRemaining,
            boolean overdue,
            Instant lastCollectedAt) {
    }

    public record AuditBundleCard(
            String packageCode,
            String title,
            String subtitle,
            int readinessPct,
            long verifiedArtifactsCount,
            long totalArtifactsCount) {
    }

    public record MultiFrameworkCrossMappingRow(
            Long id,
            String evidenceCode,
            String title,
            List<String> isoControls,
            List<String> pciRequirements,
            String linkedAsset,
            ReviewStatus reviewStatus,
            String reviewStatusLabel) {
    }

    public record PackagesTabResponse(
            List<AuditBundleCard> bundles,
            List<MultiFrameworkCrossMappingRow> crossMappings) {
    }
}
