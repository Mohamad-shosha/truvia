package com.nextrisk.controllibrary.dto;

import com.nextrisk.controllibrary.ControlLibraryEnums.AnnexTheme;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlEffectiveness;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlType;
import com.nextrisk.controllibrary.ControlLibraryEnums.CybersecurityConcept;
import com.nextrisk.controllibrary.ControlLibraryEnums.EvidenceStatus;
import com.nextrisk.controllibrary.ControlLibraryEnums.EvidenceType;
import com.nextrisk.controllibrary.ControlLibraryEnums.ImplementationStatus;
import com.nextrisk.controllibrary.ControlLibraryEnums.JustificationReason;
import com.nextrisk.controllibrary.ControlLibraryEnums.SecurityDomain;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ControlLibraryDtos {

    private ControlLibraryDtos() {
    }

    public record ThemeCardSummary(
            AnnexTheme theme,
            String code,
            String label,
            int isoTotalControls,
            long catalogTotal,
            long applicableCount,
            long implementedCount,
            long excludedCount,
            int readinessPct) {
    }

    public record ControlLibraryOverviewResponse(
            long totalControls,
            long implementedCount,
            int implementedReadinessPct,
            long partialCount,
            long notImplementedCount,
            long excludedCount,
            int evidenceLinkedPct,
            long evidenceArtifactsCount,
            List<ThemeCardSummary> themes) {
    }

    public record SoaSummaryResponse(
            long applicableCount,
            long totalControls,
            long excludedCount,
            int implementationRatePct,
            LocalDate generatedDate,
            List<ThemeCardSummary> themeBreakdown) {
    }

    public record AnnexControlRequest(
            @NotBlank @Size(max = 30) String controlCode,
            @NotBlank @Size(max = 200) String title,
            @NotNull AnnexTheme theme,
            @Size(max = 2000) String descriptionGuidance,
            Boolean applicable,
            JustificationReason justificationReason,
            @Size(max = 1000) String justificationNotes,
            ImplementationStatus implementationStatus,
            ControlEffectiveness effectiveness,
            @Size(max = 120) String owner,
            @Size(max = 300) String linkedRisks,
            @Size(max = 300) String linkedAssets,
            @Size(max = 100) String pciDssMapping,
            @Size(max = 100) String nistCsfMapping,
            ControlType controlType,
            @Size(max = 30) String infosecProperties,
            CybersecurityConcept cybersecurityConcept,
            @Size(max = 100) String operationalCapability,
            SecurityDomain securityDomain,
            @Size(max = 40) String linkedCapCode,
            LocalDate lastReviewedDate) {
    }

    public record AnnexControlResponse(
            Long id,
            String controlCode,
            String title,
            AnnexTheme theme,
            String themeCode,
            String themeLabel,
            String descriptionGuidance,
            boolean applicable,
            JustificationReason justificationReason,
            String justificationReasonLabel,
            String justificationNotes,
            ImplementationStatus implementationStatus,
            String implementationStatusLabel,
            ControlEffectiveness effectiveness,
            String effectivenessLabel,
            String owner,
            List<String> linkedRisks,
            List<String> linkedAssets,
            String pciDssMapping,
            String nistCsfMapping,
            ControlType controlType,
            String controlTypeLabel,
            String infosecProperties,
            CybersecurityConcept cybersecurityConcept,
            String cybersecurityConceptLabel,
            String operationalCapability,
            SecurityDomain securityDomain,
            String securityDomainLabel,
            String linkedCapCode,
            LocalDate lastReviewedDate,
            long evidenceCount,
            Instant updatedAt) {
    }

    public record AnnexControlPageResponse(
            List<AnnexControlResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record SoaPageResponse(
            long totalControls,
            Map<String, Long> reasonCounts,
            List<AnnexControlResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record ApplicabilityToggleRequest(
            @NotNull Boolean applicable,
            JustificationReason justificationReason,
            @Size(max = 1000) String justificationNotes) {
    }

    public record ApplicabilityToggleResponse(
            AnnexControlResponse control,
            int implementedReadinessPct,
            long applicableCount,
            long excludedCount) {
    }

    public record EvidenceAttachRequest(
            @NotBlank @Size(max = 220) String documentName,
            EvidenceType evidenceType,
            EvidenceStatus status) {
    }

    public record EvidenceArtifactResponse(
            Long id,
            Long controlId,
            String documentName,
            EvidenceType evidenceType,
            String evidenceTypeLabel,
            EvidenceStatus status,
            String statusLabel,
            String uploadedBy,
            LocalDate uploadedDate) {
    }

    public record AnnexControlDetailResponse(
            AnnexControlResponse control,
            List<EvidenceArtifactResponse> evidence) {
    }

    public record CrossFrameworkRow(
            Long id,
            String controlCode,
            String title,
            String pciDssMapping,
            String nistCsfMapping,
            long sharedEvidenceCount,
            ImplementationStatus implementationStatus,
            String implementationStatusLabel) {
    }

    public record AttributeMatrixRow(
            Long id,
            String controlCode,
            String title,
            ControlType controlType,
            String controlTypeLabel,
            String infosecProperties,
            CybersecurityConcept cybersecurityConcept,
            String cybersecurityConceptLabel,
            String operationalCapability,
            SecurityDomain securityDomain,
            String securityDomainLabel) {
    }
}
