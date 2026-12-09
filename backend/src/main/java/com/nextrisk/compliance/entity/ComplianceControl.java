package com.nextrisk.compliance.entity;

import com.nextrisk.compliance.ComplianceEnums.ComplianceFramework;
import com.nextrisk.compliance.ComplianceEnums.ComplianceStatus;
import com.nextrisk.compliance.ComplianceEnums.GapSeverity;
import com.nextrisk.compliance.ComplianceEnums.ThemeGroup;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "compliance_controls")
public class ComplianceControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "control_code", nullable = false, unique = true, length = 40)
    private String controlCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ComplianceFramework framework;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 120)
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(name = "theme_group", nullable = false, length = 40)
    private ThemeGroup themeGroup;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private ComplianceStatus status = ComplianceStatus.NON_COMPLIANT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GapSeverity severity = GapSeverity.MEDIUM;

    @Column(length = 120)
    private String owner;

    @Column(name = "linked_risk_code", length = 40)
    private String linkedRiskCode;

    @Column(name = "linked_cve_id", length = 40)
    private String linkedCveId;

    @Column(name = "linked_assets", length = 300)
    private String linkedAssets;

    @Column(name = "business_service_id")
    private Long businessServiceId;

    @Column(name = "business_service_name", length = 160)
    private String businessServiceName;

    @Column(name = "gap_description", length = 2000)
    private String gapDescription;

    @Column(name = "cap_task_code", length = 30)
    private String capTaskCode;

    @Column(name = "target_closure_date")
    private LocalDate targetClosureDate;

    @Column(name = "remediated_at")
    private Instant remediatedAt;

    @Column(nullable = false)
    private boolean sample;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getControlCode() { return controlCode; }
    public void setControlCode(String controlCode) { this.controlCode = controlCode; }
    public ComplianceFramework getFramework() { return framework; }
    public void setFramework(ComplianceFramework framework) { this.framework = framework; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain; }
    public ThemeGroup getThemeGroup() { return themeGroup; }
    public void setThemeGroup(ThemeGroup themeGroup) { this.themeGroup = themeGroup; }
    public ComplianceStatus getStatus() { return status; }
    public void setStatus(ComplianceStatus status) { this.status = status; }
    public GapSeverity getSeverity() { return severity; }
    public void setSeverity(GapSeverity severity) { this.severity = severity; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getLinkedRiskCode() { return linkedRiskCode; }
    public void setLinkedRiskCode(String linkedRiskCode) { this.linkedRiskCode = linkedRiskCode; }
    public String getLinkedCveId() { return linkedCveId; }
    public void setLinkedCveId(String linkedCveId) { this.linkedCveId = linkedCveId; }
    public String getLinkedAssets() { return linkedAssets; }
    public void setLinkedAssets(String linkedAssets) { this.linkedAssets = linkedAssets; }
    public Long getBusinessServiceId() { return businessServiceId; }
    public void setBusinessServiceId(Long businessServiceId) { this.businessServiceId = businessServiceId; }
    public String getBusinessServiceName() { return businessServiceName; }
    public void setBusinessServiceName(String businessServiceName) { this.businessServiceName = businessServiceName; }
    public String getGapDescription() { return gapDescription; }
    public void setGapDescription(String gapDescription) { this.gapDescription = gapDescription; }
    public String getCapTaskCode() { return capTaskCode; }
    public void setCapTaskCode(String capTaskCode) { this.capTaskCode = capTaskCode; }
    public LocalDate getTargetClosureDate() { return targetClosureDate; }
    public void setTargetClosureDate(LocalDate targetClosureDate) { this.targetClosureDate = targetClosureDate; }
    public Instant getRemediatedAt() { return remediatedAt; }
    public void setRemediatedAt(Instant remediatedAt) { this.remediatedAt = remediatedAt; }
    public boolean isSample() { return sample; }
    public void setSample(boolean sample) { this.sample = sample; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
