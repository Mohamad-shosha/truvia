package com.nextrisk.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "risk_matrix_config")
public class RiskMatrixConfig {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(name = "low_min", nullable = false)
    private int lowMin = 1;

    @Column(name = "low_max", nullable = false)
    private int lowMax = 4;

    @Column(name = "medium_min", nullable = false)
    private int mediumMin = 5;

    @Column(name = "medium_max", nullable = false)
    private int mediumMax = 9;

    @Column(name = "high_min", nullable = false)
    private int highMin = 10;

    @Column(name = "high_max", nullable = false)
    private int highMax = 14;

    @Column(name = "critical_min", nullable = false)
    private int criticalMin = 15;

    @Column(name = "critical_max", nullable = false)
    private int criticalMax = 25;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public static RiskMatrixConfig defaults() {
        return new RiskMatrixConfig();
    }

    public String levelForScore(int score) {
        if (score >= criticalMin) return "CRITICAL";
        if (score >= highMin) return "HIGH";
        if (score >= mediumMin) return "MEDIUM";
        return "LOW";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public int getLowMin() { return lowMin; }
    public void setLowMin(int lowMin) { this.lowMin = lowMin; }
    public int getLowMax() { return lowMax; }
    public void setLowMax(int lowMax) { this.lowMax = lowMax; }
    public int getMediumMin() { return mediumMin; }
    public void setMediumMin(int mediumMin) { this.mediumMin = mediumMin; }
    public int getMediumMax() { return mediumMax; }
    public void setMediumMax(int mediumMax) { this.mediumMax = mediumMax; }
    public int getHighMin() { return highMin; }
    public void setHighMin(int highMin) { this.highMin = highMin; }
    public int getHighMax() { return highMax; }
    public void setHighMax(int highMax) { this.highMax = highMax; }
    public int getCriticalMin() { return criticalMin; }
    public void setCriticalMin(int criticalMin) { this.criticalMin = criticalMin; }
    public int getCriticalMax() { return criticalMax; }
    public void setCriticalMax(int criticalMax) { this.criticalMax = criticalMax; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
