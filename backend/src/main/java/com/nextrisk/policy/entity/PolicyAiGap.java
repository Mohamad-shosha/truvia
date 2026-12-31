package com.nextrisk.policy.entity;

import com.nextrisk.policy.PolicyEnums.AiGapSeverity;
import com.nextrisk.policy.PolicyEnums.AiGapStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "policy_ai_gaps")
public class PolicyAiGap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "gap_code", nullable = false, unique = true, length = 32)
    private String gapCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private GovernancePolicy policy;

    @Column(nullable = false, length = 64)
    private String framework;

    @Column(name = "control_ref", nullable = false, length = 64)
    private String controlRef;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiGapSeverity severity = AiGapSeverity.HIGH;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AiGapStatus status = AiGapStatus.OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getGapCode() { return gapCode; }
    public void setGapCode(String gapCode) { this.gapCode = gapCode; }
    public GovernancePolicy getPolicy() { return policy; }
    public void setPolicy(GovernancePolicy policy) { this.policy = policy; }
    public String getFramework() { return framework; }
    public void setFramework(String framework) { this.framework = framework; }
    public String getControlRef() { return controlRef; }
    public void setControlRef(String controlRef) { this.controlRef = controlRef; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public AiGapSeverity getSeverity() { return severity; }
    public void setSeverity(AiGapSeverity severity) { this.severity = severity; }
    public AiGapStatus getStatus() { return status; }
    public void setStatus(AiGapStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
