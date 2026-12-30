package com.nextrisk.clevel.entity;

import com.nextrisk.clevel.CLevelEnums.RiskSeverity;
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
@Table(name = "c_level_convergence_items")
public class ConvergenceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pentest_finding", nullable = false, length = 220)
    private String pentestFinding;

    @Column(name = "soc_telemetry", nullable = false, length = 220)
    private String socTelemetry;

    @Column(name = "cve_exploit_intel", nullable = false, length = 160)
    private String cveExploitIntel;

    @Column(name = "business_risk_score", nullable = false)
    private int businessRiskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_severity", nullable = false, length = 20)
    private RiskSeverity riskSeverity;

    @Column(name = "mapped_controls", nullable = false, length = 300)
    private String mappedControls;

    @Column(name = "remediation_cap", nullable = false, length = 120)
    private String remediationCap;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getPentestFinding() { return pentestFinding; }
    public void setPentestFinding(String pentestFinding) { this.pentestFinding = pentestFinding; }
    public String getSocTelemetry() { return socTelemetry; }
    public void setSocTelemetry(String socTelemetry) { this.socTelemetry = socTelemetry; }
    public String getCveExploitIntel() { return cveExploitIntel; }
    public void setCveExploitIntel(String cveExploitIntel) { this.cveExploitIntel = cveExploitIntel; }
    public int getBusinessRiskScore() { return businessRiskScore; }
    public void setBusinessRiskScore(int businessRiskScore) { this.businessRiskScore = businessRiskScore; }
    public RiskSeverity getRiskSeverity() { return riskSeverity; }
    public void setRiskSeverity(RiskSeverity riskSeverity) { this.riskSeverity = riskSeverity; }
    public String getMappedControls() { return mappedControls; }
    public void setMappedControls(String mappedControls) { this.mappedControls = mappedControls; }
    public String getRemediationCap() { return remediationCap; }
    public void setRemediationCap(String remediationCap) { this.remediationCap = remediationCap; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
