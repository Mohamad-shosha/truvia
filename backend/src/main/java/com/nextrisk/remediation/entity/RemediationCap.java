package com.nextrisk.remediation.entity;

import com.nextrisk.remediation.RemediationEnums.CapPriority;
import com.nextrisk.remediation.RemediationEnums.CapStage;
import com.nextrisk.remediation.RemediationEnums.TriggerSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "remediation_caps")
public class RemediationCap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cap_code", nullable = false, unique = true, length = 32)
    private String capCode;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "root_cause_notes", columnDefinition = "TEXT")
    private String rootCauseNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_source", nullable = false, length = 40)
    private TriggerSource triggerSource;

    @Column(name = "linked_trigger_id", length = 64)
    private String linkedTriggerId;

    @Column(name = "linked_risk_code", length = 32)
    private String linkedRiskCode;

    @Column(name = "affected_asset", length = 160)
    private String affectedAsset;

    @Column(name = "business_service", length = 160)
    private String businessService;

    @Column(nullable = false, length = 160)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CapPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CapStage stage;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "sla_breached", nullable = false)
    private boolean slaBreached;

    @Column(name = "sla_days_delta", nullable = false)
    private int slaDaysDelta;

    @Column(nullable = false)
    private boolean escalated;

    @Column(name = "escalated_at")
    private Instant escalatedAt;

    @Column(name = "progress_pct", nullable = false)
    private int progressPct;

    @Column(name = "iso_controls", columnDefinition = "TEXT")
    private String isoControls;

    @Column(name = "pci_requirements", columnDefinition = "TEXT")
    private String pciRequirements;

    @Column(name = "rescan_audit_summary", columnDefinition = "TEXT")
    private String rescanAuditSummary;

    @Column(name = "residual_risk_impact", length = 255)
    private String residualRiskImpact;

    @Column(name = "ai_priority_score", nullable = false)
    private int aiPriorityScore = 50;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getCapCode() { return capCode; }
    public void setCapCode(String capCode) { this.capCode = capCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getRootCauseNotes() { return rootCauseNotes; }
    public void setRootCauseNotes(String rootCauseNotes) { this.rootCauseNotes = rootCauseNotes; }
    public TriggerSource getTriggerSource() { return triggerSource; }
    public void setTriggerSource(TriggerSource triggerSource) { this.triggerSource = triggerSource; }
    public String getLinkedTriggerId() { return linkedTriggerId; }
    public void setLinkedTriggerId(String linkedTriggerId) { this.linkedTriggerId = linkedTriggerId; }
    public String getLinkedRiskCode() { return linkedRiskCode; }
    public void setLinkedRiskCode(String linkedRiskCode) { this.linkedRiskCode = linkedRiskCode; }
    public String getAffectedAsset() { return affectedAsset; }
    public void setAffectedAsset(String affectedAsset) { this.affectedAsset = affectedAsset; }
    public String getBusinessService() { return businessService; }
    public void setBusinessService(String businessService) { this.businessService = businessService; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public CapPriority getPriority() { return priority; }
    public void setPriority(CapPriority priority) { this.priority = priority; }
    public CapStage getStage() { return stage; }
    public void setStage(CapStage stage) { this.stage = stage; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public boolean isSlaBreached() { return slaBreached; }
    public void setSlaBreached(boolean slaBreached) { this.slaBreached = slaBreached; }
    public int getSlaDaysDelta() { return slaDaysDelta; }
    public void setSlaDaysDelta(int slaDaysDelta) { this.slaDaysDelta = slaDaysDelta; }
    public boolean isEscalated() { return escalated; }
    public void setEscalated(boolean escalated) { this.escalated = escalated; }
    public Instant getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(Instant escalatedAt) { this.escalatedAt = escalatedAt; }
    public int getProgressPct() { return progressPct; }
    public void setProgressPct(int progressPct) { this.progressPct = progressPct; }
    public String getIsoControls() { return isoControls; }
    public void setIsoControls(String isoControls) { this.isoControls = isoControls; }
    public String getPciRequirements() { return pciRequirements; }
    public void setPciRequirements(String pciRequirements) { this.pciRequirements = pciRequirements; }
    public String getRescanAuditSummary() { return rescanAuditSummary; }
    public void setRescanAuditSummary(String rescanAuditSummary) { this.rescanAuditSummary = rescanAuditSummary; }
    public String getResidualRiskImpact() { return residualRiskImpact; }
    public void setResidualRiskImpact(String residualRiskImpact) { this.residualRiskImpact = residualRiskImpact; }
    public int getAiPriorityScore() { return aiPriorityScore; }
    public void setAiPriorityScore(int aiPriorityScore) { this.aiPriorityScore = aiPriorityScore; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
