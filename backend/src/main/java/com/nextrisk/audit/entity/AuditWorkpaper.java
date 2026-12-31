package com.nextrisk.audit.entity;

import com.nextrisk.audit.InternalAuditEnums.WorkpaperResult;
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
@Table(name = "audit_workpapers")
public class AuditWorkpaper {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_id", nullable = false)
    private Long auditId;

    @Column(name = "control_code", nullable = false, length = 40)
    private String controlCode;

    @Column(name = "control_title", nullable = false, length = 200)
    private String controlTitle;

    @Column(name = "evidence_code", length = 40)
    private String evidenceCode;

    @Column(name = "sampling_method", nullable = false, length = 160)
    private String samplingMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_result", nullable = false, length = 20)
    private WorkpaperResult testResult = WorkpaperResult.NOT_TESTED;

    @Column(name = "tested_by", length = 120)
    private String testedBy;

    @Column(name = "tested_at")
    private Instant testedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Long getId() { return id; }
    public Long getAuditId() { return auditId; }
    public void setAuditId(Long auditId) { this.auditId = auditId; }
    public String getControlCode() { return controlCode; }
    public void setControlCode(String controlCode) { this.controlCode = controlCode; }
    public String getControlTitle() { return controlTitle; }
    public void setControlTitle(String controlTitle) { this.controlTitle = controlTitle; }
    public String getEvidenceCode() { return evidenceCode; }
    public void setEvidenceCode(String evidenceCode) { this.evidenceCode = evidenceCode; }
    public String getSamplingMethod() { return samplingMethod; }
    public void setSamplingMethod(String samplingMethod) { this.samplingMethod = samplingMethod; }
    public WorkpaperResult getTestResult() { return testResult; }
    public void setTestResult(WorkpaperResult testResult) { this.testResult = testResult; }
    public String getTestedBy() { return testedBy; }
    public void setTestedBy(String testedBy) { this.testedBy = testedBy; }
    public Instant getTestedAt() { return testedAt; }
    public void setTestedAt(Instant testedAt) { this.testedAt = testedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
