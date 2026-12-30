package com.nextrisk.audit.entity;

import com.nextrisk.audit.InternalAuditEnums.AuditFramework;
import com.nextrisk.audit.InternalAuditEnums.AuditStage;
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
@Table(name = "internal_audits")
public class InternalAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_code", unique = true, length = 30)
    private String auditCode;

    @Column(nullable = false, length = 220)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AuditFramework framework = AuditFramework.ISO_27001_2022;

    @Column(nullable = false, length = 500)
    private String scope;

    @Column(name = "lead_auditor", nullable = false, length = 120)
    private String leadAuditor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AuditStage stage = AuditStage.PLANNED;

    @Column(name = "progress_pct", nullable = false)
    private int progressPct;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getAuditCode() { return auditCode; }
    public void setAuditCode(String auditCode) { this.auditCode = auditCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public AuditFramework getFramework() { return framework; }
    public void setFramework(AuditFramework framework) { this.framework = framework; }
    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }
    public String getLeadAuditor() { return leadAuditor; }
    public void setLeadAuditor(String leadAuditor) { this.leadAuditor = leadAuditor; }
    public AuditStage getStage() { return stage; }
    public void setStage(AuditStage stage) { this.stage = stage; }
    public int getProgressPct() { return progressPct; }
    public void setProgressPct(int progressPct) { this.progressPct = progressPct; }
    public LocalDate getTargetDate() { return targetDate; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
