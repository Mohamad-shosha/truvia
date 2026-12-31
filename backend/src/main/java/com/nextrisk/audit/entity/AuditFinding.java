package com.nextrisk.audit.entity;

import com.nextrisk.audit.InternalAuditEnums.FindingClassification;
import com.nextrisk.audit.InternalAuditEnums.FindingStatus;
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
@Table(name = "audit_findings")
public class AuditFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_code", unique = true, length = 30)
    private String findingCode;

    @Column(name = "audit_id", nullable = false)
    private Long auditId;

    @Column(nullable = false, length = 220)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private FindingClassification classification = FindingClassification.MINOR_NCR;

    @Column(name = "control_ref", nullable = false, length = 60)
    private String controlRef;

    @Column(name = "target_asset_or_policy", length = 160)
    private String targetAssetOrPolicy;

    @Column(name = "linked_risk_code", length = 40)
    private String linkedRiskCode;

    @Column(name = "linked_cap_code", length = 40)
    private String linkedCapCode;

    @Column(name = "linked_evidence_code", length = 40)
    private String linkedEvidenceCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FindingStatus status = FindingStatus.OPEN;

    @Column(name = "root_cause", length = 1500)
    private String rootCause;

    @Column(name = "auditor_notes", length = 1500)
    private String auditorNotes;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getFindingCode() { return findingCode; }
    public void setFindingCode(String findingCode) { this.findingCode = findingCode; }
    public Long getAuditId() { return auditId; }
    public void setAuditId(Long auditId) { this.auditId = auditId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public FindingClassification getClassification() { return classification; }
    public void setClassification(FindingClassification classification) { this.classification = classification; }
    public String getControlRef() { return controlRef; }
    public void setControlRef(String controlRef) { this.controlRef = controlRef; }
    public String getTargetAssetOrPolicy() { return targetAssetOrPolicy; }
    public void setTargetAssetOrPolicy(String targetAssetOrPolicy) { this.targetAssetOrPolicy = targetAssetOrPolicy; }
    public String getLinkedRiskCode() { return linkedRiskCode; }
    public void setLinkedRiskCode(String linkedRiskCode) { this.linkedRiskCode = linkedRiskCode; }
    public String getLinkedCapCode() { return linkedCapCode; }
    public void setLinkedCapCode(String linkedCapCode) { this.linkedCapCode = linkedCapCode; }
    public String getLinkedEvidenceCode() { return linkedEvidenceCode; }
    public void setLinkedEvidenceCode(String linkedEvidenceCode) { this.linkedEvidenceCode = linkedEvidenceCode; }
    public FindingStatus getStatus() { return status; }
    public void setStatus(FindingStatus status) { this.status = status; }
    public String getRootCause() { return rootCause; }
    public void setRootCause(String rootCause) { this.rootCause = rootCause; }
    public String getAuditorNotes() { return auditorNotes; }
    public void setAuditorNotes(String auditorNotes) { this.auditorNotes = auditorNotes; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
