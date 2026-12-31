package com.nextrisk.policy.entity;

import com.nextrisk.policy.PolicyEnums.LifecycleStage;
import com.nextrisk.policy.PolicyEnums.PolicyCategory;
import com.nextrisk.policy.PolicyEnums.ReviewCadence;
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
@Table(name = "governance_policies")
public class GovernancePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 32)
    private String policyCode;

    @Column(nullable = false, length = 16)
    private String version;

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private PolicyCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_stage", nullable = false, length = 32)
    private LifecycleStage lifecycleStage;

    @Column(nullable = false, length = 160)
    private String owner;

    @Column(nullable = false, length = 160)
    private String approver;

    @Column(name = "next_approver", length = 160)
    private String nextApprover;

    @Column(name = "workflow_step", nullable = false)
    private int workflowStep = 1;

    @Column(name = "reviewer_note", columnDefinition = "TEXT")
    private String reviewerNote;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_cadence", nullable = false, length = 32)
    private ReviewCadence reviewCadence = ReviewCadence.ANNUAL;

    @Column(name = "effective_date")
    private LocalDate effectiveDate;

    @Column(name = "next_review_date")
    private LocalDate nextReviewDate;

    @Column(name = "last_audit_signoff_date")
    private LocalDate lastAuditSignoffDate;

    @Column(name = "attestation_rate", nullable = false)
    private int attestationRate;

    @Column(name = "has_ai_gap", nullable = false)
    private boolean hasAiGap;

    @Column(name = "executive_summary", columnDefinition = "TEXT")
    private String executiveSummary;

    @Column(name = "key_clauses", columnDefinition = "TEXT")
    private String keyClauses;

    @Column(name = "iso_controls", columnDefinition = "TEXT")
    private String isoControls;

    @Column(name = "pci_requirements", columnDefinition = "TEXT")
    private String pciRequirements;

    @Column(name = "linked_risks", columnDefinition = "TEXT")
    private String linkedRisks;

    @Column(name = "linked_exceptions", columnDefinition = "TEXT")
    private String linkedExceptions;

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
    public String getPolicyCode() { return policyCode; }
    public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public PolicyCategory getCategory() { return category; }
    public void setCategory(PolicyCategory category) { this.category = category; }
    public LifecycleStage getLifecycleStage() { return lifecycleStage; }
    public void setLifecycleStage(LifecycleStage lifecycleStage) { this.lifecycleStage = lifecycleStage; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getApprover() { return approver; }
    public void setApprover(String approver) { this.approver = approver; }
    public String getNextApprover() { return nextApprover; }
    public void setNextApprover(String nextApprover) { this.nextApprover = nextApprover; }
    public int getWorkflowStep() { return workflowStep; }
    public void setWorkflowStep(int workflowStep) { this.workflowStep = workflowStep; }
    public String getReviewerNote() { return reviewerNote; }
    public void setReviewerNote(String reviewerNote) { this.reviewerNote = reviewerNote; }
    public ReviewCadence getReviewCadence() { return reviewCadence; }
    public void setReviewCadence(ReviewCadence reviewCadence) { this.reviewCadence = reviewCadence; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public LocalDate getNextReviewDate() { return nextReviewDate; }
    public void setNextReviewDate(LocalDate nextReviewDate) { this.nextReviewDate = nextReviewDate; }
    public LocalDate getLastAuditSignoffDate() { return lastAuditSignoffDate; }
    public void setLastAuditSignoffDate(LocalDate lastAuditSignoffDate) { this.lastAuditSignoffDate = lastAuditSignoffDate; }
    public int getAttestationRate() { return attestationRate; }
    public void setAttestationRate(int attestationRate) { this.attestationRate = attestationRate; }
    public boolean isHasAiGap() { return hasAiGap; }
    public void setHasAiGap(boolean hasAiGap) { this.hasAiGap = hasAiGap; }
    public String getExecutiveSummary() { return executiveSummary; }
    public void setExecutiveSummary(String executiveSummary) { this.executiveSummary = executiveSummary; }
    public String getKeyClauses() { return keyClauses; }
    public void setKeyClauses(String keyClauses) { this.keyClauses = keyClauses; }
    public String getIsoControls() { return isoControls; }
    public void setIsoControls(String isoControls) { this.isoControls = isoControls; }
    public String getPciRequirements() { return pciRequirements; }
    public void setPciRequirements(String pciRequirements) { this.pciRequirements = pciRequirements; }
    public String getLinkedRisks() { return linkedRisks; }
    public void setLinkedRisks(String linkedRisks) { this.linkedRisks = linkedRisks; }
    public String getLinkedExceptions() { return linkedExceptions; }
    public void setLinkedExceptions(String linkedExceptions) { this.linkedExceptions = linkedExceptions; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
