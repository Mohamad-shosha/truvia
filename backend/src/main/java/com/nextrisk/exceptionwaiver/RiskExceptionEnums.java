package com.nextrisk.exceptionwaiver;

public final class RiskExceptionEnums {

    private RiskExceptionEnums() {
    }

    public enum ExceptionFramework {
        ISO_27001("ISO 27001:2022"),
        PCI_DSS_V4("PCI-DSS v4.0"),
        INTERNAL_POLICY("Internal Policy Deviations"),
        THIRD_PARTY_SLA("Third-Party Vendor SLAs");

        private final String label;

        ExceptionFramework(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum ExceptionSeverity {
        CRITICAL("Critical"),
        HIGH("High"),
        MEDIUM("Medium"),
        LOW("Low");

        private final String label;

        ExceptionSeverity(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum ExceptionStatus {
        REQUESTED("Requested", 1),
        GRC_REVIEW("GRC Review", 2),
        PENDING_APPROVAL("Pending Approval", 3),
        ACTIVE("Active", 4),
        EXPIRING_SOON("Expiring Soon", 4),
        EXPIRED("Expired", 5),
        REVOKED_CLOSED("Revoked/Closed", 5);

        private final String label;
        private final int stepOrder;

        ExceptionStatus(String label, int stepOrder) {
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

    public enum CompensatingStatus {
        VERIFIED("Verified"),
        PARTIAL("Partial"),
        MISSING("Missing");

        private final String label;

        CompensatingStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
