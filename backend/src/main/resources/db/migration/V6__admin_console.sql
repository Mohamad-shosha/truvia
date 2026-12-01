-- Admin console: two more platform roles, richer user profiles, per-session telemetry and
-- per-user sidebar module overrides.

INSERT IGNORE INTO roles (name) VALUES ('ROLE_IT_MANAGER'), ('ROLE_EXEC_MGMT');

ALTER TABLE users
    ADD COLUMN phone    VARCHAR(40) NULL,
    ADD COLUMN country  VARCHAR(80) NULL,
    ADD COLUMN birthday DATE        NULL,
    ADD COLUMN gender   VARCHAR(20) NULL;

-- A sign-in now remembers its session (refresh-token family), when it was last active,
-- and the client it came from. last_active_at is advanced on every token refresh.
ALTER TABLE login_events
    ADD COLUMN family_id      VARCHAR(36)  NULL,
    ADD COLUMN last_active_at DATETIME(6)  NULL,
    ADD COLUMN ip_address     VARCHAR(45)  NULL,
    ADD COLUMN user_agent     VARCHAR(400) NULL;

CREATE INDEX idx_login_events_family ON login_events (family_id);

UPDATE login_events SET last_active_at = created_at WHERE last_active_at IS NULL;

-- Explicit per-user module visibility. Absent row = the role's default (visible).
CREATE TABLE user_module_overrides (
    user_id    BIGINT       NOT NULL,
    module_key VARCHAR(60)  NOT NULL,
    enabled    TINYINT(1)   NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    updated_by VARCHAR(120) NULL,
    PRIMARY KEY (user_id, module_key),
    CONSTRAINT fk_module_overrides_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
