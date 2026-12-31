-- Evidence Repository & AI Verification:
-- Centralized audit artifacts with SHA-256 integrity hashes, automated AI verification,
-- per-artifact audit trail history, and recurring freshness/collection schedules.

CREATE TABLE evidence_artifacts (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    evidence_code      VARCHAR(30)   NULL,
    title              VARCHAR(220)  NOT NULL,
    file_name          VARCHAR(255)  NOT NULL,
    file_type          VARCHAR(30)   NOT NULL DEFAULT 'PDF_DOCUMENT',
    file_size_label    VARCHAR(40)   NOT NULL DEFAULT '1.2 MB',
    version_label      VARCHAR(20)   NOT NULL DEFAULT 'v1.0',
    sha256_hash        VARCHAR(64)   NOT NULL,
    framework_scope    VARCHAR(30)   NOT NULL DEFAULT 'BOTH_ISO_PCI',
    collection_method  VARCHAR(20)   NOT NULL DEFAULT 'MANUAL',
    linked_controls    VARCHAR(400)  NULL,
    linked_asset       VARCHAR(160)  NULL,
    linked_service     VARCHAR(160)  NULL,
    linked_risks       VARCHAR(200)  NULL,
    owner              VARCHAR(120)  NOT NULL,
    ai_check_status    VARCHAR(20)   NOT NULL DEFAULT 'VERIFIED',
    ai_confidence_pct  INT           NOT NULL DEFAULT 92,
    ai_finding_summary VARCHAR(600)  NULL,
    review_status      VARCHAR(30)   NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewer_notes     VARCHAR(1500) NULL,
    linked_cap_code    VARCHAR(40)   NULL,
    uploaded_date      DATE          NOT NULL,
    valid_until        DATE          NOT NULL,
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_ev_artifact_code UNIQUE (evidence_code),
    CONSTRAINT chk_ev_file_type CHECK (file_type IN ('PDF_DOCUMENT', 'CSV_SPREADSHEET', 'LOG_FILE', 'JSON_CONFIG', 'IMAGE_SCREENSHOT', 'OTHER')),
    CONSTRAINT chk_ev_fw_scope CHECK (framework_scope IN ('BOTH_ISO_PCI', 'ISO_27001', 'PCI_DSS')),
    CONSTRAINT chk_ev_coll_method CHECK (collection_method IN ('AUTOMATED', 'MANUAL')),
    CONSTRAINT chk_ev_ai_status CHECK (ai_check_status IN ('VERIFIED', 'AI_FLAGGED', 'PENDING')),
    CONSTRAINT chk_ev_review_status CHECK (review_status IN ('APPROVED', 'PENDING_REVIEW', 'AI_FLAGGED', 'RESUBMISSION_REQUESTED', 'EXPIRED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_ev_artifacts_review ON evidence_artifacts (review_status);
CREATE INDEX idx_ev_artifacts_valid ON evidence_artifacts (valid_until);

CREATE TABLE evidence_audit_trail (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    artifact_id BIGINT       NOT NULL,
    event_text  VARCHAR(500) NOT NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_ev_trail_artifact FOREIGN KEY (artifact_id) REFERENCES evidence_artifacts (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_ev_trail_artifact ON evidence_audit_trail (artifact_id, created_at);

CREATE TABLE evidence_collection_schedules (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    schedule_code        VARCHAR(30)  NULL,
    artifact_title       VARCHAR(220) NOT NULL,
    linked_evidence_code VARCHAR(30)  NULL,
    cadence              VARCHAR(20)  NOT NULL DEFAULT 'QUARTERLY',
    controls_covered     VARCHAR(300) NOT NULL,
    collection_source    VARCHAR(160) NOT NULL,
    next_due_date        DATE         NOT NULL,
    last_collected_at    DATETIME(6)  NULL,
    created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_ev_sched_code UNIQUE (schedule_code),
    CONSTRAINT chk_ev_sched_cadence CHECK (cadence IN ('MONTHLY', 'QUARTERLY', 'SEMI_ANNUAL', 'ANNUAL'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
