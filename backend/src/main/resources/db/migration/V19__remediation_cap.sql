CREATE TABLE remediation_caps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cap_code VARCHAR(32) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    root_cause_notes TEXT,
    trigger_source VARCHAR(40) NOT NULL,
    linked_trigger_id VARCHAR(64),
    linked_risk_code VARCHAR(32),
    affected_asset VARCHAR(160),
    business_service VARCHAR(160),
    owner VARCHAR(160) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    stage VARCHAR(32) NOT NULL,
    due_date DATE NOT NULL,
    sla_breached BOOLEAN NOT NULL DEFAULT FALSE,
    sla_days_delta INT NOT NULL DEFAULT 0,
    escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalated_at TIMESTAMP NULL,
    progress_pct INT NOT NULL DEFAULT 0,
    iso_controls TEXT,
    pci_requirements TEXT,
    rescan_audit_summary TEXT,
    residual_risk_impact VARCHAR(255),
    ai_priority_score INT NOT NULL DEFAULT 50,
    closed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_cap_stage (stage),
    INDEX idx_cap_priority (priority),
    INDEX idx_cap_source (trigger_source)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE remediation_cap_milestones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cap_id BIGINT NOT NULL,
    sort_order INT NOT NULL DEFAULT 1,
    title VARCHAR(300) NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP NULL,
    CONSTRAINT fk_cap_ms_cap FOREIGN KEY (cap_id) REFERENCES remediation_caps(id) ON DELETE CASCADE,
    INDEX idx_cap_ms_cap (cap_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE remediation_cap_evidence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cap_id BIGINT NOT NULL,
    evidence_code VARCHAR(32) NOT NULL,
    artifact_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(24) NOT NULL DEFAULT 'PDF',
    uploaded_by VARCHAR(160),
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cap_evd_cap FOREIGN KEY (cap_id) REFERENCES remediation_caps(id) ON DELETE CASCADE,
    INDEX idx_cap_evd_cap (cap_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
