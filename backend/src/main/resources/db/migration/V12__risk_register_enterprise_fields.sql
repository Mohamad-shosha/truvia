-- Risk Register enterprise fields (threat/detection sources, affected asset, controls,
-- control effectiveness, appetite, financial exposure, action plan, review schedule, notes)
-- and risk_comments table for View Risk collaboration.

ALTER TABLE risks
    ADD COLUMN detection_source             VARCHAR(200)   NULL AFTER category,
    ADD COLUMN threat_source                VARCHAR(200)   NULL AFTER detection_source,
    ADD COLUMN affected_asset               VARCHAR(200)   NULL AFTER threat_source,
    ADD COLUMN vulnerability_ref            VARCHAR(80)    NULL AFTER affected_asset,
    ADD COLUMN existing_controls            VARCHAR(1000)  NULL AFTER impact,
    ADD COLUMN control_effectiveness        VARCHAR(30)    NULL AFTER existing_controls,
    ADD COLUMN within_appetite              TINYINT(1)     NULL AFTER residual_impact,
    ADD COLUMN estimated_financial_exposure DECIMAL(15,2)  NULL AFTER within_appetite,
    ADD COLUMN action_plan_id               VARCHAR(40)    NULL AFTER treatment,
    ADD COLUMN mitigation_summary           VARCHAR(2000)  NULL AFTER action_plan_id,
    ADD COLUMN action_owner                 VARCHAR(120)   NULL AFTER mitigation_summary,
    ADD COLUMN treatment_due_date           DATE           NULL AFTER action_owner,
    ADD COLUMN review_frequency             VARCHAR(30)    NULL AFTER treatment_due_date,
    ADD COLUMN next_review_date             DATE           NULL AFTER review_frequency,
    ADD COLUMN notes                        VARCHAR(2000)  NULL AFTER next_review_date,
    ADD CONSTRAINT chk_risks_control_eff CHECK (
        control_effectiveness IS NULL OR control_effectiveness IN ('EFFECTIVE', 'PARTIALLY_EFFECTIVE', 'INEFFECTIVE')
    ),
    ADD CONSTRAINT chk_risks_review_freq CHECK (
        review_frequency IS NULL OR review_frequency IN ('WEEKLY', 'BI_WEEKLY', 'MONTHLY', 'QUARTERLY', 'SEMI_ANNUALLY', 'ANNUALLY')
    );

CREATE TABLE risk_comments (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    risk_id     BIGINT        NOT NULL,
    author_id   BIGINT        NULL,
    author_name VARCHAR(120)  NOT NULL,
    body        VARCHAR(2000) NOT NULL,
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_risk_comments_risk FOREIGN KEY (risk_id) REFERENCES risks (id) ON DELETE CASCADE,
    CONSTRAINT fk_risk_comments_author FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_risk_comments_risk ON risk_comments (risk_id, created_at);
