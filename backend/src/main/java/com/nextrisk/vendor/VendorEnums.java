package com.nextrisk.vendor;

public final class VendorEnums {

    private VendorEnums() {
    }

    public enum VendorCategory {
        PAYMENT_FINTECH("Payment & FinTech"),
        CLOUD_IAAS("Cloud & IaaS"),
        SECURITY_SOC("Security & SOC"),
        SAAS_OPS("SaaS & Ops"),
        DATA_KYC("Data & KYC"),
        IT_INFRA("IT Infra"),
        LEGAL_COMPLIANCE("Legal & Compliance");

        private final String label;

        VendorCategory(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum RiskTier {
        TIER_1_CRITICAL("Tier 1 Critical"),
        TIER_2_HIGH("Tier 2 High"),
        TIER_3_MEDIUM("Tier 3 Medium"),
        TIER_4_LOW("Tier 4 Low");

        private final String label;

        RiskTier(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum VendorStatus {
        ACTIVE("Active"),
        AT_RISK("At Risk"),
        UNDER_REVIEW("Under Review"),
        OFFBOARDING("Offboarding");

        private final String label;

        VendorStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum TprmLifecycleStage {
        DUE_DILIGENCE("Due Diligence", 1),
        CONTRACTING_DPA("Contracting & DPA", 2),
        ACTIVE_MONITORING("Active Monitoring", 3),
        ANNUAL_REVIEW("Annual Review", 4),
        OFFBOARDING("Offboarding", 4);

        private final String label;
        private final int stepOrder;

        TprmLifecycleStage(String label, int stepOrder) {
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

    public enum AssessmentStatus {
        IN_PROGRESS("In Progress"),
        COMPLETED("Completed"),
        OVERDUE("Overdue");

        private final String label;

        AssessmentStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
