-- Cross-Framework Mapping & Control Harmonization (UCM):
-- Unified Control Models across ISO 27001:2022, PCI-DSS v4.0, NIST CSF 2.0, SOC 2 Type II, CIS v8,
-- Shared Evidence & Reuse Ledger, and PenTest/SOC/Risk Multi-Framework Cascade Correlations.

CREATE TABLE ucm_controls (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    ucm_code              VARCHAR(30)   NULL,
    title                 VARCHAR(220)  NOT NULL,
    domain                VARCHAR(100)  NOT NULL,
    iso27001_clause       VARCHAR(80)   NULL,
    pci_dss_req           VARCHAR(80)   NULL,
    nist_csf_subcat       VARCHAR(80)   NULL,
    soc2_criteria         VARCHAR(80)   NULL,
    cis_v8_control        VARCHAR(80)   NULL,
    equivalence_type      VARCHAR(25)   NOT NULL DEFAULT 'EXACT_1_TO_1',
    harmonization_status  VARCHAR(25)   NOT NULL DEFAULT 'HARMONIZED',
    delta_gap_note        VARCHAR(1000) NULL,
    primary_evidence_code VARCHAR(40)   NULL,
    created_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_ucm_code UNIQUE (ucm_code),
    CONSTRAINT chk_ucm_equiv CHECK (equivalence_type IN ('EXACT_1_TO_1', 'SUPERSET', 'PARTIAL_OVERLAP')),
    CONSTRAINT chk_ucm_status CHECK (harmonization_status IN ('HARMONIZED', 'PARTIAL_GAP', 'CASCADING_FAIL', 'PENDING_VERIFICATION'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_ucm_domain ON ucm_controls (domain);
CREATE INDEX idx_ucm_status ON ucm_controls (harmonization_status);

CREATE TABLE ucm_shared_evidence (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    evidence_code        VARCHAR(30)   NOT NULL,
    artifact_title       VARCHAR(220)  NOT NULL,
    linked_ucms          VARCHAR(300)  NOT NULL,
    frameworks_satisfied VARCHAR(300)  NOT NULL,
    reuse_multiplier     DECIMAL(4,1)  NOT NULL DEFAULT 5.0,
    owner                VARCHAR(120)  NOT NULL,
    verification_status  VARCHAR(25)   NOT NULL DEFAULT 'PENDING_VERIFICATION',
    verified_by          VARCHAR(120)  NULL,
    verified_at          DATETIME(6)   NULL,
    created_at           DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at           DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_ucm_evidence_code UNIQUE (evidence_code),
    CONSTRAINT chk_ucm_ev_status CHECK (verification_status IN ('VERIFIED', 'PENDING_VERIFICATION', 'FLAGGED_GAP'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE ucm_cascade_correlations (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    finding_code        VARCHAR(40)   NOT NULL,
    source_type         VARCHAR(30)   NOT NULL,
    source_telemetry    VARCHAR(220)  NOT NULL,
    ucm_code            VARCHAR(30)   NOT NULL,
    cascaded_violations VARCHAR(400)  NOT NULL,
    risk_code           VARCHAR(40)   NULL,
    cap_code            VARCHAR(40)   NULL,
    created_at          DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_ucm_cascade_src CHECK (source_type IN ('OFFENSIVE_PENTEST', 'DEFENSIVE_SOC', 'THREAT_INTEL'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_ucm_cascade_ucm ON ucm_cascade_correlations (ucm_code);
