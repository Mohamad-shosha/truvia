package com.nextrisk.asset;

public final class AssetEnums {

    private AssetEnums() {
    }

    public enum AssetType {
        SERVER_CLOUD("Servers & Cloud Hosts"),
        WEB_API_APP("Web & API Applications"),
        CORPORATE_ENDPOINT("Corporate Endpoints"),
        NETWORK_FIREWALL("Network & Firewalls"),
        MANAGED_DATABASE("Managed Databases");

        private final String label;

        AssetType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum AssetStatus {
        ACTIVE, MAINTENANCE, PLANNED, UNDER_REVIEW, RETIRED
    }

    public enum LifecycleStage {
        REQUESTED_PLANNED("Requested / Planned", "Business need, sponsor and budget recorded"),
        ACQUIRED_PROVISIONED("Acquired / Provisioned", "Asset ID, owner, configuration and supplier captured"),
        IN_SERVICE("In Service", "Classification, service mapping and control baseline maintained"),
        UNDER_REVIEW_MAINTENANCE("Under Review / Maintenance", "Periodic reassessment, patching and ownership validation"),
        RETIRED_DISPOSED("Retired / Disposed", "Access revoked, data securely disposed and record retained");

        private final String label;
        private final String description;

        LifecycleStage(String label, String description) {
            this.label = label;
            this.description = description;
        }

        public String label() {
            return label;
        }

        public String description() {
            return description;
        }
    }

    public enum CriticalityTier {
        CRITICAL("Critical (Tier 1)", 4),
        HIGH("High (Tier 2)", 3),
        MEDIUM("Medium (Tier 3)", 2),
        LOW("Low (Tier 4)", 1);

        private final String label;
        private final int rank;

        CriticalityTier(String label, int rank) {
            this.label = label;
            this.rank = rank;
        }

        public String label() {
            return label;
        }

        public int rank() {
            return rank;
        }
    }

    public enum DataClassification {
        PUBLIC("Public"),
        INTERNAL("Internal"),
        INTERNAL_RESTRICTED("Internal Restricted"),
        CONFIDENTIAL("Confidential"),
        HIGHLY_CONFIDENTIAL_PII("Highly Confidential (PII)"),
        RESTRICTED_PCI_DSS("Restricted / PCI-DSS");

        private final String label;

        DataClassification(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum AssetEnvironment {
        PRODUCTION, STAGING, DEVELOPMENT, DR, CORPORATE
    }

    public enum CveSeverity {
        CRITICAL(4), HIGH(3), MEDIUM(2), LOW(1), NONE(0);

        private final int rank;

        CveSeverity(int rank) {
            this.rank = rank;
        }

        public int rank() {
            return rank;
        }
    }

    public enum ServiceStatus {
        ACTIVE, DEGRADED, PLANNED, RETIRED
    }
}
