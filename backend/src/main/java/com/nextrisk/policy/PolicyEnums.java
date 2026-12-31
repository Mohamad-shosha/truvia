package com.nextrisk.policy;

public final class PolicyEnums {

    private PolicyEnums() {
    }

    public enum PolicyCategory {
        GOVERNANCE("Governance"),
        IDENTITY_ACCESS("Identity & Access"),
        TECHNICAL_OPERATIONS("Technical Operations"),
        DATA_CRYPTO("Data & Crypto"),
        RESILIENCE_PHYSICAL("Resilience & Physical");

        private final String label;

        PolicyCategory(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum LifecycleStage {
        DRAFT("Draft", 1),
        UNDER_REVIEW("Under Review", 2),
        AWAITING_APPROVAL("Awaiting Approval", 3),
        PUBLISHED("Published", 4),
        REVIEW_DUE("Review Due", 2),
        RETIRED("Retired", 5);

        private final String label;
        private final int stepOrder;

        LifecycleStage(String label, int stepOrder) {
            this.label = label;
            this.stepOrder = stepOrder;
        }

        public String getLabel() {
            return label;
        }

        public int getStepOrder() {
            return stepOrder;
        }
    }

    public enum ReviewCadence {
        QUARTERLY("Quarterly (3 Months)", 3),
        SEMI_ANNUAL("Semi-Annual (6 Months)", 6),
        ANNUAL("Annual (12 Months)", 12),
        BIENNIAL("Biennial (24 Months)", 24);

        private final String label;
        private final int months;

        ReviewCadence(String label, int months) {
            this.label = label;
            this.months = months;
        }

        public String getLabel() {
            return label;
        }

        public int getMonths() {
            return months;
        }
    }

    public enum VersionBumpType {
        INITIAL,
        MINOR,
        MAJOR
    }

    public enum CampaignStatus {
        ACTIVE("Active"),
        ACTION_NEEDED("Action Needed"),
        COMPLETED("Completed");

        private final String label;

        CampaignStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum AiGapSeverity {
        CRITICAL,
        HIGH,
        MEDIUM
    }

    public enum AiGapStatus {
        OPEN,
        DRAFT_CREATED,
        RESOLVED
    }
}
