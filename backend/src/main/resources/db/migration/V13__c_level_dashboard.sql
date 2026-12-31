-- C-Level Cyber Risk & Governance Dashboard:
-- FAIR/ALE business service financial exposure, regulatory posture ("Implement Once, Comply Many"),
-- Offensive PenTest <-> Defensive SOC <-> GRC convergence intelligence, and Board approval sign-off queue.

CREATE TABLE c_level_service_exposures (
    id                    BIGINT         NOT NULL AUTO_INCREMENT,
    service_code          VARCHAR(30)    NOT NULL,
    service_name          VARCHAR(160)   NOT NULL,
    business_unit         VARCHAR(120)   NOT NULL DEFAULT 'Enterprise',
    executive_owner       VARCHAR(120)   NOT NULL,
    criticality_tier      VARCHAR(30)    NOT NULL,
    inherent_likelihood   TINYINT        NOT NULL DEFAULT 3,
    inherent_impact       TINYINT        NOT NULL DEFAULT 4,
    residual_likelihood   TINYINT        NOT NULL DEFAULT 2,
    residual_impact       TINYINT        NOT NULL DEFAULT 3,
    inherent_ale_usd      DECIMAL(15,2)  NOT NULL DEFAULT 0,
    residual_ale_usd      DECIMAL(15,2)  NOT NULL DEFAULT 0,
    appetite_limit_usd    DECIMAL(15,2)  NOT NULL DEFAULT 250000,
    pentest_signal        VARCHAR(200)   NULL,
    soc_signal            VARCHAR(200)   NULL,
    mapped_controls       VARCHAR(400)   NULL,
    linked_cap_code       VARCHAR(40)    NULL,
    executive_assessment  VARCHAR(2000)  NULL,
    mitigation_authorized TINYINT(1)     NOT NULL DEFAULT 0,
    authorized_by         VARCHAR(120)   NULL,
    authorized_at         DATETIME(6)    NULL,
    created_at            DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_clevel_service_code UNIQUE (service_code),
    CONSTRAINT chk_clevel_tier CHECK (criticality_tier IN ('TIER_0_MISSION_CRITICAL', 'TIER_1_HIGH', 'TIER_2_MEDIUM', 'TIER_3_LOW')),
    CONSTRAINT chk_clevel_inh_l CHECK (inherent_likelihood BETWEEN 1 AND 5),
    CONSTRAINT chk_clevel_inh_i CHECK (inherent_impact BETWEEN 1 AND 5),
    CONSTRAINT chk_clevel_res_l CHECK (residual_likelihood BETWEEN 1 AND 5),
    CONSTRAINT chk_clevel_res_i CHECK (residual_impact BETWEEN 1 AND 5)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_clevel_service_bu ON c_level_service_exposures (business_unit);

CREATE TABLE c_level_regulatory_postures (
    id                      BIGINT       NOT NULL AUTO_INCREMENT,
    framework_name          VARCHAR(160) NOT NULL,
    current_readiness_pct   INT          NOT NULL DEFAULT 0,
    board_target_pct        INT          NOT NULL DEFAULT 95,
    next_audit_window       VARCHAR(120) NOT NULL,
    regulatory_exposure     VARCHAR(200) NOT NULL,
    shared_controls_pct     INT          NOT NULL DEFAULT 0,
    created_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_clevel_reg_readiness CHECK (current_readiness_pct BETWEEN 0 AND 100),
    CONSTRAINT chk_clevel_reg_target CHECK (board_target_pct BETWEEN 0 AND 100),
    CONSTRAINT chk_clevel_reg_shared CHECK (shared_controls_pct BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE c_level_convergence_items (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    pentest_finding     VARCHAR(220) NOT NULL,
    soc_telemetry       VARCHAR(220) NOT NULL,
    cve_exploit_intel   VARCHAR(160) NOT NULL,
    business_risk_score INT          NOT NULL,
    risk_severity       VARCHAR(20)  NOT NULL,
    mapped_controls     VARCHAR(300) NOT NULL,
    remediation_cap     VARCHAR(120) NOT NULL,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_clevel_conv_score CHECK (business_risk_score BETWEEN 0 AND 100),
    CONSTRAINT chk_clevel_conv_sev CHECK (risk_severity IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE c_level_board_approvals (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    decision_code    VARCHAR(30)   NOT NULL,
    title            VARCHAR(220)  NOT NULL,
    governance_type  VARCHAR(35)   NOT NULL,
    financial_impact VARCHAR(300)  NOT NULL,
    sponsor          VARCHAR(120)  NOT NULL,
    status           VARCHAR(25)   NOT NULL DEFAULT 'PENDING_SIGN_OFF',
    signed_by        VARCHAR(120)  NULL,
    signed_at        DATETIME(6)   NULL,
    review_notes     VARCHAR(1000) NULL,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_clevel_decision_code UNIQUE (decision_code),
    CONSTRAINT chk_clevel_gov_type CHECK (governance_type IN ('RISK_APPETITE_WAIVER', 'CAPITAL_REMEDIATION', 'GOVERNANCE_POLICY', 'BOARD_RISK_APPETITE')),
    CONSTRAINT chk_clevel_app_status CHECK (status IN ('PENDING_SIGN_OFF', 'REVIEW_REQUESTED', 'APPROVED', 'REJECTED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_clevel_approvals_status ON c_level_board_approvals (status);
