package com.nextrisk.clevel.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "c_level_regulatory_postures")
public class RegulatoryPosture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "framework_name", nullable = false, length = 160)
    private String frameworkName;

    @Column(name = "current_readiness_pct", nullable = false)
    private int currentReadinessPct;

    @Column(name = "board_target_pct", nullable = false)
    private int boardTargetPct = 95;

    @Column(name = "next_audit_window", nullable = false, length = 120)
    private String nextAuditWindow;

    @Column(name = "regulatory_exposure", nullable = false, length = 200)
    private String regulatoryExposure;

    @Column(name = "shared_controls_pct", nullable = false)
    private int sharedControlsPct;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getFrameworkName() { return frameworkName; }
    public void setFrameworkName(String frameworkName) { this.frameworkName = frameworkName; }
    public int getCurrentReadinessPct() { return currentReadinessPct; }
    public void setCurrentReadinessPct(int currentReadinessPct) { this.currentReadinessPct = currentReadinessPct; }
    public int getBoardTargetPct() { return boardTargetPct; }
    public void setBoardTargetPct(int boardTargetPct) { this.boardTargetPct = boardTargetPct; }
    public String getNextAuditWindow() { return nextAuditWindow; }
    public void setNextAuditWindow(String nextAuditWindow) { this.nextAuditWindow = nextAuditWindow; }
    public String getRegulatoryExposure() { return regulatoryExposure; }
    public void setRegulatoryExposure(String regulatoryExposure) { this.regulatoryExposure = regulatoryExposure; }
    public int getSharedControlsPct() { return sharedControlsPct; }
    public void setSharedControlsPct(int sharedControlsPct) { this.sharedControlsPct = sharedControlsPct; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
