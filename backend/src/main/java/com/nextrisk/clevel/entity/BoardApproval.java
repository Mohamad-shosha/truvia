package com.nextrisk.clevel.entity;

import com.nextrisk.clevel.CLevelEnums.ApprovalStatus;
import com.nextrisk.clevel.CLevelEnums.GovernanceType;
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
@Table(name = "c_level_board_approvals")
public class BoardApproval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_code", nullable = false, unique = true, length = 30)
    private String decisionCode;

    @Column(nullable = false, length = 220)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "governance_type", nullable = false, length = 35)
    private GovernanceType governanceType;

    @Column(name = "financial_impact", nullable = false, length = 300)
    private String financialImpact;

    @Column(nullable = false, length = 120)
    private String sponsor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private ApprovalStatus status = ApprovalStatus.PENDING_SIGN_OFF;

    @Column(name = "signed_by", length = 120)
    private String signedBy;

    @Column(name = "signed_at")
    private Instant signedAt;

    @Column(name = "review_notes", length = 1000)
    private String reviewNotes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getDecisionCode() { return decisionCode; }
    public void setDecisionCode(String decisionCode) { this.decisionCode = decisionCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public GovernanceType getGovernanceType() { return governanceType; }
    public void setGovernanceType(GovernanceType governanceType) { this.governanceType = governanceType; }
    public String getFinancialImpact() { return financialImpact; }
    public void setFinancialImpact(String financialImpact) { this.financialImpact = financialImpact; }
    public String getSponsor() { return sponsor; }
    public void setSponsor(String sponsor) { this.sponsor = sponsor; }
    public ApprovalStatus getStatus() { return status; }
    public void setStatus(ApprovalStatus status) { this.status = status; }
    public String getSignedBy() { return signedBy; }
    public void setSignedBy(String signedBy) { this.signedBy = signedBy; }
    public Instant getSignedAt() { return signedAt; }
    public void setSignedAt(Instant signedAt) { this.signedAt = signedAt; }
    public String getReviewNotes() { return reviewNotes; }
    public void setReviewNotes(String reviewNotes) { this.reviewNotes = reviewNotes; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
