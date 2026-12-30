package com.nextrisk.clevel;

/** Value types for the C-Level Cyber Risk & Governance Dashboard. */
public final class CLevelEnums {

    private CLevelEnums() {
    }

    public enum CriticalityTier {
        TIER_0_MISSION_CRITICAL("Tier-0 Mission Critical"),
        TIER_1_HIGH("Tier-1 High"),
        TIER_2_MEDIUM("Tier-2 Medium"),
        TIER_3_LOW("Tier-3 Low");

        private final String label;

        CriticalityTier(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum AppetiteStatus {
        EXCEEDS_APPETITE("Exceeds Appetite"),
        NEAR_LIMIT("Near Limit"),
        WITHIN_APPETITE("Within Appetite");

        private final String label;

        AppetiteStatus(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum HeatmapMode {
        INHERENT, RESIDUAL
    }

    public enum RiskSeverity {
        CRITICAL("Critical"),
        HIGH("High"),
        MEDIUM("Medium"),
        LOW("Low");

        private final String label;

        RiskSeverity(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum GovernanceType {
        RISK_APPETITE_WAIVER("Risk Appetite Waiver"),
        CAPITAL_REMEDIATION("Capital / Remediation"),
        GOVERNANCE_POLICY("Governance Policy"),
        BOARD_RISK_APPETITE("Board Risk Appetite");

        private final String label;

        GovernanceType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum ApprovalStatus {
        PENDING_SIGN_OFF("Pending Board Sign-Off"),
        REVIEW_REQUESTED("Review Requested"),
        APPROVED("Approved"),
        REJECTED("Rejected");

        private final String label;

        ApprovalStatus(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
