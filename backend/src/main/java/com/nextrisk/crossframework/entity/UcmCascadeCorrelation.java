package com.nextrisk.crossframework.entity;

import com.nextrisk.crossframework.CrossFrameworkEnums.CascadeSourceType;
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
@Table(name = "ucm_cascade_correlations")
public class UcmCascadeCorrelation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_code", nullable = false, length = 40)
    private String findingCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private CascadeSourceType sourceType;

    @Column(name = "source_telemetry", nullable = false, length = 220)
    private String sourceTelemetry;

    @Column(name = "ucm_code", nullable = false, length = 30)
    private String ucmCode;

    @Column(name = "cascaded_violations", nullable = false, length = 400)
    private String cascadedViolations;

    @Column(name = "risk_code", length = 40)
    private String riskCode;

    @Column(name = "cap_code", length = 40)
    private String capCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Long getId() { return id; }
    public String getFindingCode() { return findingCode; }
    public void setFindingCode(String findingCode) { this.findingCode = findingCode; }
    public CascadeSourceType getSourceType() { return sourceType; }
    public void setSourceType(CascadeSourceType sourceType) { this.sourceType = sourceType; }
    public String getSourceTelemetry() { return sourceTelemetry; }
    public void setSourceTelemetry(String sourceTelemetry) { this.sourceTelemetry = sourceTelemetry; }
    public String getUcmCode() { return ucmCode; }
    public void setUcmCode(String ucmCode) { this.ucmCode = ucmCode; }
    public String getCascadedViolations() { return cascadedViolations; }
    public void setCascadedViolations(String cascadedViolations) { this.cascadedViolations = cascadedViolations; }
    public String getRiskCode() { return riskCode; }
    public void setRiskCode(String riskCode) { this.riskCode = riskCode; }
    public String getCapCode() { return capCode; }
    public void setCapCode(String capCode) { this.capCode = capCode; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
