CREATE TABLE governance_policies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    policy_code VARCHAR(32) NOT NULL UNIQUE,
    version VARCHAR(16) NOT NULL,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(40) NOT NULL,
    lifecycle_stage VARCHAR(32) NOT NULL,
    owner VARCHAR(160) NOT NULL,
    approver VARCHAR(160) NOT NULL,
    next_approver VARCHAR(160),
    workflow_step INT NOT NULL DEFAULT 1,
    reviewer_note TEXT,
    review_cadence VARCHAR(32) NOT NULL DEFAULT 'ANNUAL',
    effective_date DATE,
    next_review_date DATE,
    last_audit_signoff_date DATE,
    attestation_rate INT NOT NULL DEFAULT 0,
    has_ai_gap BOOLEAN NOT NULL DEFAULT FALSE,
    executive_summary TEXT,
    key_clauses TEXT,
    iso_controls TEXT,
    pci_requirements TEXT,
    linked_risks TEXT,
    linked_exceptions TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_policy_stage (lifecycle_stage),
    INDEX idx_policy_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE policy_revisions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    policy_id BIGINT NOT NULL,
    version VARCHAR(16) NOT NULL,
    revision_date DATE NOT NULL,
    changelog_note VARCHAR(500) NOT NULL,
    bump_type VARCHAR(16) NOT NULL DEFAULT 'MINOR',
    published_by VARCHAR(160),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_policy_rev_policy FOREIGN KEY (policy_id) REFERENCES governance_policies(id) ON DELETE CASCADE,
    INDEX idx_policy_rev_policy (policy_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE policy_attestation_campaigns (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    campaign_code VARCHAR(32) NOT NULL UNIQUE,
    policy_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    target_audience VARCHAR(160) NOT NULL,
    audience_total INT NOT NULL,
    completed_count INT NOT NULL DEFAULT 0,
    due_date DATE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    reminders_sent INT NOT NULL DEFAULT 0,
    last_reminder_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_policy_camp_policy FOREIGN KEY (policy_id) REFERENCES governance_policies(id) ON DELETE CASCADE,
    INDEX idx_policy_camp_policy (policy_id),
    INDEX idx_policy_camp_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE policy_ai_gaps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    gap_code VARCHAR(32) NOT NULL UNIQUE,
    policy_id BIGINT NOT NULL,
    framework VARCHAR(64) NOT NULL,
    control_ref VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_policy_gap_policy FOREIGN KEY (policy_id) REFERENCES governance_policies(id) ON DELETE CASCADE,
    INDEX idx_policy_gap_policy (policy_id),
    INDEX idx_policy_gap_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
