package com.nextrisk.vendor.entity;

import com.nextrisk.vendor.VendorEnums.AssessmentStatus;
import com.nextrisk.vendor.VendorEnums.RiskTier;
import com.nextrisk.vendor.VendorEnums.TprmLifecycleStage;
import com.nextrisk.vendor.VendorEnums.VendorCategory;
import com.nextrisk.vendor.VendorEnums.VendorStatus;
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
@Table(name = "third_party_vendors")
public class ThirdPartyVendor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vendor_code", nullable = false, unique = true, length = 32)
    private String vendorCode;

    @Column(name = "legal_name", nullable = false, length = 255)
    private String legalName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private VendorCategory category;

    @Column(name = "business_service", length = 160)
    private String businessService;

    @Column(nullable = false, length = 160)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_tier", nullable = false, length = 24)
    private RiskTier riskTier;

    @Enumerated(EnumType.STRING)
    @Column(name = "vendor_status", nullable = false, length = 24)
    private VendorStatus vendorStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_stage", nullable = false, length = 32)
    private TprmLifecycleStage lifecycleStage;

    @Column(name = "security_score", nullable = false)
    private int securityScore = 80;

    @Column(name = "applicable_framework", nullable = false, length = 32)
    private String applicableFramework = "BOTH";

    @Column(name = "breach_sla_hours", nullable = false)
    private int breachSlaHours = 48;

    @Column(name = "uptime_sla", length = 24)
    private String uptimeSla = "99.9%";

    @Column(name = "contract_expiry_date")
    private LocalDate contractExpiryDate;

    @Column(name = "cert_days_left", nullable = false)
    private int certDaysLeft = 180;

    @Column(name = "renewal_flagged", nullable = false)
    private boolean renewalFlagged;

    @Column(name = "iso27001_valid", nullable = false)
    private boolean iso27001Valid;

    @Column(name = "soc2_valid", nullable = false)
    private boolean soc2Valid;

    @Column(name = "pci_aoc_required", nullable = false)
    private boolean pciAocRequired;

    @Column(name = "pci_aoc_valid", nullable = false)
    private boolean pciAocValid;

    @Column(name = "dpa_signed", nullable = false)
    private boolean dpaSigned;

    @Column(name = "assessment_type", length = 120)
    private String assessmentType;

    @Column(name = "assessment_completion_pct", nullable = false)
    private int assessmentCompletionPct;

    @Column(name = "open_findings", nullable = false)
    private int openFindings;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status", nullable = false, length = 24)
    private AssessmentStatus assessmentStatus = AssessmentStatus.IN_PROGRESS;

    @Column(name = "assessment_updated_date")
    private LocalDate assessmentUpdatedDate;

    @Column(name = "reminders_sent", nullable = false)
    private int remindersSent;

    @Column(name = "sub_processors", columnDefinition = "TEXT")
    private String subProcessors;

    @Column(name = "linked_assets", columnDefinition = "TEXT")
    private String linkedAssets;

    @Column(name = "linked_controls", columnDefinition = "TEXT")
    private String linkedControls;

    @Column(name = "linked_risk_code", length = 32)
    private String linkedRiskCode;

    @Column(name = "linked_exception_code", length = 32)
    private String linkedExceptionCode;

    @Column(name = "linked_cap_code", length = 32)
    private String linkedCapCode;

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
    public String getVendorCode() { return vendorCode; }
    public void setVendorCode(String vendorCode) { this.vendorCode = vendorCode; }
    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }
    public VendorCategory getCategory() { return category; }
    public void setCategory(VendorCategory category) { this.category = category; }
    public String getBusinessService() { return businessService; }
    public void setBusinessService(String businessService) { this.businessService = businessService; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public RiskTier getRiskTier() { return riskTier; }
    public void setRiskTier(RiskTier riskTier) { this.riskTier = riskTier; }
    public VendorStatus getVendorStatus() { return vendorStatus; }
    public void setVendorStatus(VendorStatus vendorStatus) { this.vendorStatus = vendorStatus; }
    public TprmLifecycleStage getLifecycleStage() { return lifecycleStage; }
    public void setLifecycleStage(TprmLifecycleStage lifecycleStage) { this.lifecycleStage = lifecycleStage; }
    public int getSecurityScore() { return securityScore; }
    public void setSecurityScore(int securityScore) { this.securityScore = securityScore; }
    public String getApplicableFramework() { return applicableFramework; }
    public void setApplicableFramework(String applicableFramework) { this.applicableFramework = applicableFramework; }
    public int getBreachSlaHours() { return breachSlaHours; }
    public void setBreachSlaHours(int breachSlaHours) { this.breachSlaHours = breachSlaHours; }
    public String getUptimeSla() { return uptimeSla; }
    public void setUptimeSla(String uptimeSla) { this.uptimeSla = uptimeSla; }
    public LocalDate getContractExpiryDate() { return contractExpiryDate; }
    public void setContractExpiryDate(LocalDate contractExpiryDate) { this.contractExpiryDate = contractExpiryDate; }
    public int getCertDaysLeft() { return certDaysLeft; }
    public void setCertDaysLeft(int certDaysLeft) { this.certDaysLeft = certDaysLeft; }
    public boolean isRenewalFlagged() { return renewalFlagged; }
    public void setRenewalFlagged(boolean renewalFlagged) { this.renewalFlagged = renewalFlagged; }
    public boolean isIso27001Valid() { return iso27001Valid; }
    public void setIso27001Valid(boolean iso27001Valid) { this.iso27001Valid = iso27001Valid; }
    public boolean isSoc2Valid() { return soc2Valid; }
    public void setSoc2Valid(boolean soc2Valid) { this.soc2Valid = soc2Valid; }
    public boolean isPciAocRequired() { return pciAocRequired; }
    public void setPciAocRequired(boolean pciAocRequired) { this.pciAocRequired = pciAocRequired; }
    public boolean isPciAocValid() { return pciAocValid; }
    public void setPciAocValid(boolean pciAocValid) { this.pciAocValid = pciAocValid; }
    public boolean isDpaSigned() { return dpaSigned; }
    public void setDpaSigned(boolean dpaSigned) { this.dpaSigned = dpaSigned; }
    public String getAssessmentType() { return assessmentType; }
    public void setAssessmentType(String assessmentType) { this.assessmentType = assessmentType; }
    public int getAssessmentCompletionPct() { return assessmentCompletionPct; }
    public void setAssessmentCompletionPct(int assessmentCompletionPct) { this.assessmentCompletionPct = assessmentCompletionPct; }
    public int getOpenFindings() { return openFindings; }
    public void setOpenFindings(int openFindings) { this.openFindings = openFindings; }
    public AssessmentStatus getAssessmentStatus() { return assessmentStatus; }
    public void setAssessmentStatus(AssessmentStatus assessmentStatus) { this.assessmentStatus = assessmentStatus; }
    public LocalDate getAssessmentUpdatedDate() { return assessmentUpdatedDate; }
    public void setAssessmentUpdatedDate(LocalDate assessmentUpdatedDate) { this.assessmentUpdatedDate = assessmentUpdatedDate; }
    public int getRemindersSent() { return remindersSent; }
    public void setRemindersSent(int remindersSent) { this.remindersSent = remindersSent; }
    public String getSubProcessors() { return subProcessors; }
    public void setSubProcessors(String subProcessors) { this.subProcessors = subProcessors; }
    public String getLinkedAssets() { return linkedAssets; }
    public void setLinkedAssets(String linkedAssets) { this.linkedAssets = linkedAssets; }
    public String getLinkedControls() { return linkedControls; }
    public void setLinkedControls(String linkedControls) { this.linkedControls = linkedControls; }
    public String getLinkedRiskCode() { return linkedRiskCode; }
    public void setLinkedRiskCode(String linkedRiskCode) { this.linkedRiskCode = linkedRiskCode; }
    public String getLinkedExceptionCode() { return linkedExceptionCode; }
    public void setLinkedExceptionCode(String linkedExceptionCode) { this.linkedExceptionCode = linkedExceptionCode; }
    public String getLinkedCapCode() { return linkedCapCode; }
    public void setLinkedCapCode(String linkedCapCode) { this.linkedCapCode = linkedCapCode; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
