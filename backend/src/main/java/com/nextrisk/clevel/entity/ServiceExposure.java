package com.nextrisk.clevel.entity;

import com.nextrisk.clevel.CLevelEnums.AppetiteStatus;
import com.nextrisk.clevel.CLevelEnums.CriticalityTier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "c_level_service_exposures")
public class ServiceExposure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_code", nullable = false, unique = true, length = 30)
    private String serviceCode;

    @Column(name = "service_name", nullable = false, length = 160)
    private String serviceName;

    @Column(name = "business_unit", nullable = false, length = 120)
    private String businessUnit = "Enterprise";

    @Column(name = "executive_owner", nullable = false, length = 120)
    private String executiveOwner;

    @Enumerated(EnumType.STRING)
    @Column(name = "criticality_tier", nullable = false, length = 30)
    private CriticalityTier criticalityTier;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "inherent_likelihood", nullable = false)
    private int inherentLikelihood = 3;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "inherent_impact", nullable = false)
    private int inherentImpact = 4;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "residual_likelihood", nullable = false)
    private int residualLikelihood = 2;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "residual_impact", nullable = false)
    private int residualImpact = 3;

    @Column(name = "inherent_ale_usd", nullable = false, precision = 15, scale = 2)
    private BigDecimal inherentAleUsd = BigDecimal.ZERO;

    @Column(name = "residual_ale_usd", nullable = false, precision = 15, scale = 2)
    private BigDecimal residualAleUsd = BigDecimal.ZERO;

    @Column(name = "appetite_limit_usd", nullable = false, precision = 15, scale = 2)
    private BigDecimal appetiteLimitUsd = new BigDecimal("250000");

    @Column(name = "pentest_signal", length = 200)
    private String pentestSignal;

    @Column(name = "soc_signal", length = 200)
    private String socSignal;

    @Column(name = "mapped_controls", length = 400)
    private String mappedControls;

    @Column(name = "linked_cap_code", length = 40)
    private String linkedCapCode;

    @Column(name = "executive_assessment", length = 2000)
    private String executiveAssessment;

    @Column(name = "mitigation_authorized", nullable = false)
    private boolean mitigationAuthorized;

    @Column(name = "authorized_by", length = 120)
    private String authorizedBy;

    @Column(name = "authorized_at")
    private Instant authorizedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public AppetiteStatus appetiteStatus() {
        if (appetiteLimitUsd == null || appetiteLimitUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return AppetiteStatus.WITHIN_APPETITE;
        }
        if (residualAleUsd.compareTo(appetiteLimitUsd) > 0) {
            return AppetiteStatus.EXCEEDS_APPETITE;
        }
        BigDecimal nearThreshold = appetiteLimitUsd.multiply(new BigDecimal("0.85"));
        if (residualAleUsd.compareTo(nearThreshold) >= 0) {
            return AppetiteStatus.NEAR_LIMIT;
        }
        return AppetiteStatus.WITHIN_APPETITE;
    }

    public int controlRiskReductionPct() {
        if (inherentAleUsd == null || inherentAleUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        BigDecimal diff = inherentAleUsd.subtract(residualAleUsd);
        return diff.multiply(BigDecimal.valueOf(100))
                .divide(inherentAleUsd, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    public Long getId() { return id; }
    public String getServiceCode() { return serviceCode; }
    public void setServiceCode(String serviceCode) { this.serviceCode = serviceCode; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public String getBusinessUnit() { return businessUnit; }
    public void setBusinessUnit(String businessUnit) { this.businessUnit = businessUnit; }
    public String getExecutiveOwner() { return executiveOwner; }
    public void setExecutiveOwner(String executiveOwner) { this.executiveOwner = executiveOwner; }
    public CriticalityTier getCriticalityTier() { return criticalityTier; }
    public void setCriticalityTier(CriticalityTier criticalityTier) { this.criticalityTier = criticalityTier; }
    public int getInherentLikelihood() { return inherentLikelihood; }
    public void setInherentLikelihood(int inherentLikelihood) { this.inherentLikelihood = inherentLikelihood; }
    public int getInherentImpact() { return inherentImpact; }
    public void setInherentImpact(int inherentImpact) { this.inherentImpact = inherentImpact; }
    public int getResidualLikelihood() { return residualLikelihood; }
    public void setResidualLikelihood(int residualLikelihood) { this.residualLikelihood = residualLikelihood; }
    public int getResidualImpact() { return residualImpact; }
    public void setResidualImpact(int residualImpact) { this.residualImpact = residualImpact; }
    public BigDecimal getInherentAleUsd() { return inherentAleUsd; }
    public void setInherentAleUsd(BigDecimal inherentAleUsd) { this.inherentAleUsd = inherentAleUsd; }
    public BigDecimal getResidualAleUsd() { return residualAleUsd; }
    public void setResidualAleUsd(BigDecimal residualAleUsd) { this.residualAleUsd = residualAleUsd; }
    public BigDecimal getAppetiteLimitUsd() { return appetiteLimitUsd; }
    public void setAppetiteLimitUsd(BigDecimal appetiteLimitUsd) { this.appetiteLimitUsd = appetiteLimitUsd; }
    public String getPentestSignal() { return pentestSignal; }
    public void setPentestSignal(String pentestSignal) { this.pentestSignal = pentestSignal; }
    public String getSocSignal() { return socSignal; }
    public void setSocSignal(String socSignal) { this.socSignal = socSignal; }
    public String getMappedControls() { return mappedControls; }
    public void setMappedControls(String mappedControls) { this.mappedControls = mappedControls; }
    public String getLinkedCapCode() { return linkedCapCode; }
    public void setLinkedCapCode(String linkedCapCode) { this.linkedCapCode = linkedCapCode; }
    public String getExecutiveAssessment() { return executiveAssessment; }
    public void setExecutiveAssessment(String executiveAssessment) { this.executiveAssessment = executiveAssessment; }
    public boolean isMitigationAuthorized() { return mitigationAuthorized; }
    public void setMitigationAuthorized(boolean mitigationAuthorized) { this.mitigationAuthorized = mitigationAuthorized; }
    public String getAuthorizedBy() { return authorizedBy; }
    public void setAuthorizedBy(String authorizedBy) { this.authorizedBy = authorizedBy; }
    public Instant getAuthorizedAt() { return authorizedAt; }
    public void setAuthorizedAt(Instant authorizedAt) { this.authorizedAt = authorizedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
