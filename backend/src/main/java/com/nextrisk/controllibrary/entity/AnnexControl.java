package com.nextrisk.controllibrary.entity;

import com.nextrisk.controllibrary.ControlLibraryEnums.AnnexTheme;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlEffectiveness;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlType;
import com.nextrisk.controllibrary.ControlLibraryEnums.CybersecurityConcept;
import com.nextrisk.controllibrary.ControlLibraryEnums.ImplementationStatus;
import com.nextrisk.controllibrary.ControlLibraryEnums.JustificationReason;
import com.nextrisk.controllibrary.ControlLibraryEnums.SecurityDomain;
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
@Table(name = "annex_controls")
public class AnnexControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "control_code", nullable = false, unique = true, length = 30)
    private String controlCode;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AnnexTheme theme;

    @Column(name = "description_guidance", length = 2000)
    private String descriptionGuidance;

    @Column(nullable = false)
    private boolean applicable = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "justification_reason", nullable = false, length = 30)
    private JustificationReason justificationReason = JustificationReason.REGULATORY;

    @Column(name = "justification_notes", length = 1000)
    private String justificationNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "implementation_status", nullable = false, length = 25)
    private ImplementationStatus implementationStatus = ImplementationStatus.IMPLEMENTED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private ControlEffectiveness effectiveness = ControlEffectiveness.EFFECTIVE;

    @Column(length = 120)
    private String owner;

    @Column(name = "linked_risks", length = 300)
    private String linkedRisks;

    @Column(name = "linked_assets", length = 300)
    private String linkedAssets;

    @Column(name = "pci_dss_mapping", length = 100)
    private String pciDssMapping;

    @Column(name = "nist_csf_mapping", length = 100)
    private String nistCsfMapping;

    @Enumerated(EnumType.STRING)
    @Column(name = "control_type", nullable = false, length = 25)
    private ControlType controlType = ControlType.PREVENTIVE;

    @Column(name = "infosec_properties", nullable = false, length = 30)
    private String infosecProperties = "C, I, A";

    @Enumerated(EnumType.STRING)
    @Column(name = "cybersecurity_concept", nullable = false, length = 25)
    private CybersecurityConcept cybersecurityConcept = CybersecurityConcept.PROTECT;

    @Column(name = "operational_capability", nullable = false, length = 100)
    private String operationalCapability = "Governance";

    @Enumerated(EnumType.STRING)
    @Column(name = "security_domain", nullable = false, length = 35)
    private SecurityDomain securityDomain = SecurityDomain.GOVERNANCE_ECOSYSTEM;

    @Column(name = "linked_cap_code", length = 40)
    private String linkedCapCode;

    @Column(name = "last_reviewed_date")
    private LocalDate lastReviewedDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getControlCode() { return controlCode; }
    public void setControlCode(String controlCode) { this.controlCode = controlCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public AnnexTheme getTheme() { return theme; }
    public void setTheme(AnnexTheme theme) { this.theme = theme; }
    public String getDescriptionGuidance() { return descriptionGuidance; }
    public void setDescriptionGuidance(String descriptionGuidance) { this.descriptionGuidance = descriptionGuidance; }
    public boolean isApplicable() { return applicable; }
    public void setApplicable(boolean applicable) { this.applicable = applicable; }
    public JustificationReason getJustificationReason() { return justificationReason; }
    public void setJustificationReason(JustificationReason justificationReason) { this.justificationReason = justificationReason; }
    public String getJustificationNotes() { return justificationNotes; }
    public void setJustificationNotes(String justificationNotes) { this.justificationNotes = justificationNotes; }
    public ImplementationStatus getImplementationStatus() { return implementationStatus; }
    public void setImplementationStatus(ImplementationStatus implementationStatus) { this.implementationStatus = implementationStatus; }
    public ControlEffectiveness getEffectiveness() { return effectiveness; }
    public void setEffectiveness(ControlEffectiveness effectiveness) { this.effectiveness = effectiveness; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getLinkedRisks() { return linkedRisks; }
    public void setLinkedRisks(String linkedRisks) { this.linkedRisks = linkedRisks; }
    public String getLinkedAssets() { return linkedAssets; }
    public void setLinkedAssets(String linkedAssets) { this.linkedAssets = linkedAssets; }
    public String getPciDssMapping() { return pciDssMapping; }
    public void setPciDssMapping(String pciDssMapping) { this.pciDssMapping = pciDssMapping; }
    public String getNistCsfMapping() { return nistCsfMapping; }
    public void setNistCsfMapping(String nistCsfMapping) { this.nistCsfMapping = nistCsfMapping; }
    public ControlType getControlType() { return controlType; }
    public void setControlType(ControlType controlType) { this.controlType = controlType; }
    public String getInfosecProperties() { return infosecProperties; }
    public void setInfosecProperties(String infosecProperties) { this.infosecProperties = infosecProperties; }
    public CybersecurityConcept getCybersecurityConcept() { return cybersecurityConcept; }
    public void setCybersecurityConcept(CybersecurityConcept cybersecurityConcept) { this.cybersecurityConcept = cybersecurityConcept; }
    public String getOperationalCapability() { return operationalCapability; }
    public void setOperationalCapability(String operationalCapability) { this.operationalCapability = operationalCapability; }
    public SecurityDomain getSecurityDomain() { return securityDomain; }
    public void setSecurityDomain(SecurityDomain securityDomain) { this.securityDomain = securityDomain; }
    public String getLinkedCapCode() { return linkedCapCode; }
    public void setLinkedCapCode(String linkedCapCode) { this.linkedCapCode = linkedCapCode; }
    public LocalDate getLastReviewedDate() { return lastReviewedDate; }
    public void setLastReviewedDate(LocalDate lastReviewedDate) { this.lastReviewedDate = lastReviewedDate; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
