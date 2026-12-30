package com.nextrisk.crossframework.entity;

import com.nextrisk.crossframework.CrossFrameworkEnums.EquivalenceType;
import com.nextrisk.crossframework.CrossFrameworkEnums.FrameworkKey;
import com.nextrisk.crossframework.CrossFrameworkEnums.HarmonizationStatus;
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
@Table(name = "ucm_controls")
public class UcmControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ucm_code", unique = true, length = 30)
    private String ucmCode;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(nullable = false, length = 100)
    private String domain;

    @Column(name = "iso27001_clause", length = 80)
    private String iso27001Clause;

    @Column(name = "pci_dss_req", length = 80)
    private String pciDssReq;

    @Column(name = "nist_csf_subcat", length = 80)
    private String nistCsfSubcat;

    @Column(name = "soc2_criteria", length = 80)
    private String soc2Criteria;

    @Column(name = "cis_v8_control", length = 80)
    private String cisV8Control;

    @Enumerated(EnumType.STRING)
    @Column(name = "equivalence_type", nullable = false, length = 25)
    private EquivalenceType equivalenceType = EquivalenceType.EXACT_1_TO_1;

    @Enumerated(EnumType.STRING)
    @Column(name = "harmonization_status", nullable = false, length = 25)
    private HarmonizationStatus harmonizationStatus = HarmonizationStatus.HARMONIZED;

    @Column(name = "delta_gap_note", length = 1000)
    private String deltaGapNote;

    @Column(name = "primary_evidence_code", length = 40)
    private String primaryEvidenceCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public String clauseFor(FrameworkKey fw) {
        return switch (fw) {
            case ISO_27001 -> iso27001Clause;
            case PCI_DSS -> pciDssReq;
            case NIST_CSF -> nistCsfSubcat;
            case SOC_2 -> soc2Criteria;
            case CIS_V8 -> cisV8Control;
        };
    }

    public int mappedFrameworkCount() {
        int count = 0;
        if (iso27001Clause != null && !iso27001Clause.isBlank()) count++;
        if (pciDssReq != null && !pciDssReq.isBlank()) count++;
        if (nistCsfSubcat != null && !nistCsfSubcat.isBlank()) count++;
        if (soc2Criteria != null && !soc2Criteria.isBlank()) count++;
        if (cisV8Control != null && !cisV8Control.isBlank()) count++;
        return count;
    }

    public Long getId() { return id; }
    public String getUcmCode() { return ucmCode; }
    public void setUcmCode(String ucmCode) { this.ucmCode = ucmCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain; }
    public String getIso27001Clause() { return iso27001Clause; }
    public void setIso27001Clause(String iso27001Clause) { this.iso27001Clause = iso27001Clause; }
    public String getPciDssReq() { return pciDssReq; }
    public void setPciDssReq(String pciDssReq) { this.pciDssReq = pciDssReq; }
    public String getNistCsfSubcat() { return nistCsfSubcat; }
    public void setNistCsfSubcat(String nistCsfSubcat) { this.nistCsfSubcat = nistCsfSubcat; }
    public String getSoc2Criteria() { return soc2Criteria; }
    public void setSoc2Criteria(String soc2Criteria) { this.soc2Criteria = soc2Criteria; }
    public String getCisV8Control() { return cisV8Control; }
    public void setCisV8Control(String cisV8Control) { this.cisV8Control = cisV8Control; }
    public EquivalenceType getEquivalenceType() { return equivalenceType; }
    public void setEquivalenceType(EquivalenceType equivalenceType) { this.equivalenceType = equivalenceType; }
    public HarmonizationStatus getHarmonizationStatus() { return harmonizationStatus; }
    public void setHarmonizationStatus(HarmonizationStatus harmonizationStatus) { this.harmonizationStatus = harmonizationStatus; }
    public String getDeltaGapNote() { return deltaGapNote; }
    public void setDeltaGapNote(String deltaGapNote) { this.deltaGapNote = deltaGapNote; }
    public String getPrimaryEvidenceCode() { return primaryEvidenceCode; }
    public void setPrimaryEvidenceCode(String primaryEvidenceCode) { this.primaryEvidenceCode = primaryEvidenceCode; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
