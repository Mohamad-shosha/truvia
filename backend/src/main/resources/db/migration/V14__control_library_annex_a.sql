-- Control Library (ISO/IEC 27001:2022 Annex A):
-- Master control catalog, Statement of Applicability (SoA), cross-framework mappings (PCI-DSS & NIST CSF 2.0),
-- ISO 27001:2022 control attributes matrix, and linked evidence artifacts.

CREATE TABLE annex_controls (
    id                      BIGINT        NOT NULL AUTO_INCREMENT,
    control_code            VARCHAR(30)   NOT NULL,
    title                   VARCHAR(200)  NOT NULL,
    theme                   VARCHAR(30)   NOT NULL,
    description_guidance    VARCHAR(2000) NULL,
    applicable              TINYINT(1)    NOT NULL DEFAULT 1,
    justification_reason    VARCHAR(30)   NOT NULL DEFAULT 'REGULATORY',
    justification_notes     VARCHAR(1000) NULL,
    implementation_status   VARCHAR(25)   NOT NULL DEFAULT 'IMPLEMENTED',
    effectiveness           VARCHAR(25)   NOT NULL DEFAULT 'EFFECTIVE',
    owner                   VARCHAR(120)  NULL,
    linked_risks            VARCHAR(300)  NULL,
    linked_assets           VARCHAR(300)  NULL,
    pci_dss_mapping         VARCHAR(100)  NULL,
    nist_csf_mapping        VARCHAR(100)  NULL,
    control_type            VARCHAR(25)   NOT NULL DEFAULT 'PREVENTIVE',
    infosec_properties      VARCHAR(30)   NOT NULL DEFAULT 'C, I, A',
    cybersecurity_concept   VARCHAR(25)   NOT NULL DEFAULT 'PROTECT',
    operational_capability  VARCHAR(100)  NOT NULL DEFAULT 'Governance',
    security_domain         VARCHAR(35)   NOT NULL DEFAULT 'GOVERNANCE_ECOSYSTEM',
    linked_cap_code         VARCHAR(40)   NULL,
    last_reviewed_date      DATE          NULL,
    created_at              DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_annex_controls_code UNIQUE (control_code),
    CONSTRAINT chk_annex_theme CHECK (theme IN ('A5_ORGANIZATIONAL', 'A6_PEOPLE', 'A7_PHYSICAL', 'A8_TECHNOLOGICAL')),
    CONSTRAINT chk_annex_just CHECK (justification_reason IN ('REGULATORY', 'RISK_ASSESSMENT', 'CONTRACTUAL', 'BUSINESS_REQ', 'NOT_APPLICABLE')),
    CONSTRAINT chk_annex_impl CHECK (implementation_status IN ('IMPLEMENTED', 'PARTIAL', 'NOT_IMPLEMENTED')),
    CONSTRAINT chk_annex_eff CHECK (effectiveness IN ('EFFECTIVE', 'PARTIALLY_EFFECTIVE', 'INEFFECTIVE')),
    CONSTRAINT chk_annex_type CHECK (control_type IN ('PREVENTIVE', 'DETECTIVE', 'CORRECTIVE')),
    CONSTRAINT chk_annex_concept CHECK (cybersecurity_concept IN ('IDENTIFY', 'PROTECT', 'DETECT', 'RESPOND', 'RECOVER')),
    CONSTRAINT chk_annex_domain CHECK (security_domain IN ('GOVERNANCE_ECOSYSTEM', 'PROTECTION', 'DEFENCE', 'RESILIENCE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_annex_controls_theme ON annex_controls (theme);
CREATE INDEX idx_annex_controls_status ON annex_controls (implementation_status);
CREATE INDEX idx_annex_controls_applicable ON annex_controls (applicable);

CREATE TABLE annex_control_evidence (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    control_id    BIGINT       NOT NULL,
    document_name VARCHAR(220) NOT NULL,
    evidence_type VARCHAR(30)  NOT NULL DEFAULT 'POLICY',
    status        VARCHAR(25)  NOT NULL DEFAULT 'VERIFIED',
    uploaded_by   VARCHAR(120) NULL,
    uploaded_date DATE         NOT NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_annex_ev_control FOREIGN KEY (control_id) REFERENCES annex_controls (id) ON DELETE CASCADE,
    CONSTRAINT chk_annex_ev_type CHECK (evidence_type IN ('POLICY', 'AUDIT_REPORT', 'CONFIG_LOG', 'SCREENSHOT', 'CERTIFICATE')),
    CONSTRAINT chk_annex_ev_status CHECK (status IN ('VERIFIED', 'PENDING_REVIEW', 'REJECTED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_annex_ev_control ON annex_control_evidence (control_id);
