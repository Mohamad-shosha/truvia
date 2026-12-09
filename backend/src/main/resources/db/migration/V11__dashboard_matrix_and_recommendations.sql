-- Executive GRC Dashboard: configurable 5x5 Risk Assessment Formula & Matrix thresholds
-- and autonomous AI Recommendations queue.

CREATE TABLE risk_matrix_config (
    id           BIGINT      NOT NULL,
    low_min      INT         NOT NULL DEFAULT 1,
    low_max      INT         NOT NULL DEFAULT 4,
    medium_min   INT         NOT NULL DEFAULT 5,
    medium_max   INT         NOT NULL DEFAULT 9,
    high_min     INT         NOT NULL DEFAULT 10,
    high_max     INT         NOT NULL DEFAULT 14,
    critical_min INT         NOT NULL DEFAULT 15,
    critical_max INT         NOT NULL DEFAULT 25,
    updated_by   VARCHAR(120) NULL,
    updated_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_matrix_bounds CHECK (
        low_min = 1
        AND low_max >= low_min
        AND medium_min = low_max + 1
        AND medium_max >= medium_min
        AND high_min = medium_max + 1
        AND high_max >= high_min
        AND critical_min = high_max + 1
        AND critical_max = 25
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE dashboard_recommendations (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    priority    VARCHAR(20)  NOT NULL,
    title       VARCHAR(200) NOT NULL,
    description VARCHAR(500) NOT NULL,
    target_type VARCHAR(40)  NULL,
    target_code VARCHAR(40)  NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    applied_by  VARCHAR(120) NULL,
    applied_at  DATETIME(6)  NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_rec_priority CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_rec_status CHECK (status IN ('PENDING', 'APPLIED', 'DISMISSED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_dashboard_rec_status ON dashboard_recommendations (status, created_at);
