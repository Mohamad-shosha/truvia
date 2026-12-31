package com.nextrisk.exceptionwaiver.entity;

import com.nextrisk.exceptionwaiver.RiskExceptionEnums.CompensatingStatus;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionFramework;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionSeverity;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionStatus;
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
@Table(name = "risk_exceptions")
public class RiskException {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_code", nullable = false, unique = true, length = 32)
    private String exceptionCode;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "deviation_summary", length = 500)
    private String deviationSummary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ExceptionFramework framework;

    @Column(name = "linked_control", length = 64)
    private String linkedControl;

    @Column(name = "linked_policy", length = 32)
    private String linkedPolicy;

    @Column(name = "affected_asset", length = 160)
    private String affectedAsset;

    @Column(name = "linked_risk_id", length = 32)
    private String linkedRiskId;

    @Column(name = "linked_evidence_code", length = 32)
    private String linkedEvidenceCode;

    @Column(name = "fallback_cap_code", length = 32)
    private String fallbackCapCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExceptionSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "residual_risk", nullable = false, length = 20)
    private ExceptionSeverity residualRisk;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ExceptionStatus status;

    @Column(name = "lifecycle_step", nullable = false)
    private int lifecycleStep = 1;

    @Column(name = "approval_step", nullable = false)
    private int approvalStep = 1;

    @Column(nullable = false, length = 160)
    private String owner;

    @Column(name = "executive_approver", nullable = false, length = 160)
    private String executiveApprover = "CISO";

    @Column(name = "renewals_used", nullable = false)
    private int renewalsUsed;

    @Column(name = "max_renewals", nullable = false)
    private int maxRenewals = 2;

    @Column(name = "requested_duration_days", nullable = false)
    private int requestedDurationDays = 60;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "days_remaining", nullable = false)
    private int daysRemaining;

    @Column(name = "business_justification", columnDefinition = "TEXT")
    private String businessJustification;

    @Column(name = "technical_root_cause", columnDefinition = "TEXT")
    private String technicalRootCause;

    @Column(name = "compensating_control", columnDefinition = "TEXT")
    private String compensatingControl;

    @Enumerated(EnumType.STRING)
    @Column(name = "compensating_status", nullable = false, length = 24)
    private CompensatingStatus compensatingStatus = CompensatingStatus.PARTIAL;

    @Column(name = "reminders_sent", nullable = false)
    private int remindersSent;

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
    public String getExceptionCode() { return exceptionCode; }
    public void setExceptionCode(String exceptionCode) { this.exceptionCode = exceptionCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDeviationSummary() { return deviationSummary; }
    public void setDeviationSummary(String deviationSummary) { this.deviationSummary = deviationSummary; }
    public ExceptionFramework getFramework() { return framework; }
    public void setFramework(ExceptionFramework framework) { this.framework = framework; }
    public String getLinkedControl() { return linkedControl; }
    public void setLinkedControl(String linkedControl) { this.linkedControl = linkedControl; }
    public String getLinkedPolicy() { return linkedPolicy; }
    public void setLinkedPolicy(String linkedPolicy) { this.linkedPolicy = linkedPolicy; }
    public String getAffectedAsset() { return affectedAsset; }
    public void setAffectedAsset(String affectedAsset) { this.affectedAsset = affectedAsset; }
    public String getLinkedRiskId() { return linkedRiskId; }
    public void setLinkedRiskId(String linkedRiskId) { this.linkedRiskId = linkedRiskId; }
    public String getLinkedEvidenceCode() { return linkedEvidenceCode; }
    public void setLinkedEvidenceCode(String linkedEvidenceCode) { this.linkedEvidenceCode = linkedEvidenceCode; }
    public String getFallbackCapCode() { return fallbackCapCode; }
    public void setFallbackCapCode(String fallbackCapCode) { this.fallbackCapCode = fallbackCapCode; }
    public ExceptionSeverity getSeverity() { return severity; }
    public void setSeverity(ExceptionSeverity severity) { this.severity = severity; }
    public ExceptionSeverity getResidualRisk() { return residualRisk; }
    public void setResidualRisk(ExceptionSeverity residualRisk) { this.residualRisk = residualRisk; }
    public ExceptionStatus getStatus() { return status; }
    public void setStatus(ExceptionStatus status) { this.status = status; }
    public int getLifecycleStep() { return lifecycleStep; }
    public void setLifecycleStep(int lifecycleStep) { this.lifecycleStep = lifecycleStep; }
    public int getApprovalStep() { return approvalStep; }
    public void setApprovalStep(int approvalStep) { this.approvalStep = approvalStep; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getExecutiveApprover() { return executiveApprover; }
    public void setExecutiveApprover(String executiveApprover) { this.executiveApprover = executiveApprover; }
    public int getRenewalsUsed() { return renewalsUsed; }
    public void setRenewalsUsed(int renewalsUsed) { this.renewalsUsed = renewalsUsed; }
    public int getMaxRenewals() { return maxRenewals; }
    public void setMaxRenewals(int maxRenewals) { this.maxRenewals = maxRenewals; }
    public int getRequestedDurationDays() { return requestedDurationDays; }
    public void setRequestedDurationDays(int requestedDurationDays) { this.requestedDurationDays = requestedDurationDays; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public int getDaysRemaining() { return daysRemaining; }
    public void setDaysRemaining(int daysRemaining) { this.daysRemaining = daysRemaining; }
    public String getBusinessJustification() { return businessJustification; }
    public void setBusinessJustification(String businessJustification) { this.businessJustification = businessJustification; }
    public String getTechnicalRootCause() { return technicalRootCause; }
    public void setTechnicalRootCause(String technicalRootCause) { this.technicalRootCause = technicalRootCause; }
    public String getCompensatingControl() { return compensatingControl; }
    public void setCompensatingControl(String compensatingControl) { this.compensatingControl = compensatingControl; }
    public CompensatingStatus getCompensatingStatus() { return compensatingStatus; }
    public void setCompensatingStatus(CompensatingStatus compensatingStatus) { this.compensatingStatus = compensatingStatus; }
    public int getRemindersSent() { return remindersSent; }
    public void setRemindersSent(int remindersSent) { this.remindersSent = remindersSent; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
