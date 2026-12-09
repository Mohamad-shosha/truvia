package com.nextrisk.asset.entity;

import com.nextrisk.asset.AssetEnums.AssetEnvironment;
import com.nextrisk.asset.AssetEnums.AssetStatus;
import com.nextrisk.asset.AssetEnums.AssetType;
import com.nextrisk.asset.AssetEnums.CriticalityTier;
import com.nextrisk.asset.AssetEnums.CveSeverity;
import com.nextrisk.asset.AssetEnums.DataClassification;
import com.nextrisk.asset.AssetEnums.LifecycleStage;
import com.nextrisk.auth.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "assets")
public class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", nullable = false, length = 30)
    private AssetType assetType;

    @Column(nullable = false, length = 100)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private AssetStatus status = AssetStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_stage", nullable = false, length = 35)
    private LifecycleStage lifecycleStage = LifecycleStage.IN_SERVICE;

    @Column(length = 120)
    private String owner;

    @Column(length = 120)
    private String department;

    @Column(length = 140)
    private String location;

    @Column(name = "valuation_usd", precision = 15, scale = 2)
    private BigDecimal valuationUsd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CriticalityTier criticality;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "business_service_id")
    private BusinessService businessService;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_classification", length = 35)
    private DataClassification dataClassification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private AssetEnvironment environment = AssetEnvironment.PRODUCTION;

    @Column(name = "hostname_or_ip", length = 200)
    private String hostnameOrIp;

    @Column(name = "internet_facing", nullable = false)
    private boolean internetFacing = false;

    @Column(nullable = false)
    private boolean managed = true;

    @Column(name = "monitoring_tool", length = 100)
    private String monitoringTool;

    @Column(length = 2000)
    private String description;

    @Column(name = "open_cve_count", nullable = false)
    private int openCveCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "highest_cve_severity", length = 20)
    private CveSeverity highestCveSeverity = CveSeverity.NONE;

    @Column(name = "exposure_summary", length = 300)
    private String exposureSummary;

    @Column(name = "last_reviewed_at")
    private Instant lastReviewedAt;

    @Column(nullable = false)
    private boolean sample = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Asset() {
    }

    public Asset(Instant now) {
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public AssetType getAssetType() { return assetType; }
    public void setAssetType(AssetType assetType) { this.assetType = assetType; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public AssetStatus getStatus() { return status; }
    public void setStatus(AssetStatus status) { this.status = status; }
    public LifecycleStage getLifecycleStage() { return lifecycleStage; }
    public void setLifecycleStage(LifecycleStage lifecycleStage) { this.lifecycleStage = lifecycleStage; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public BigDecimal getValuationUsd() { return valuationUsd; }
    public void setValuationUsd(BigDecimal valuationUsd) { this.valuationUsd = valuationUsd; }
    public CriticalityTier getCriticality() { return criticality; }
    public void setCriticality(CriticalityTier criticality) { this.criticality = criticality; }
    public BusinessService getBusinessService() { return businessService; }
    public void setBusinessService(BusinessService businessService) { this.businessService = businessService; }
    public DataClassification getDataClassification() { return dataClassification; }
    public void setDataClassification(DataClassification dataClassification) { this.dataClassification = dataClassification; }
    public AssetEnvironment getEnvironment() { return environment; }
    public void setEnvironment(AssetEnvironment environment) { this.environment = environment; }
    public String getHostnameOrIp() { return hostnameOrIp; }
    public void setHostnameOrIp(String hostnameOrIp) { this.hostnameOrIp = hostnameOrIp; }
    public boolean isInternetFacing() { return internetFacing; }
    public void setInternetFacing(boolean internetFacing) { this.internetFacing = internetFacing; }
    public boolean isManaged() { return managed; }
    public void setManaged(boolean managed) { this.managed = managed; }
    public String getMonitoringTool() { return monitoringTool; }
    public void setMonitoringTool(String monitoringTool) { this.monitoringTool = monitoringTool; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getOpenCveCount() { return openCveCount; }
    public void setOpenCveCount(int openCveCount) { this.openCveCount = openCveCount; }
    public CveSeverity getHighestCveSeverity() { return highestCveSeverity; }
    public void setHighestCveSeverity(CveSeverity highestCveSeverity) { this.highestCveSeverity = highestCveSeverity; }
    public String getExposureSummary() { return exposureSummary; }
    public void setExposureSummary(String exposureSummary) { this.exposureSummary = exposureSummary; }
    public Instant getLastReviewedAt() { return lastReviewedAt; }
    public void setLastReviewedAt(Instant lastReviewedAt) { this.lastReviewedAt = lastReviewedAt; }
    public boolean isSample() { return sample; }
    public void setSample(boolean sample) { this.sample = sample; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
