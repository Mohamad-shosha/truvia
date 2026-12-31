package com.nextrisk.asset.dto;

import com.nextrisk.asset.AssetEnums.AssetEnvironment;
import com.nextrisk.asset.AssetEnums.AssetStatus;
import com.nextrisk.asset.AssetEnums.AssetType;
import com.nextrisk.asset.AssetEnums.CriticalityTier;
import com.nextrisk.asset.AssetEnums.CveSeverity;
import com.nextrisk.asset.AssetEnums.DataClassification;
import com.nextrisk.asset.AssetEnums.LifecycleStage;
import com.nextrisk.asset.AssetEnums.ServiceStatus;
import com.nextrisk.asset.entity.Asset;
import com.nextrisk.asset.entity.BusinessService;
import com.nextrisk.asset.entity.ServiceAssetDependency;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class AssetDtos {

    private AssetDtos() {
    }

    // ---- Requests ----

    @Schema(description = "Create or update an enterprise asset.")
    public record AssetRequest(
            @NotBlank(message = "Asset name is required") @Size(max = 160) String name,
            @NotNull(message = "Asset type is required") AssetType assetType,
            @NotBlank(message = "Asset category is required") @Size(max = 100) String category,
            AssetStatus status,
            LifecycleStage lifecycleStage,
            @Size(max = 120) String owner,
            @Size(max = 120) String department,
            @Size(max = 140) String location,
            @DecimalMin(value = "0.00", message = "Valuation cannot be negative") BigDecimal valuationUsd,
            @NotNull(message = "Business criticality is required") CriticalityTier criticality,
            Long businessServiceId,
            DataClassification dataClassification,
            @NotNull(message = "Environment is required") AssetEnvironment environment,
            @Size(max = 200) String hostnameOrIp,
            Boolean internetFacing,
            Boolean managed,
            @Size(max = 100) String monitoringTool,
            @Size(max = 2000) String description,
            @Min(value = 0, message = "Open CVE count cannot be negative") Integer openCveCount,
            CveSeverity highestCveSeverity,
            @Size(max = 300) String exposureSummary) {
    }

    @Schema(description = "Create or update a business service.")
    public record BusinessServiceRequest(
            @NotBlank(message = "Service name is required") @Size(max = 160) String name,
            @NotBlank(message = "Business unit is required") @Size(max = 120) String businessUnit,
            @NotBlank(message = "Owner is required") @Size(max = 120) String owner,
            @NotNull(message = "Criticality tier is required") CriticalityTier criticality,
            @NotBlank(message = "Availability target / SLA is required") @Size(max = 120) String availabilityTarget,
            ServiceStatus status,
            @Size(max = 2000) String description) {
    }

    @Schema(description = "Create a formal dependency between a business service and a supporting asset.")
    public record DependencyRequest(
            @NotNull(message = "Business service ID is required") Long businessServiceId,
            @NotNull(message = "Asset ID is required") Long assetId,
            @NotBlank(message = "Relationship description is required") @Size(max = 200) String relationship,
            @NotNull(message = "Criticality is required") CriticalityTier criticality,
            Boolean validated,
            @Size(max = 500) String notes) {
    }

    // ---- Responses ----

    public record AssetResponse(
            Long id, String code, String name,
            AssetType assetType, String assetTypeLabel, String category,
            AssetStatus status, LifecycleStage lifecycleStage, String lifecycleStageLabel,
            String owner, String department, String location,
            BigDecimal valuationUsd,
            CriticalityTier criticality, String criticalityLabel,
            Long businessServiceId, String businessServiceCode, String businessServiceName,
            DataClassification dataClassification, String dataClassificationLabel,
            AssetEnvironment environment, String hostnameOrIp,
            boolean internetFacing, boolean managed, String monitoringTool, String description,
            int openCveCount, CveSeverity highestCveSeverity, String exposureSummary,
            Instant lastReviewedAt, boolean reviewCurrent,
            boolean sample, String createdBy, Instant createdAt, Instant updatedAt) {

        public static AssetResponse from(Asset a, boolean reviewCurrent) {
            BusinessService bs = a.getBusinessService();
            return new AssetResponse(
                    a.getId(), a.getCode(), a.getName(),
                    a.getAssetType(), a.getAssetType().label(), a.getCategory(),
                    a.getStatus(), a.getLifecycleStage(), a.getLifecycleStage().label(),
                    a.getOwner(), a.getDepartment(), a.getLocation(),
                    a.getValuationUsd(),
                    a.getCriticality(), a.getCriticality().label(),
                    bs == null ? null : bs.getId(),
                    bs == null ? null : bs.getCode(),
                    bs == null ? null : bs.getName(),
                    a.getDataClassification(),
                    a.getDataClassification() == null ? null : a.getDataClassification().label(),
                    a.getEnvironment(), a.getHostnameOrIp(),
                    a.isInternetFacing(), a.isManaged(), a.getMonitoringTool(), a.getDescription(),
                    a.getOpenCveCount(), a.getHighestCveSeverity(), a.getExposureSummary(),
                    a.getLastReviewedAt(), reviewCurrent,
                    a.isSample(),
                    a.getCreatedBy() == null ? null : a.getCreatedBy().getFullName(),
                    a.getCreatedAt(), a.getUpdatedAt());
        }
    }

    public record AssetDetailResponse(
            AssetResponse asset,
            List<DependencyResponse> dependencies) {
    }

    public record AssetPageResponse(
            List<AssetResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record BusinessServiceResponse(
            Long id, String code, String name, String businessUnit, String owner,
            CriticalityTier criticality, String criticalityLabel,
            String availabilityTarget, ServiceStatus status, String description,
            long supportingAssetsCount, boolean sample,
            String createdBy, Instant createdAt, Instant updatedAt) {

        public static BusinessServiceResponse from(BusinessService bs, long supportingAssetsCount) {
            return new BusinessServiceResponse(
                    bs.getId(), bs.getCode(), bs.getName(), bs.getBusinessUnit(), bs.getOwner(),
                    bs.getCriticality(), bs.getCriticality().label(),
                    bs.getAvailabilityTarget(), bs.getStatus(), bs.getDescription(),
                    supportingAssetsCount, bs.isSample(),
                    bs.getCreatedBy() == null ? null : bs.getCreatedBy().getFullName(),
                    bs.getCreatedAt(), bs.getUpdatedAt());
        }
    }

    public record BusinessServiceDetailResponse(
            BusinessServiceResponse service,
            List<AssetResponse> supportingAssets,
            List<DependencyResponse> dependencies) {
    }

    public record DependencyResponse(
            Long id,
            Long businessServiceId, String businessServiceCode, String businessServiceName,
            Long assetId, String assetCode, String assetName,
            AssetType assetType, AssetEnvironment assetEnvironment, boolean assetInternetFacing,
            String relationship, CriticalityTier criticality, String criticalityLabel,
            boolean validated, String notes, Instant createdAt) {

        public static DependencyResponse from(ServiceAssetDependency d) {
            BusinessService bs = d.getBusinessService();
            Asset a = d.getAsset();
            return new DependencyResponse(
                    d.getId(),
                    bs.getId(), bs.getCode(), bs.getName(),
                    a.getId(), a.getCode(), a.getName(),
                    a.getAssetType(), a.getEnvironment(), a.isInternetFacing(),
                    d.getRelationship(), d.getCriticality(), d.getCriticality().label(),
                    d.isValidated(), d.getNotes(), d.getCreatedAt());
        }

        public static DependencyResponse fromMappedAsset(Asset a) {
            BusinessService bs = a.getBusinessService();
            String relationship = (a.getCategory() != null && !a.getCategory().isBlank())
                    ? a.getCategory() + " supporting " + bs.getName()
                    : "Supports " + bs.getName();
            return new DependencyResponse(
                    -a.getId(),
                    bs.getId(), bs.getCode(), bs.getName(),
                    a.getId(), a.getCode(), a.getName(),
                    a.getAssetType(), a.getEnvironment(), a.isInternetFacing(),
                    relationship, a.getCriticality(), a.getCriticality().label(),
                    false, "Auto-mapped from asset business service", a.getCreatedAt());
        }
    }

    // ---- Overview / Analytics / Exposure / Governance ----

    public record TypeDistribution(AssetType type, String label, long count, int percentage) {
    }

    public record MetricRatio(long count, long total, int percentage) {
    }

    public record AssetGovernanceSummary(
            MetricRatio ownershipAssigned,
            MetricRatio dataClassificationApplied,
            MetricRatio inventoryReviewedAttested,
            MetricRatio businessServiceMapped) {
    }

    public record AssetOverviewResponse(
            long totalAssets,
            long criticalAssets,
            long internetFacingAssets,
            long unmanagedAssets,
            long businessServicesCount,
            long openCveAssets,
            List<TypeDistribution> distributionByType,
            Map<CriticalityTier, Long> byCriticality,
            AssetGovernanceSummary governance) {
    }

    public record ExposureItemResponse(
            Long assetId,
            String assetCode,
            String assetName,
            String findingHighlight,
            String technicalExposure,
            String businessContext,
            CriticalityTier priority,
            boolean internetFacing,
            int openCveCount,
            CveSeverity highestCveSeverity) {
    }

    public record LifecycleStageSummary(
            LifecycleStage stage,
            String label,
            String description,
            long assetCount) {
    }

    public record GovernanceDetailResponse(
            String policyReference,
            List<LifecycleStageSummary> lifecycleStages,
            AssetGovernanceSummary checklist) {
    }
}
