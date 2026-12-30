package com.nextrisk.crossframework.entity;

import com.nextrisk.crossframework.CrossFrameworkEnums.EvidenceVerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ucm_shared_evidence")
public class UcmSharedEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_code", nullable = false, unique = true, length = 30)
    private String evidenceCode;

    @Column(name = "artifact_title", nullable = false, length = 220)
    private String artifactTitle;

    @Column(name = "linked_ucms", nullable = false, length = 300)
    private String linkedUcms;

    @Column(name = "frameworks_satisfied", nullable = false, length = 300)
    private String frameworksSatisfied;

    @Column(name = "reuse_multiplier", nullable = false, precision = 4, scale = 1)
    private BigDecimal reuseMultiplier = new BigDecimal("5.0");

    @Column(nullable = false, length = 120)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 25)
    private EvidenceVerificationStatus verificationStatus = EvidenceVerificationStatus.PENDING_VERIFICATION;

    @Column(name = "verified_by", length = 120)
    private String verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getEvidenceCode() { return evidenceCode; }
    public void setEvidenceCode(String evidenceCode) { this.evidenceCode = evidenceCode; }
    public String getArtifactTitle() { return artifactTitle; }
    public void setArtifactTitle(String artifactTitle) { this.artifactTitle = artifactTitle; }
    public String getLinkedUcms() { return linkedUcms; }
    public void setLinkedUcms(String linkedUcms) { this.linkedUcms = linkedUcms; }
    public String getFrameworksSatisfied() { return frameworksSatisfied; }
    public void setFrameworksSatisfied(String frameworksSatisfied) { this.frameworksSatisfied = frameworksSatisfied; }
    public BigDecimal getReuseMultiplier() { return reuseMultiplier; }
    public void setReuseMultiplier(BigDecimal reuseMultiplier) { this.reuseMultiplier = reuseMultiplier; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public EvidenceVerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(EvidenceVerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
