-- Internal Audits & Assurance Management:
-- Annual audit plan & lifecycle stages, Findings & Non-Conformities (NCR) register,
-- and live Control Testing & Fieldwork workpapers.

CREATE TABLE internal_audits (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    audit_code   VARCHAR(30)  NULL,
    title        VARCHAR(220) NOT NULL,
    framework    VARCHAR(30)  NOT NULL DEFAULT 'ISO_27001_2022',
    scope        VARCHAR(500) NOT NULL,
    lead_auditor VARCHAR(120) NOT NULL,
    stage        VARCHAR(30)  NOT NULL DEFAULT 'PLANNED',
    progress_pct INT          NOT NULL DEFAULT 0,
    target_date  DATE         NOT NULL,
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_internal_audits_code UNIQUE (audit_code),
    CONSTRAINT chk_audit_fw CHECK (framework IN ('ISO_27001_2022', 'PCI_DSS_V4', 'INTEGRATED')),
    CONSTRAINT chk_audit_stage CHECK (stage IN ('PLANNED', 'FIELDWORK', 'DRAFT_REPORT', 'MANAGEMENT_RESPONSE', 'CLOSED')),
    CONSTRAINT chk_audit_progress CHECK (progress_pct BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_internal_audits_stage ON internal_audits (stage);

CREATE TABLE audit_findings (
    id                     BIGINT        NOT NULL AUTO_INCREMENT,
    finding_code           VARCHAR(30)   NULL,
    audit_id               BIGINT        NOT NULL,
    title                  VARCHAR(220)  NOT NULL,
    classification         VARCHAR(25)   NOT NULL DEFAULT 'MINOR_NCR',
    control_ref            VARCHAR(60)   NOT NULL,
    target_asset_or_policy VARCHAR(160)  NULL,
    linked_risk_code       VARCHAR(40)   NULL,
    linked_cap_code        VARCHAR(40)   NULL,
    linked_evidence_code   VARCHAR(40)   NULL,
    status                 VARCHAR(30)   NOT NULL DEFAULT 'OPEN',
    root_cause             VARCHAR(1500) NULL,
    auditor_notes          VARCHAR(1500) NULL,
    closed_at              DATETIME(6)   NULL,
    created_at             DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at             DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_audit_findings_code UNIQUE (finding_code),
    CONSTRAINT fk_audit_findings_audit FOREIGN KEY (audit_id) REFERENCES internal_audits (id) ON DELETE CASCADE,
    CONSTRAINT chk_finding_class CHECK (classification IN ('MAJOR_NCR', 'MINOR_NCR', 'OFI')),
    CONSTRAINT chk_finding_status CHECK (status IN ('OPEN', 'CAP_IN_PROGRESS', 'PENDING_VERIFICATION', 'CLOSED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_audit_findings_audit ON audit_findings (audit_id);
CREATE INDEX idx_audit_findings_status ON audit_findings (status);

CREATE TABLE audit_workpapers (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    audit_id        BIGINT       NOT NULL,
    control_code    VARCHAR(40)  NOT NULL,
    control_title   VARCHAR(200) NOT NULL,
    evidence_code   VARCHAR(40)  NULL,
    sampling_method VARCHAR(160) NOT NULL,
    test_result     VARCHAR(20)  NOT NULL DEFAULT 'NOT_TESTED',
    tested_by       VARCHAR(120) NULL,
    tested_at       DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_wp_audit FOREIGN KEY (audit_id) REFERENCES internal_audits (id) ON DELETE CASCADE,
    CONSTRAINT chk_wp_result CHECK (test_result IN ('PASS', 'PARTIAL', 'FAIL', 'NOT_TESTED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_audit_wp_audit ON audit_workpapers (audit_id);
