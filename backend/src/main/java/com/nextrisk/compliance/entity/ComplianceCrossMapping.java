package com.nextrisk.compliance.entity;

import com.nextrisk.compliance.ComplianceEnums.ComplianceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "compliance_cross_mappings")
public class ComplianceCrossMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "iso_control_code", nullable = false, length = 40)
    private String isoControlCode;

    @Column(name = "iso_control_label", nullable = false, length = 160)
    private String isoControlLabel;

    @Column(name = "pci_requirement_label", nullable = false, length = 120)
    private String pciRequirementLabel;

    @Column(name = "control_objective", nullable = false, length = 300)
    private String controlObjective;

    @Column(name = "shared_evidence_artifacts", nullable = false, length = 500)
    private String sharedEvidenceArtifacts;

    @Enumerated(EnumType.STRING)
    @Column(name = "coverage_status", nullable = false, length = 25)
    private ComplianceStatus coverageStatus = ComplianceStatus.PARTIAL;

    @Column(name = "mapping_version", nullable = false, length = 20)
    private String mappingVersion = "2024.4";

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getIsoControlCode() { return isoControlCode; }
    public void setIsoControlCode(String isoControlCode) { this.isoControlCode = isoControlCode; }
    public String getIsoControlLabel() { return isoControlLabel; }
    public void setIsoControlLabel(String isoControlLabel) { this.isoControlLabel = isoControlLabel; }
    public String getPciRequirementLabel() { return pciRequirementLabel; }
    public void setPciRequirementLabel(String pciRequirementLabel) { this.pciRequirementLabel = pciRequirementLabel; }
    public String getControlObjective() { return controlObjective; }
    public void setControlObjective(String controlObjective) { this.controlObjective = controlObjective; }
    public String getSharedEvidenceArtifacts() { return sharedEvidenceArtifacts; }
    public void setSharedEvidenceArtifacts(String sharedEvidenceArtifacts) { this.sharedEvidenceArtifacts = sharedEvidenceArtifacts; }
    public ComplianceStatus getCoverageStatus() { return coverageStatus; }
    public void setCoverageStatus(ComplianceStatus coverageStatus) { this.coverageStatus = coverageStatus; }
    public String getMappingVersion() { return mappingVersion; }
    public void setMappingVersion(String mappingVersion) { this.mappingVersion = mappingVersion; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
