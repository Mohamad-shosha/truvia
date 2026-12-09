-- Assets & Business Services module: business service catalogue, enterprise asset inventory,
-- and formal service-to-asset dependency mappings.

CREATE TABLE business_services (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    code                VARCHAR(20)  NULL,
    name                VARCHAR(160) NOT NULL,
    business_unit       VARCHAR(120) NOT NULL,
    owner               VARCHAR(120) NOT NULL,
    criticality         VARCHAR(20)  NOT NULL,
    availability_target VARCHAR(120) NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    description         VARCHAR(2000) NULL,
    sample              TINYINT(1)   NOT NULL DEFAULT 0,
    created_by          BIGINT       NULL,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_business_services_code UNIQUE (code),
    CONSTRAINT fk_business_services_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_business_services_criticality CHECK (criticality IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_business_services_status CHECK (status IN ('ACTIVE', 'DEGRADED', 'PLANNED', 'RETIRED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_business_services_criticality ON business_services (criticality);

CREATE TABLE assets (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    code                 VARCHAR(20)   NULL,
    name                 VARCHAR(160)  NOT NULL,
    asset_type           VARCHAR(30)   NOT NULL,
    category             VARCHAR(100)  NOT NULL,
    status               VARCHAR(25)   NOT NULL DEFAULT 'ACTIVE',
    lifecycle_stage      VARCHAR(35)   NOT NULL DEFAULT 'IN_SERVICE',
    owner                VARCHAR(120)  NULL,
    department           VARCHAR(120)  NULL,
    location             VARCHAR(140)  NULL,
    valuation_usd        DECIMAL(15,2) NULL,
    criticality          VARCHAR(20)   NOT NULL,
    business_service_id  BIGINT        NULL,
    data_classification  VARCHAR(35)   NULL,
    environment          VARCHAR(25)   NOT NULL DEFAULT 'PRODUCTION',
    hostname_or_ip       VARCHAR(200)  NULL,
    internet_facing      TINYINT(1)    NOT NULL DEFAULT 0,
    managed              TINYINT(1)    NOT NULL DEFAULT 1,
    monitoring_tool      VARCHAR(100)  NULL,
    description          VARCHAR(2000) NULL,
    open_cve_count       INT           NOT NULL DEFAULT 0,
    highest_cve_severity VARCHAR(20)   NULL,
    exposure_summary     VARCHAR(300)  NULL,
    last_reviewed_at     DATETIME(6)   NULL,
    sample               TINYINT(1)    NOT NULL DEFAULT 0,
    created_by           BIGINT        NULL,
    created_at           DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at           DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_assets_code UNIQUE (code),
    CONSTRAINT fk_assets_business_service FOREIGN KEY (business_service_id) REFERENCES business_services (id) ON DELETE SET NULL,
    CONSTRAINT fk_assets_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_assets_type CHECK (asset_type IN ('SERVER_CLOUD', 'WEB_API_APP', 'CORPORATE_ENDPOINT', 'NETWORK_FIREWALL', 'MANAGED_DATABASE')),
    CONSTRAINT chk_assets_status CHECK (status IN ('ACTIVE', 'MAINTENANCE', 'PLANNED', 'UNDER_REVIEW', 'RETIRED')),
    CONSTRAINT chk_assets_lifecycle CHECK (lifecycle_stage IN ('REQUESTED_PLANNED', 'ACQUIRED_PROVISIONED', 'IN_SERVICE', 'UNDER_REVIEW_MAINTENANCE', 'RETIRED_DISPOSED')),
    CONSTRAINT chk_assets_criticality CHECK (criticality IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_assets_environment CHECK (environment IN ('PRODUCTION', 'STAGING', 'DEVELOPMENT', 'DR', 'CORPORATE')),
    CONSTRAINT chk_assets_data_class CHECK (data_classification IS NULL OR data_classification IN ('PUBLIC', 'INTERNAL', 'INTERNAL_RESTRICTED', 'CONFIDENTIAL', 'HIGHLY_CONFIDENTIAL_PII', 'RESTRICTED_PCI_DSS')),
    CONSTRAINT chk_assets_cve_sev CHECK (highest_cve_severity IS NULL OR highest_cve_severity IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW', 'NONE')),
    CONSTRAINT chk_assets_open_cve CHECK (open_cve_count >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_assets_type ON assets (asset_type);
CREATE INDEX idx_assets_criticality ON assets (criticality);
CREATE INDEX idx_assets_environment ON assets (environment);
CREATE INDEX idx_assets_service ON assets (business_service_id);

CREATE TABLE service_asset_dependencies (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    business_service_id BIGINT       NOT NULL,
    asset_id            BIGINT       NOT NULL,
    relationship        VARCHAR(200) NOT NULL,
    criticality         VARCHAR(20)  NOT NULL,
    validated           TINYINT(1)   NOT NULL DEFAULT 0,
    notes               VARCHAR(500) NULL,
    created_by          BIGINT       NULL,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_service_asset_dep UNIQUE (business_service_id, asset_id),
    CONSTRAINT fk_dep_service FOREIGN KEY (business_service_id) REFERENCES business_services (id) ON DELETE CASCADE,
    CONSTRAINT fk_dep_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE,
    CONSTRAINT fk_dep_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_dep_criticality CHECK (criticality IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_dep_service ON service_asset_dependencies (business_service_id);
CREATE INDEX idx_dep_asset ON service_asset_dependencies (asset_id);
