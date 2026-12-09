-- Compliance (ISO 27001:2022 & PCI-DSS v4.0) module:
-- control & gap register, audit evidence artifacts, ISO<->PCI cross-mapping matrix,
-- interactive audit readiness checklist, and AI anomaly/readiness alerts.

CREATE TABLE compliance_controls (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    control_code          VARCHAR(40)   NOT NULL,
    framework             VARCHAR(30)   NOT NULL,
    title                 VARCHAR(200)  NOT NULL,
    domain                VARCHAR(120)  NOT NULL,
    theme_group           VARCHAR(40)   NOT NULL,
    status                VARCHAR(25)   NOT NULL DEFAULT 'NON_COMPLIANT',
    severity              VARCHAR(20)   NOT NULL DEFAULT 'MEDIUM',
    owner                 VARCHAR(120)  NULL,
    linked_risk_code      VARCHAR(40)   NULL,
    linked_cve_id         VARCHAR(40)   NULL,
    linked_assets         VARCHAR(300)  NULL,
    business_service_id   BIGINT        NULL,
    business_service_name VARCHAR(160)  NULL,
    gap_description       VARCHAR(2000) NULL,
    cap_task_code         VARCHAR(30)   NULL,
    target_closure_date   DATE          NULL,
    remediated_at         DATETIME(6)   NULL,
    sample                TINYINT(1)    NOT NULL DEFAULT 0,
    created_by            BIGINT        NULL,
    created_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_compliance_controls_code UNIQUE (control_code),
    CONSTRAINT fk_compliance_controls_service FOREIGN KEY (business_service_id) REFERENCES business_services (id) ON DELETE SET NULL,
    CONSTRAINT fk_compliance_controls_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_compliance_framework CHECK (framework IN ('ISO_27001_2022', 'PCI_DSS_V4')),
    CONSTRAINT chk_compliance_status CHECK (status IN ('COMPLIANT', 'PARTIAL', 'NON_COMPLIANT')),
    CONSTRAINT chk_compliance_severity CHECK (severity IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_compliance_theme_group CHECK (theme_group IN (
        'ISO_A5_ORGANIZATIONAL', 'ISO_A6_PEOPLE', 'ISO_A7_PHYSICAL', 'ISO_A8_TECHNOLOGICAL',
        'PCI_REQ_1_2', 'PCI_REQ_3_4', 'PCI_REQ_5_6', 'PCI_REQ_7_8', 'PCI_REQ_9_10', 'PCI_REQ_11_12'
    ))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_compliance_controls_framework ON compliance_controls (framework);
CREATE INDEX idx_compliance_controls_status ON compliance_controls (status);
CREATE INDEX idx_compliance_controls_severity ON compliance_controls (severity);
CREATE INDEX idx_compliance_controls_theme ON compliance_controls (theme_group);

CREATE TABLE compliance_evidence (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    control_id          BIGINT       NOT NULL,
    artifact_name       VARCHAR(200) NOT NULL,
    file_name           VARCHAR(255) NULL,
    content_type        VARCHAR(120) NULL,
    file_size_bytes     BIGINT       NOT NULL DEFAULT 0,
    file_data           LONGBLOB     NULL,
    verification_status VARCHAR(25)  NOT NULL DEFAULT 'PENDING_REVIEW',
    verified_by         BIGINT       NULL,
    verified_at         DATETIME(6)  NULL,
    notes               VARCHAR(500) NULL,
    uploaded_by         BIGINT       NULL,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_compliance_evidence_control FOREIGN KEY (control_id) REFERENCES compliance_controls (id) ON DELETE CASCADE,
    CONSTRAINT fk_compliance_evidence_verified_by FOREIGN KEY (verified_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_compliance_evidence_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_compliance_evidence_status CHECK (verification_status IN ('VERIFIED', 'PENDING_REVIEW', 'REJECTED')),
    CONSTRAINT chk_compliance_evidence_size CHECK (file_size_bytes >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_compliance_evidence_control ON compliance_evidence (control_id);
CREATE INDEX idx_compliance_evidence_status ON compliance_evidence (verification_status);

CREATE TABLE compliance_cross_mappings (
    id                        BIGINT       NOT NULL AUTO_INCREMENT,
    iso_control_code          VARCHAR(40)  NOT NULL,
    iso_control_label         VARCHAR(160) NOT NULL,
    pci_requirement_label     VARCHAR(120) NOT NULL,
    control_objective         VARCHAR(300) NOT NULL,
    shared_evidence_artifacts VARCHAR(500) NOT NULL,
    coverage_status           VARCHAR(25)  NOT NULL DEFAULT 'PARTIAL',
    mapping_version           VARCHAR(20)  NOT NULL DEFAULT '2024.4',
    created_by                BIGINT       NULL,
    created_at                DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at                DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_compliance_mapping_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_compliance_mapping_status CHECK (coverage_status IN ('COMPLIANT', 'PARTIAL', 'NON_COMPLIANT'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_compliance_mapping_status ON compliance_cross_mappings (coverage_status);

CREATE TABLE compliance_checklist_items (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    category      VARCHAR(40)  NOT NULL,
    title         VARCHAR(255) NOT NULL,
    completed     TINYINT(1)   NOT NULL DEFAULT 0,
    completed_by  VARCHAR(120) NULL,
    completed_at  DATETIME(6)  NULL,
    display_order INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_compliance_checklist_cat CHECK (category IN (
        'PRE_AUDIT_PREPARATION', 'EVIDENCE_COMPLETENESS', 'TECHNICAL_VALIDATION', 'MANAGEMENT_REVIEW'
    ))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_compliance_checklist_cat ON compliance_checklist_items (category, display_order);

CREATE TABLE compliance_ai_alerts (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    alert_type   VARCHAR(30)  NOT NULL,
    severity     VARCHAR(20)  NOT NULL,
    title        VARCHAR(200) NOT NULL,
    message      VARCHAR(600) NOT NULL,
    control_id   BIGINT       NULL,
    control_code VARCHAR(40)  NULL,
    resolved     TINYINT(1)   NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_compliance_ai_alert_control FOREIGN KEY (control_id) REFERENCES compliance_controls (id) ON DELETE SET NULL,
    CONSTRAINT chk_compliance_ai_alert_type CHECK (alert_type IN ('CVE_VIOLATION', 'AI_EVIDENCE_ALERT', 'AUDIT_MILESTONE')),
    CONSTRAINT chk_compliance_ai_alert_sev CHECK (severity IN ('CRITICAL', 'HIGH', 'MEDIUM', 'INFO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_compliance_ai_alerts_resolved ON compliance_ai_alerts (resolved, created_at);
