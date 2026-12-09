package com.nextrisk.compliance.dto;

import com.nextrisk.compliance.ComplianceEnums.AiAlertSeverity;
import com.nextrisk.compliance.ComplianceEnums.AiAlertType;
import com.nextrisk.compliance.ComplianceEnums.ChecklistCategory;
import com.nextrisk.compliance.ComplianceEnums.ComplianceFramework;
import com.nextrisk.compliance.ComplianceEnums.ComplianceStatus;
import com.nextrisk.compliance.ComplianceEnums.EvidenceVerificationStatus;
import com.nextrisk.compliance.ComplianceEnums.GapSeverity;
import com.nextrisk.compliance.ComplianceEnums.ThemeGroup;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ComplianceDtos {

    private ComplianceDtos() {
    }

    // ─── Overview (Top 6 KPIs + 3 Summary Cards) ────────────────────────────────────

    public record ThemeReadinessItem(
            ThemeGroup themeGroup,
            String label,
            long totalControls,
            long compliantControls,
            int readinessPercentage) {
    }

    public record AiAlertResponse(
            Long id,
            AiAlertType alertType,
            AiAlertSeverity severity,
            String title,
            String message,
            Long controlId,
            String controlCode,
            boolean resolved,
            Instant createdAt) {
    }

    public record ComplianceOverviewResponse(
            int overallComplianceScore,
            int iso27001Score,
            long isoImplementedCount,
            long isoTotalCount,
            int pciDssScore,
            long pciOpenGapsCount,
            long openComplianceGaps,
            long openCriticalGaps,
            long openHighGaps,
            int verifiedEvidencePercentage,
            long pendingReviewEvidenceCount,
            long activeRemediationCaps,
            long overdueCapsCount,
            long onTrackCapsCount,
            int externalAuditReadinessScore,
            List<ThemeReadinessItem> isoThemesReadiness,
            List<ThemeReadinessItem> pciRequirementsReadiness,
            List<AiAlertResponse> aiAlerts) {
    }

    // ─── Controls & Gap Register (Tab 1 + Log Gap / Gap Details Modals) ────────────

    public record ControlRequest(
            @NotBlank(message = "Control / Req ID is required") @Size(max = 40) String controlCode,
            @NotNull(message = "Framework is required") ComplianceFramework framework,
            @NotBlank(message = "Control title is required") @Size(max = 200) String title,
            @NotBlank(message = "Domain is required") @Size(max = 120) String domain,
            ThemeGroup themeGroup,
            @NotNull(message = "Status is required") ComplianceStatus status,
            @NotNull(message = "Gap severity is required") GapSeverity severity,
            @Size(max = 120) String owner,
            @Size(max = 40) String linkedRiskCode,
            @Size(max = 40) String linkedCveId,
            @Size(max = 300) String linkedAssets,
            Long businessServiceId,
            @Size(max = 160) String businessServiceName,
            @Size(max = 2000) String gapDescription,
            @Size(max = 30) String capTaskCode,
            LocalDate targetClosureDate) {
    }

    public record ControlResponse(
            Long id,
            String controlCode,
            ComplianceFramework framework,
            String frameworkLabel,
            String title,
            String domain,
            ThemeGroup themeGroup,
            String themeGroupLabel,
            ComplianceStatus status,
            String statusLabel,
            GapSeverity severity,
            String severityLabel,
            String owner,
            String linkedRiskCode,
            String linkedCveId,
            String linkedAssets,
            Long businessServiceId,
            String businessServiceName,
            String gapDescription,
            String capTaskCode,
            LocalDate targetClosureDate,
            Instant remediatedAt,
            long evidenceCount,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record ControlPageResponse(
            List<ControlResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record ControlDetailResponse(
            ControlResponse control,
            List<EvidenceResponse> evidence) {
    }

    public record EscalateCapRequest(
            @Size(max = 30) String capTaskCode,
            LocalDate targetClosureDate) {
    }

    // ─── Open Gaps & Remediation CAP (Tab 3) ────────────────────────────────────────

    public record OpenGapsPageResponse(
            long activeTasks,
            long criticalCount,
            long highCount,
            long mediumCount,
            long lowCount,
            long overdueCount,
            List<ControlResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    // ─── Compliance Evidence (Upload Modal & Gap Details) ───────────────────────────

    public record EvidenceCreateRequest(
            @NotBlank(message = "Evidence artifact name is required") @Size(max = 200) String artifactName,
            EvidenceVerificationStatus verificationStatus,
            @Size(max = 500) String notes) {
    }

    public record EvidenceStatusRequest(
            @NotNull(message = "Verification status is required") EvidenceVerificationStatus verificationStatus,
            @Size(max = 500) String notes) {
    }

    public record EvidenceResponse(
            Long id,
            Long controlId,
            String controlCode,
            String artifactName,
            String fileName,
            String contentType,
            long fileSizeBytes,
            boolean hasFile,
            EvidenceVerificationStatus verificationStatus,
            String verificationStatusLabel,
            Instant verifiedAt,
            String notes,
            Instant createdAt) {
    }

    // ─── ISO <-> PCI Cross-Mapping Matrix (Tab 2) ───────────────────────────────────

    public record CrossMappingRequest(
            @NotBlank(message = "ISO control code is required") @Size(max = 40) String isoControlCode,
            @NotBlank(message = "ISO control label is required") @Size(max = 160) String isoControlLabel,
            @NotBlank(message = "PCI requirement label is required") @Size(max = 120) String pciRequirementLabel,
            @NotBlank(message = "Control objective is required") @Size(max = 300) String controlObjective,
            @NotBlank(message = "Shared evidence artifacts are required") @Size(max = 500) String sharedEvidenceArtifacts,
            @NotNull(message = "Coverage status is required") ComplianceStatus coverageStatus,
            @Size(max = 20) String mappingVersion) {
    }

    public record CrossMappingResponse(
            Long id,
            String isoControlCode,
            String isoControlLabel,
            String pciRequirementLabel,
            String controlObjective,
            String sharedEvidenceArtifacts,
            ComplianceStatus coverageStatus,
            String coverageStatusLabel,
            String mappingVersion,
            Instant updatedAt) {
    }

    public record CrossMappingListResponse(
            long totalMapped,
            long compliantCount,
            long partialCount,
            long nonCompliantCount,
            String mappingVersion,
            List<CrossMappingResponse> items) {
    }

    // ─── External Audit Readiness Checklist (Tab 4) ─────────────────────────────────

    public record ChecklistItemCreateRequest(
            @NotNull(message = "Category is required") ChecklistCategory category,
            @NotBlank(message = "Checklist item title is required") @Size(max = 255) String title,
            Integer displayOrder) {
    }

    public record ChecklistToggleRequest(
            @NotNull(message = "completed flag is required") Boolean completed) {
    }

    public record ChecklistItemResponse(
            Long id,
            ChecklistCategory category,
            String categoryLabel,
            String title,
            boolean completed,
            String completedBy,
            Instant completedAt,
            int displayOrder) {
    }

    public record ChecklistCategoryGroup(
            ChecklistCategory category,
            String label,
            long completedCount,
            long totalCount,
            List<ChecklistItemResponse> items) {
    }

    public record ChecklistResponse(
            int overallReadinessPercentage,
            long completedCount,
            long totalCount,
            List<ChecklistCategoryGroup> categories) {
    }

    public record ChecklistToggleResponse(
            ChecklistItemResponse item,
            int overallReadinessPercentage,
            long completedCount,
            long totalCount) {
    }

    // ─── AI Gap Mapper Run Response ─────────────────────────────────────────────────

    public record AiGapMapperRunResponse(
            int scannedControls,
            int generatedAlerts,
            List<AiAlertResponse> alerts) {
    }
}
