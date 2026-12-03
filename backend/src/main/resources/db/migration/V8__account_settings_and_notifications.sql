-- Settings page: per-user preferences, profile photo and an in-app notification inbox.

-- One JSON document per user (language, theme, accessibility, notification and AI-assistant switches).
-- notifications_read_at is kept for "Mark all as read".
CREATE TABLE user_preferences (
    user_id     BIGINT       NOT NULL,
    settings    TEXT         NOT NULL,
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_preferences_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Profile photo, kept apart from users so the image is only loaded when it is shown.
CREATE TABLE user_avatars (
    user_id       BIGINT       NOT NULL,
    content_type  VARCHAR(40)  NOT NULL,
    data          MEDIUMBLOB   NOT NULL,
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_avatars_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE notifications (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    -- CRITICAL_RISK, SUPPORT, ACCOUNT
    category    VARCHAR(30)  NOT NULL,
    title       VARCHAR(160) NOT NULL,
    body        VARCHAR(400) NULL,
    tag         VARCHAR(40)  NULL,
    link        VARCHAR(200) NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at     DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at);
